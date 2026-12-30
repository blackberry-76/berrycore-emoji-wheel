package com.blackberry.emoji.client;

import com.blackberry.emoji.ProtocolChecks;
import com.blackberry.emoji.Style;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public class Checks {
    public static void main(String[] args) throws Exception {
        if(!Checks.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        assert WheelMath.shortcut(true,false,true,false,false)==WheelMath.Action.WHEEL;
        assert WheelMath.shortcut(true,true,true,false,false)==WheelMath.Action.SETTINGS;
        assert WheelMath.shortcut(true,false,true,false,true)==WheelMath.Action.PASS;
        for(int i=0;i<8;i++) {
            double angle=i*Math.PI/4;
            for(double offset:new double[]{-.39,0,.39}) {
                for(int distance:new int[]{30,78,600})
                    assert WheelMath.pick(Math.sin(angle+offset)*distance,-Math.cos(angle+offset)*distance,78)==i;
            }
        }
        assert WheelMath.pick(0,0,78)==-1 && WheelMath.pick(0,22,78)==-1;
        for(int[] dims:new int[][]{{1600,799},{1918,998},{1920,1080},{1280,720}}) {
            for(int scale=1;scale<=dims[1]/240;scale++){
                int w=(dims[0]+scale-1)/scale,h=(dims[1]+scale-1)/scale;
                assert h/40+WheelMath.rows(h)*33<=h/4;
                assert w-w/50-WheelMath.cardWidth(w)>w*.65;
            }
        }
        System.out.println("PASS eight directions, overshoot, cancel zone, four HUD sizes and all supported scales");
        var s=new Style(2,0xff0000,0xff00ff,7);
        assert s.color(0)==0xff0000 && s.color(1)==0xff00ff && s.color(.5)==0xff0080;
        assert new Style(1,0x112233,0xffffff,0).color(.9)==0x112233;
        assert new Style(9,-1,-1,255).equals(new Style(0,0xffffff,0xffffff,15));
        assert s.alpha(0)==0 && s.alpha(200)==1 && s.alpha(3200)==0 && s.alpha(2990)==.5;
        assert s.offset(0,100)==100 && s.offset(300,100)==0;
        var off=new Style(0,0,0,0);
        assert off.offset(0,100)==0 && off.alpha(0)==1;
        System.out.println("PASS default, solid, gradient, color masks, animation timing");
        ColorWheel first=new ColorWheel(0xff0000),second=new ColorWheel(0x112233);
        int x=ColorWheel.X,y=ColorWheel.Y,r=ColorWheel.R;
        assert first.markerX()==x+r && first.markerY()==y && first.percent()==100;
        assert ColorWheel.hit(x,y)==ColorWheel.Drag.DISC;
        assert ColorWheel.hit(ColorWheel.BAR_X,y-r)==ColorWheel.Drag.VALUE;
        assert ColorWheel.hit(x+2*r,y+2*r)==ColorWheel.Drag.NONE;
        first.drag(ColorWheel.Drag.DISC,x,y);
        assert first.rgb()==0xffffff;
        first.drag(ColorWheel.Drag.VALUE,x,y);
        assert first.rgb()==0x808080 && first.percent()==50;
        first.drag(ColorWheel.Drag.DISC,x-3*r,y);
        assert first.markerX()==x-r && first.markerY()==y && first.rgb()==0x008080;
        first.drag(ColorWheel.Drag.VALUE,x,y+2*r);
        assert first.rgb()==0 && first.percent()==0;
        first.load(0);
        first.drag(ColorWheel.Drag.VALUE,x,y-2*r);
        assert first.rgb()==0x00ffff && first.percent()==100;
        assert second.rgb()==0x112233;
        for(int k=0;k<=65535;k++) {
            int color=k*251;
            second.load(color);
            assert second.rgb()==color;
        }
        assert ColorWheel.DISC.length==128*128 && ColorWheel.DISC[0]==0;
        assert (ColorWheel.DISC[64*128+64]>>>24)==255;
        System.out.println("PASS HSV wheel, drag hit areas and clamping, black recovery, independent stops, 65536 RGB round trips");
        Path root=Files.createTempDirectory("berry-emoji-test-");
        try {
            LocalOnlyChecks.run(root);
            MigrationChecks.run(root);
            UUID player=UUID.randomUUID();
            Library lib=new Library(root,player);
            assert lib.icons.size()==17 && lib.skipped==0;
            for(var icon:lib.icons) {
                assert icon.number()>=1 && icon.number()<=17;
                int ticks=icon.name().equals("breakdown.png")?12:24;
                assert icon.pixels().length==(1+ticks)*Art.TILE;
                assert Art.tile(icon.pixels(),-1)==0;
                assert Art.tile(icon.pixels(),0)==1;
                assert Art.tile(icon.pixels(),50)==2;
                assert Art.tile(icon.pixels(),ticks*50)==1;
                if(ticks==24) for(int i=0;i<Art.TILE;i+=127)
                    assert icon.pixels()[2*Art.TILE+i]==Art.blend(icon.pixels()[Art.TILE+i],icon.pixels()[3*Art.TILE+i]);
                assert Arrays.stream(icon.pixels()).anyMatch(c->c==0);
                assert Arrays.stream(icon.pixels()).anyMatch(c->(c>>>24)==255);
            }
            assert lib.art.frame.length==Art.TILE && lib.art.focus.length==Art.TILE;
            assert Arrays.stream(lib.slots).distinct().count()==8;
            System.out.println("PASS 17 originals, 204 frames, tick duration, looping, interpolation and two wheel layers");
            var custom=new BufferedImage(12,6,BufferedImage.TYPE_INT_ARGB);
            custom.setRGB(6,3,0x808820ff);
            ImageIO.write(custom,"png",lib.folder.resolve("測試.PNG").toFile());
            Files.writeString(lib.folder.resolve("bad.png"),"bad");
            ImageIO.write(new BufferedImage(1025,1,2),"png",lib.folder.resolve("oversize.png").toFile());
            lib.reload();
            assert lib.icons.size()==18 && lib.skipped==2;
            var pixels=lib.find("測試.PNG").pixels();
            assert pixels[16*32+16]==0x808820ff && pixels[0]==0;
            var factory=lib.slots.clone();
            assert Arrays.equals(factory,lib.defaultSlots());
            var selection=lib.slots.clone();
            selection[0]="測試.PNG";
            lib.save(s,selection);
            var again=new Library(root,player);
            assert again.style.equals(s) && Arrays.equals(again.slots,selection);
            var other=new Library(root,UUID.randomUUID());
            assert other.style.equals(Style.DEFAULT) && !Arrays.equals(other.slots,selection);
            String[] proposed=again.defaultSlots();
            assert Arrays.equals(proposed,factory);
            assert again.style.equals(s) && Arrays.equals(again.slots,selection);
            assert Files.exists(lib.folder.resolve("測試.PNG"));
            Files.copy(lib.folder.resolve("測試.PNG"),lib.folder.resolve("lucky.png"),StandardCopyOption.REPLACE_EXISTING);
            Files.delete(lib.folder.resolve("測試.PNG"));
            again.reload();
            assert again.find(again.slots[0])==null && again.find("lucky.png").number()==0;
            byte[] keep=Files.readAllBytes(lib.folder.resolve("lucky.png"));
            Files.delete(lib.folder.resolve("alert.png"));
            again.reload();
            String[] restored=again.defaultSlots();
            for(int i=0;i<8;i++) {
                var original=again.find(restored[i]);
                assert original!=null && original.number()>0;
                assert original.name().endsWith(factory[i]);
            }
            again.save(Style.DEFAULT,restored);
            var after=new Library(root,player);
            assert after.style.equals(Style.DEFAULT) && after.style.mode()==0;
            assert after.style.effects()==7 && after.style.start()==0xff365e && after.style.end()==0xffbd65;
            assert Arrays.equals(after.slots,restored);
            assert after.find(after.slots[0]).number()>0 && after.find(after.slots[7]).number()>0;
            assert Arrays.equals(keep,Files.readAllBytes(lib.folder.resolve("lucky.png")));
            System.out.println("PASS preview-only reset, all eight slots, saved defaults, missing or overwritten originals, custom PNG retention");
        } finally {
            try(var paths=Files.walk(root)) {
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
        System.out.println("PASS defaults, transparent PNG scaling, invalid input, reload and per-UUID persistence");
        ProtocolChecks.run();
    }
}


