package com.blackberry.emoji.client;

import com.blackberry.emoji.Catalog;
import net.neoforged.fml.loading.FMLPaths;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** One client-wide catalog, with separate settings for each Minecraft account. */
final class EmojiFiles {
    private static final Logger LOG=Logger.getLogger("berry_emoji");
    private static final String MOD="berry_emoji";
    private static final List<String> FRAMES=List.of("brackets","circle","diamond","octagon","rounded","square");
    final Path root,emojis,profiles;
    private final Path legacy,oldProfiles;

    static EmojiFiles client() {
        return new EmojiFiles(FMLPaths.GAMEDIR.get(),FMLPaths.CONFIGDIR.get());
    }

    EmojiFiles(Path game,Path config) {
        root=config.resolve(MOD);
        emojis=root.resolve("emojis");
        profiles=root.resolve("profiles");
        legacy=game.resolve(MOD);
        oldProfiles=game.resolve("config").resolve(MOD);
    }

    Path profile(UUID owner) { return profiles.resolve(owner+".properties"); }

    Path readableProfile(UUID owner) {
        Path current=profile(owner);
        if (Files.exists(current,NOFOLLOW_LINKS) || Files.exists(root.resolve(".layout-v2"),NOFOLLOW_LINKS))
            return current;
        Path flat=root.resolve(owner+".properties");
        return Files.isRegularFile(flat,NOFOLLOW_LINKS)?flat:oldProfiles.resolve(owner+".properties");
    }

    static byte[] bundled(String relative) throws IOException {
        try (var in=EmojiFiles.class.getResourceAsStream("/assets/berry_emoji/"+relative)) {
            if(in==null) throw new NoSuchFileException(relative);
            return in.readAllBytes();
        }
    }

    /** Only mark a completed installation. A retry keeps partial progress and user files. */
    synchronized boolean prepare() {
        try {
            Files.createDirectories(emojis);
            Files.createDirectories(profiles);
            Files.createDirectories(root.resolve("emojis_animated"));
            Files.createDirectories(root.resolve("frames/border_only"));
            Path stamp=root.resolve(".layout-v2");
            if(Files.isRegularFile(stamp,NOFOLLOW_LINKS)) return true;

            importProfiles(root);
            if(!root.equals(oldProfiles)) importProfiles(oldProfiles);
            if (Files.isDirectory(legacy,NOFOLLOW_LINKS)) {
                try (var entries=Files.newDirectoryStream(legacy)) {
                    for(Path source:entries) {
                        String name=source.getFileName().toString();
                        if (name.toLowerCase(Locale.ROOT).endsWith(".png") && Files.isRegularFile(source,NOFOLLOW_LINKS))
                            copyNew(source,emojis.resolve(name));
                    }
                }
            }
            // A legacy catalog may have been deliberately pruned by the player.
            boolean seeded=Files.isRegularFile(legacy.resolve(".catalog-v1"),NOFOLLOW_LINKS);
            for(String key:Catalog.NAMES) {
                if(!seeded) install("emojis/"+key+".png");
                install("emojis_animated/"+key+".png");
                install("emojis_animated/"+key+".png.mcmeta");
            }
            install("emojis/lucky_anim/lucky_outer.png");
            install("emojis/lucky_anim/lucky_star.png");
            for(String key:FRAMES) {
                install("frames/frame_"+key+".png");
                install("frames/border_only/frame_"+key+".png");
            }
            Files.createFile(stamp);
            return true;
        } catch (IOException | SecurityException e) {
            LOG.warning("Emoji setup will retry: "+e);
            return false;
        }
    }

    private void importProfiles(Path directory) throws IOException {
        if(!Files.isDirectory(directory,NOFOLLOW_LINKS)) return;
        try(var entries=Files.newDirectoryStream(directory)) {
            for(Path source:entries) {
                if(!Files.isRegularFile(source,NOFOLLOW_LINKS)) continue;
                String name=source.getFileName().toString();
                if(!name.toLowerCase(Locale.ROOT).endsWith(".properties") || name.length()!=47) continue;
                String id=name.substring(0,36);
                UUID owner;
                try { owner=UUID.fromString(id); } catch(IllegalArgumentException ignored) { continue; }
                if(owner.toString().equalsIgnoreCase(id)) copyNew(source,profile(owner));
            }
        }
    }

    private void install(String relative) throws IOException {
        Path target=root.resolve(relative);
        if(Files.exists(target,NOFOLLOW_LINKS)) return;
        Files.createDirectories(target.getParent());
        try(var in=new java.io.ByteArrayInputStream(bundled(relative))) {
            publish(in,target);
        }
    }

    private static void copyNew(Path source,Path target) throws IOException {
        if(Files.exists(target,NOFOLLOW_LINKS)) return;
        try(var in=Files.newInputStream(source,NOFOLLOW_LINKS)) {
            publish(in,target);
        }
    }

    private static void publish(InputStream in,Path target) throws IOException {
        Path temp=Files.createTempFile(target.getParent(),".berry-",".tmp");
        try {
            try(var out=Files.newOutputStream(temp)) { in.transferTo(out); }
            try { Files.move(temp,target); }
            catch (FileAlreadyExistsException ignored) { /* Local or modpack file wins. */ }
        } finally { Files.deleteIfExists(temp); }
    }
}
