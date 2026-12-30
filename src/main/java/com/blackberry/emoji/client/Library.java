package com.blackberry.emoji.client;

import com.blackberry.emoji.Style;
import com.blackberry.emoji.Catalog;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class Library {
    static final int SLOTS = 8, SIZE = 32;
    private static final int MAX_PNG = 4*1024*1024;
    private static final int THINKING = Catalog.NAMES.indexOf("confused")+1;
    private final Map<UUID,Icon> local = new HashMap<>();
    private Icon thinking;
    private final Icon[] bundled=new Icon[Catalog.NAMES.size()];
    private static final Logger LOG = Logger.getLogger("berry_emoji");
    private static final String[] DEFAULTS = {"alert","nice_job","thanks","revive_me","downed","lmao","confused","lucky"};
    private static final String[] OLD={"01_grin","02_love","03_laugh","04_cry","05_rage","06_shock","07_sleep","08_wink"};
    Art art;
    private final EmojiFiles files;
    final Path folder;
    private final Path config;
    final List<Icon> icons = new ArrayList<>();
    final String[] slots = new String[SLOTS];
    Style style = Style.DEFAULT;
    int skipped;
    record Icon(String name, int number, int[] pixels, UUID key) {}

    // Use the first 128 bits of the exact PNG's SHA-256. The name stays local.
    private static UUID contentKey(byte[] png) {
        try {
            var digest=ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(png));
            return new UUID(digest.getLong(),digest.getLong());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // A remote key can only select a previously loaded local icon.
    Icon received(UUID key) { return local.getOrDefault(key,thinking); }

    Icon slot(String name) {
        if (name.isEmpty()) return null;
        Icon icon=find(name);
        return icon==null?thinking:icon;
    }

    Library(Path root, UUID owner) {
        this(new EmojiFiles(root,root.resolve("config")),owner);
    }

    Library(EmojiFiles files, UUID owner) {
        this.files=files;
        folder=files.emojis;
        config=files.profile(owner);
        reload();
        Path profile=files.readableProfile(owner);
        Properties props = new Properties();
        if (Files.isRegularFile(profile,LinkOption.NOFOLLOW_LINKS)) {
            try (Reader r = Files.newBufferedReader(profile)) {
                props.load(r);
                style = new Style(Integer.parseInt(props.getProperty("mode")), Integer.parseInt(props.getProperty("start"),16),
                    Integer.parseInt(props.getProperty("end"),16), Integer.parseInt(props.getProperty("effects")));
            } catch (IOException | IllegalArgumentException e) { LOG.warning("Using default style: " + e); }
        }
        boolean oldWheel=true;
        for(int i=0;i<SLOTS;i++) oldWheel &= (OLD[i]+".png").equals(props.getProperty("slot."+i));
        for (int i=0; i<SLOTS; i++) {
            String key=DEFAULTS[i]+".png";
            String fallback=find(key)!=null?key:i<icons.size()?icons.get(i).name:"";
            slots[i]=oldWheel?fallback:props.getProperty("slot."+i,fallback);
        }
    }

    void reload() {
        icons.clear();
        local.clear();
        skipped=files.prepare()?0:1;
        art=new Art(files.root);
        skipped+=art.skipped;
        for(int i=0;i<bundled.length;i++) {
            int id=i+1;
            bundled[i]=new Icon("builtin/"+Catalog.NAMES.get(i)+".png",id,art.sprite(id),contentKey(art.original(id)));
        }
        // The first tile always comes from the JAR, including when the user
        // has removed or replaced their local confused PNG or animation.
        thinking=new Icon("confused.png",THINKING,Arrays.copyOf(art.sprite(THINKING),Art.TILE),
                contentKey(art.original(THINKING)));
        try {
            try (var files = Files.list(folder)) {
                var pngs = files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
                for (Path path : pngs) {
                    if (icons.size() >= 128) { skipped++; continue; }
                    try {
                        String name=path.getFileName().toString();
                        int n=Catalog.NAMES.indexOf(name.substring(0,name.length()-4))+1;
                        byte[] png=readFile(path);
                        boolean original=n>0 && Arrays.equals(png,art.original(n));
                        Icon icon=new Icon(name,original?n:0,original?art.sprite(n):readPng(png),contentKey(png));
                        icons.add(icon);
                        // A renamed copy of a bundled file can share the same key.
                        if(original) local.put(icon.key(),icon);
                        else local.putIfAbsent(icon.key(),icon);
                    }
                    catch (IOException | RuntimeException e) { skipped++; LOG.warning("Skipping " + path + ": " + e); }
                }
            }
        } catch (IOException e) { skipped++; LOG.warning("Emoji folder: " + e); }
    }

    private static byte[] readFile(Path file) throws IOException {
        if(Files.size(file)>MAX_PNG) throw new IOException("4 MiB limit");
        try(var stream=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)) {
            byte[] png=stream.readNBytes(MAX_PNG+1);
            if (png.length>MAX_PNG) throw new IOException("4 MiB limit");
            return png;
        }
    }

    private static int[] readPng(byte[] png) throws IOException {
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(stream, true, true);
            int w=reader.getWidth(0), h=reader.getHeight(0);
            if (w<1 || h<1 || w>1024 || h>1024) throw new IOException("1..1024 px");
            BufferedImage src = reader.read(0);
            int[] pixels = new int[SIZE*SIZE];
            double scale = (double)SIZE/Math.max(w,h);
            int dw=Math.max(1,(int)Math.round(w*scale)), dh=Math.max(1,(int)Math.round(h*scale));
            for(int y=0; y<dh; y++) for(int x=0; x<dw; x++) {
                int sx=(2*x+1)*w/(2*dw), sy=(2*y+1)*h/(2*dh);
                pixels[((SIZE-dh)/2+y)*SIZE+(SIZE-dw)/2+x] = src.getRGB(sx,sy);
            }
            return pixels;
        } finally { reader.dispose(); }
    }

    // Restore the shipped artwork even when a custom PNG uses the same name.
    // A slash keeps the internal reference distinct from every single-file name.
    String[] defaultSlots() {
        String[] result=new String[SLOTS];
        for (int i=0;i<SLOTS;i++) {
            String name=DEFAULTS[i]+".png";
            Icon icon=find(name);
            result[i]=icon!=null && icon.number()>0 ? name : "builtin/"+name;
        }
        return result;
    }

    Icon find(String name) {
        if (name.startsWith("builtin/") && name.endsWith(".png") && name.length()>12) {
            int id=Catalog.NAMES.indexOf(name.substring(8,name.length()-4))+1;
            if (id>0) return bundled[id-1];
        }
        for (Icon icon: icons) if (icon.name.equals(name)) return icon;
        return null;
    }

    void save(Style next, String[] selected) throws IOException {
        Properties props = new Properties();
        props.setProperty("mode", String.valueOf(next.mode()));
        props.setProperty("start", Integer.toHexString(next.start()));
        props.setProperty("end", Integer.toHexString(next.end()));
        props.setProperty("effects", String.valueOf(next.effects()));
        for (int i=0; i<SLOTS; i++) props.setProperty("slot."+i, selected[i]);
        Files.createDirectories(config.getParent());
        Path tmp = Files.createTempFile(config.getParent(), "settings", ".tmp");
        try {
            try (var w=Files.newBufferedWriter(tmp)) { props.store(w,"BerryCore Emoji"); }
            try { Files.move(tmp, config, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, config, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
        style = next;
        System.arraycopy(selected,0,slots,0,SLOTS);
    }
}

