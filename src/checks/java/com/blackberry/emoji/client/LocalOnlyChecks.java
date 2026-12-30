package com.blackberry.emoji.client;

import com.blackberry.emoji.ProtocolChecks;
import com.blackberry.emoji.Style;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

final class LocalOnlyChecks {
    static void run(Path root) throws Exception {
        UUID sender=UUID.randomUUID();
        var a=new Library(root.resolve("sender"),sender);
        var b=new Library(root.resolve("receiver"),UUID.randomUUID());
        var style=new Style(2,0xff0000,0x9040ff,7);
        var fallback=Arrays.copyOf(b.find("confused.png").pixels(),Art.TILE);
        for (var icon:a.icons) {
            var display=ProtocolChecks.relay(sender,style,icon.key());
            var local=b.received(display.body().key());
            assert local==b.find(icon.name()) && local.pixels()!=icon.pixels();
            assert local.number()==icon.number();
        }
        var png=new BufferedImage(19,25,BufferedImage.TYPE_INT_ARGB);
        png.setRGB(3,5,0xff123456);
        Path original=a.folder.resolve("私有表情.PNG");
        ImageIO.write(png,"PNG",original.toFile());
        a.reload();
        var custom=a.find("私有表情.PNG");
        var display=ProtocolChecks.relay(sender,style,custom.key());
        var key=display.body().key();
        assert a.received(key)==custom;
        assert display.sender().equals(sender) && display.body().style().equals(style);
        assert Arrays.equals(b.received(key).pixels(),fallback);
        assert !Files.exists(b.folder.resolve("私有表情.PNG"));
        Files.writeString(b.folder.resolve("私有表情.PNG"),"invalid PNG");
        b.reload();
        assert Arrays.equals(b.received(key).pixels(),fallback);
        png.setRGB(3,5,0xffaa5500);
        ImageIO.write(png,"PNG",b.folder.resolve("私有表情.PNG").toFile());
        b.reload();
        assert b.find("私有表情.PNG")!=null;
        assert Arrays.equals(b.received(key).pixels(),fallback);
        Path renamed=b.folder.resolve("local-copy.png");
        Files.copy(original,renamed);
        b.reload();
        assert b.received(key)==b.find("local-copy.png");
        assert Arrays.equals(b.received(key).pixels(),custom.pixels());
        Files.delete(renamed);
        Files.delete(b.folder.resolve("alert.png"));
        Files.delete(b.folder.resolve("confused.png"));
        b.reload();
        assert Arrays.equals(b.received(key).pixels(),fallback);
        assert Arrays.equals(b.received(a.find("alert.png").key()).pixels(),fallback);
        assert Arrays.equals(b.received(UUID.randomUUID()).pixels(),fallback);
        assert Arrays.equals(b.slot("local-copy.png").pixels(),fallback);
        assert b.slot("")==null;
        assert !Files.exists(renamed) && !Files.exists(b.folder.resolve("confused.png"));
        System.out.println("PASS two independent catalogs: 17 built-ins, missing, corrupt, same name with different PNG, renamed match, reload, bundled fallback");
    }
}
