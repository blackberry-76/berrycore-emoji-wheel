package com.blackberry.emoji.client;

import com.blackberry.emoji.EmojiMod;
import com.blackberry.emoji.Style;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiPipeline;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.Identifier;

final class Paint {
    static final int TEXT=0xfff8ebda, ACCENT=0xffff5577, MUTED=0xffb9afc3, PANEL=0xf0191422;
    private static final IdentityHashMap<int[], Identifier> textures = new IdentityHashMap<>();
    private static long seq;

    static void releaseAll() {
        var manager=Minecraft.getInstance().getTextureManager();
        textures.values().forEach(manager::release);
        textures.clear();
    }

    private static Identifier create(int[] pixels) {
        var id=EmojiMod.id("runtime/e"+seq++);
        int side=Art.side(pixels);
        Minecraft.getInstance().getTextureManager().registerProvider(id,new TextureProvider2d() {
            @Override public TextureContents prepareState(ResourceManager manager, Identifier location) {
                var image = new NativeImage(side,pixels.length/side,false);
                for(int i=0;i<pixels.length;i++) image.setPixel(i%side,i/side,pixels[i]);
                return new TextureContents(image,null);
            }
        });
        return id;
    }

    static void icon(GuiGraphicsExtractor g, int[] pixels,int x,int y,int size,int alpha,long age) {
        if (pixels==null || alpha<=0) return;
        var id=textures.computeIfAbsent(pixels,Paint::create);
        int side=Art.side(pixels),h=pixels.length/side, v=Art.tile(pixels,age)*side;
        g.blit(GuiPipeline.TEXTURED,id,x,y,0f,(float)v,size,size,side,side,side,h,(alpha<<24)|0xffffff);
    }

    private static void head(GuiGraphicsExtractor g, PlayerInfo info,int x,int y,int alpha) {
        PlayerFaceExtractor.extractRenderState(g,info.getSkin(),x,y,16,(alpha<<24)|0xffffff);
    }

    static void label(GuiGraphicsExtractor g,String text,int x,int y,int color) {
        g.text(Minecraft.getInstance().font,text,x,y,color,true);
    }
    static void center(GuiGraphicsExtractor g,String text,int x,int y,int color) {
        label(g,text,x-Minecraft.getInstance().font.width(text)/2,y,color);
    }
    static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h,int edge,int bg) {
        g.fill(x+2,y,x+w-2,y+1,edge);
        g.fill(x+2,y+h-1,x+w-2,y+h,edge);
        g.fill(x,y+2,x+1,y+h-2,edge);
        g.fill(x+w-1,y+2,x+w,y+h-2,edge);
        g.fill(x+1,y+1,x+w-1,y+h-1,bg);
    }

    static void card(GuiGraphicsExtractor g,int x,int y,int w,PlayerInfo info,Style style,int[] pixels,long age) {
        int a=(int)(255*style.alpha(age));
        if (a<5) return;
        x+=style.offset(age,w+24);
        var font=Minecraft.getInstance().font;
        int alpha=a<<24;
        panel(g,x,y,w,30,((a*2/3)<<24)|style.color(.5),((a*9/10)<<24)|0x100f1c);
        g.fill(x+3,y+5,x+23,y+25,alpha|style.color(0));
        head(g,info,x+5,y+7,a);
        String name=info.getProfile().name();
        int available = w-59;
        float scale=Math.min(1f,available/(float)Math.max(1,font.width(name)));
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(x+27,y+15-4*scale);
        pose.scale(scale,scale);
        int pen=0;
        for(int i=0;i<name.length();i++) {
            String ch=name.substring(i,i+1);
            int color=style.color(i/(double)Math.max(1,name.length()-1));
            int brightness=((color>>16)*3+((color>>8)&255)*6+(color&255))/10;
            if(brightness<80) {
                int white=(a*3/4<<24)|0xffffff;
                label(g,ch,pen-1,0,white);
                label(g,ch,pen+1,0,white);
                label(g,ch,pen,-1,white);
                label(g,ch,pen,1,white);
            }
            label(g,ch,pen,0,alpha|color);
            pen+=font.width(ch);
        }
        pose.popMatrix();
        int len=(int)((w-34)*Math.clamp(1-age/(double)Style.LIFETIME,0,1));
        for(int i=0;i<len;i+=2)
            g.fill(x+4+i,y+27,x+4+Math.min(i+2,len),y+28,alpha|style.color(i/(double)Math.max(1,len-1)));
        icon(g,pixels,x+w-28,y+3,24,a,style.enabled(Style.STILL)?-1:age);
    }
}
