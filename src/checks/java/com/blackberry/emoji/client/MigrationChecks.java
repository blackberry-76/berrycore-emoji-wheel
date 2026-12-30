package com.blackberry.emoji.client;

import com.blackberry.emoji.Style;
import java.nio.file.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

final class MigrationChecks {
    static void run(Path temp) throws Exception {
        Path clean=temp.resolve("clean");
        EmojiFiles fresh=new EmojiFiles(clean,clean.resolve("config"));
        assert fresh.prepare();
        assert Files.isDirectory(fresh.profiles);
        assert !Files.exists(clean.resolve("berry_emoji"));
        try(var paths=Files.walk(fresh.root)) {
            List<Path> files=paths.filter(Files::isRegularFile)
                .filter(p->!p.getFileName().toString().startsWith(".")).toList();
            assert files.size()==65;
            for(Path p:files) {
                String resource=fresh.root.relativize(p).toString().replace('\\','/');
                assert Arrays.equals(Files.readAllBytes(p),EmojiFiles.bundled(resource));
            }
        }

        Path game=temp.resolve("upgrade");
        Path cfg=game.resolve("config/berry_emoji");
        Path old=Files.createDirectories(game.resolve("berry_emoji"));
        Path dir=Files.createDirectories(cfg.resolve("emojis"));
        Path profiles=Files.createDirectories(cfg.resolve("profiles"));
        UUID player=UUID.randomUUID(),second=UUID.randomUUID();
        String profile=player+".properties",other=second+".properties";
        String saved="mode=2\nstart=ff0000\nend=0080ff\neffects=11\nslot.0=補血.PNG\n";
        Files.writeString(cfg.resolve(profile),saved);
        Files.writeString(cfg.resolve(other),saved);
        Files.writeString(profiles.resolve(other),"new profile");
        Files.writeString(cfg.resolve("notes.properties"),"not a player");
        Files.writeString(old.resolve("notes.txt"),"private");
        byte[] first=EmojiFiles.bundled("emojis/alert.png");
        byte[] alternate=EmojiFiles.bundled("emojis/thanks.png");
        Files.write(old.resolve("補血.PNG"),first);
        Files.write(old.resolve("lucky.png"),first);
        Files.write(dir.resolve("lucky.png"),alternate);
        Files.write(old.resolve("alert.png"),first);
        Files.createFile(old.resolve(".catalog-v1"));
        Path frame=cfg.resolve("frames/frame_rounded.png");
        Files.createDirectories(frame.getParent());
        Files.write(frame,alternate);
        Library lib=new Library(game,player);
        assert lib.folder.equals(dir) && lib.skipped==0;
        assert lib.style.equals(new Style(2,0xff0000,0x0080ff,11));
        assert lib.slots[0].equals("補血.PNG") && lib.find(lib.slots[0])!=null;
        assert lib.find("lucky.png").number()==0;
        assert Files.mismatch(dir.resolve("補血.PNG"),old.resolve("補血.PNG"))==-1;
        assert Arrays.equals(Files.readAllBytes(dir.resolve("lucky.png")),alternate);
        assert Files.readString(profiles.resolve(profile)).equals(saved);
        assert Files.readString(profiles.resolve(other)).equals("new profile");
        assert !Files.exists(profiles.resolve("notes.properties"));
        assert !Files.exists(dir.resolve("notes.txt"));
        assert !Files.exists(dir.resolve("downed.png"));
        assert Arrays.equals(Files.readAllBytes(frame),alternate);
        lib.save(Style.DEFAULT,lib.slots);
        assert Files.readString(cfg.resolve(profile)).equals(saved);
        assert !Files.readString(profiles.resolve(profile)).equals(saved);
        Files.delete(dir.resolve("補血.PNG"));
        assert new EmojiFiles(game,game.resolve("config")).prepare();
        assert !Files.exists(dir.resolve("補血.PNG"));
        assert Files.exists(old.resolve("補血.PNG"));
        System.out.println("PASS 65 assets, new install, all UUIDs, local priority, backups, preserved deletions and repeated startup");

        var sequence=cfg.resolve("emojis_animated/alert.png");
        var meta=cfg.resolve("emojis_animated/alert.png.mcmeta");
        var focus=cfg.resolve("frames/border_only/frame_brackets.png");
        int[] defaultSeq=lib.art.sprite(1);
        var sheet=new BufferedImage(128,1536,BufferedImage.TYPE_INT_ARGB);
        sheet.setRGB(0,0,0xfffabc12);
        ImageIO.write(sheet,"png",sequence.toFile());
        var border=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
        border.setRGB(1,0,0xffabcdef);
        ImageIO.write(border,"png",frame.toFile());
        ImageIO.write(border,"png",focus.toFile());
        Files.writeString(meta,"{\"animation\":{\"frametime\":1,\"interpolate\":false}}");
        lib.reload();
        assert lib.art.sprite(1).length==13*Art.TILE;
        assert lib.art.sprite(1)[Art.TILE]==0xfffabc12;
        assert lib.art.frame[1]==0xffabcdef && lib.art.focus[1]==0xffabcdef;
        Files.writeString(meta,"broken");
        Files.writeString(frame,"broken");
        lib.reload();
        assert lib.skipped==2 && Arrays.equals(lib.art.sprite(1),defaultSeq);
        assert lib.art.frame[1]!=0xffabcdef && lib.art.focus[1]==0xffabcdef;
        assert Files.readString(frame).equals("broken");
        System.out.println("PASS on-disk animation, timing and frame reload with individual fallback");

        Path alt=temp.resolve("pack");
        var custom=new EmojiFiles(alt,alt.resolve("custom-config"));
        Files.createDirectories(alt.resolve("config/berry_emoji"));
        Files.writeString(alt.resolve("config/berry_emoji").resolve(profile),saved);
        Files.createDirectories(custom.root);
        Files.writeString(custom.root.resolve("frames"),"obstruction");
        assert !custom.prepare() && !Files.exists(custom.root.resolve(".layout-v2"));
        Files.delete(custom.root.resolve("frames"));
        assert custom.prepare();
        assert Files.readString(custom.profile(player)).equals(saved);
        assert Files.exists(custom.emojis.resolve("alert.png"));
        System.out.println("PASS custom NeoForge config path and interrupted setup recovery");
    }
}
