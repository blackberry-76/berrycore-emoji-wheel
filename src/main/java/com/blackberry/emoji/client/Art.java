package com.blackberry.emoji.client;

import com.blackberry.emoji.Catalog;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.util.logging.Logger;
import static com.blackberry.emoji.client.EmojiFiles.bundled;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** The first tile is the still image. Subsequent tiles form the loop at 20 ticks per second. */
final class Art {
    static final int SIDE=128, TILE=SIDE*SIDE;
    private static final Logger LOG=Logger.getLogger("berry_emoji");
    private final Path root;
    int skipped;
    private final int[][] sprites=new int[Catalog.NAMES.size()][];
    private final byte[][] sources=new byte[sprites.length][];
    final int[] frame,focus;

    Art(Path root) {
        this.root=root;
        try {
            for(int i=0;i<sprites.length;i++) {
                String name=Catalog.NAMES.get(i)+".png";
                sources[i]=bundled("emojis/"+name);
                String sequence="emojis_animated/"+name;
                String metadata=sequence+".mcmeta";
                try {
                    sprites[i]=load(sources[i],local(sequence),local(metadata));
                } catch (IOException | RuntimeException e) {
                    fallback(sequence,e);
                    sprites[i]=load(sources[i],bundled(sequence),bundled(metadata));
                }
            }
            frame=frame("frames/frame_rounded.png");
            focus=frame("frames/border_only/frame_brackets.png");
        } catch (IOException e) { throw new IllegalStateException("BerryCore Emoji assets",e); }
    }

    private void fallback(String key,Exception e) {
        skipped++;
        LOG.warning("Using built-in "+key+": "+e);
    }

    private byte[] local(String key) throws IOException {
        Path path=root.resolve(key);
        if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)) return bundled(key);
        int limit=key.endsWith(".mcmeta") ? 16384 : 4*1024*1024;
        try(var stream=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)) {
            byte[] data=stream.readNBytes(limit+1);
            if(data.length>limit) throw new IOException("Size limit for "+key);
            return data;
        }
    }

    private int[] frame(String key) throws IOException {
        try { return pixels(local(key),SIDE); }
        catch (IOException | RuntimeException e) {
            fallback(key,e);
            return pixels(bundled(key),SIDE);
        }
    }

    private static int[] pixels(byte[] png,int height) throws IOException {
        try(var stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            var reader=ImageIO.getImageReadersByFormatName("png").next();
            try {
                reader.setInput(stream,true,true);
                if (reader.getWidth(0)!=SIDE || reader.getHeight(0)!=height) throw new IOException("Sprite dimensions");
                BufferedImage src=reader.read(0);
                return src.getRGB(0,0,SIDE,height,null,0,SIDE);
            } finally { reader.dispose(); }
        }
    }
    static int blend(int a,int b) {
        return (a&b)+(((a^b)&0xfefefefe)>>>1);
    }
    private static int[] load(byte[] still,byte[] sequence,byte[] metadata) throws IOException {
        var data=JsonParser.parseString(new String(metadata,StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("animation");
        int ticks=data.has("frametime")?data.get("frametime").getAsInt():1;
        boolean smooth=data.has("interpolate") && data.get("interpolate").getAsBoolean();
        if (ticks<1 || ticks>2) throw new IOException("Sprite timing");
        int[] src=pixels(sequence,12*SIDE);
        int[] result=new int[(1+ticks*12)*TILE];
        System.arraycopy(pixels(still,SIDE),0,result,0,TILE);
        for(int i=0;i<12;i++){
            int offset=(1+ticks*i)*TILE;
            System.arraycopy(src,i*TILE,result,offset,TILE);
            if(ticks==2) for(int p=0;p<TILE;p++) {
                int a=src[i*TILE+p],b=src[((i+1)%12)*TILE+p];
                result[offset+TILE+p]=smooth?blend(a,b):a;
            }
        }
        return result;
    }
    byte[] original(int number) { return sources[number-1]; }
    int[] sprite(int number) { return sprites[number-1]; }
    static int side(int[] pixels) { return pixels.length==Library.SIZE*Library.SIZE?Library.SIZE:SIDE; }
    static int tile(int[] pixels,long time) {
        if(time<0 || pixels.length<=TILE) return 0;
        return 1+(int)((time/50)%(pixels.length/TILE-1));
    }
}
