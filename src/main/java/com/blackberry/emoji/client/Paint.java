package com.blackberry.emoji.client;

import com.blackberry.emoji.EmojiMod;
import com.blackberry.emoji.Style;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

final class Paint {
    static final int TEXT=0xfff8ebda, ACCENT=0xffff5577, MUTED=0xffb9afc3, PANEL=0xf0191422;
    private static final IdentityHashMap<int[], ResourceLocation> textures = new IdentityHashMap<>();
    private static long seq;

    static void releaseAll() {
        var manager=Minecraft.getInstance().getTextureManager();
        textures.values().forEach(manager::release);
        textures.clear();
    }

    private static ResourceLocation create(int[] pixels) {
        var id=EmojiMod.id("runtime/e"+seq++);
        int side=Art.side(pixels);
        NativeImage image=new NativeImage(side,pixels.length/side,false);
        for(int i=0;i<pixels.length;i++) {
            int c=pixels[i];
            image.setPixelRGBA(i%side,i/side,(c & 0xff00ff00) | ((c>>16)&255) | ((c&255)<<16));
        }
        Minecraft.getInstance().getTextureManager().register(id,new DynamicTexture(image));
        return id;
    }

    static void icon(GuiGraphics g, int[] pixels,int x,int y,int size,int alpha,long age) {
        if (pixels==null || alpha<=0) return;
        var id=textures.computeIfAbsent(pixels,Paint::create);
        int side=Art.side(pixels),h=pixels.length/side, v=Art.tile(pixels,age)*side;
        RenderSystem.enableBlend();
        g.setColor(1,1,1,alpha/255f);
        g.blit(id,x,y,size,size,0f,(float)v,side,side,side,h);
        g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
    }

    private static void head(GuiGraphics g, PlayerInfo info,int x,int y,int alpha) {
        g.setColor(1,1,1,alpha/255f);
        PlayerFaceRenderer.draw(g,info.getSkin(),x,y,16);
        g.setColor(1,1,1,1);
    }

    static void label(GuiGraphics g,String text,int x,int y,int color) {
        g.drawString(Minecraft.getInstance().font,text,x,y,color,true);
    }
    static void center(GuiGraphics g,String text,int x,int y,int color) {
        label(g,text,x-Minecraft.getInstance().font.width(text)/2,y,color);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h,int edge,int bg) {
        g.fill(x+2,y,x+w-2,y+1,edge);
        g.fill(x+2,y+h-1,x+w-2,y+h,edge);
        g.fill(x,y+2,x+1,y+h-2,edge);
        g.fill(x+w-1,y+2,x+w,y+h-2,edge);
        g.fill(x+1,y+1,x+w-1,y+h-1,bg);
    }

    static void card(GuiGraphics g,int x,int y,int w,PlayerInfo info,Style style,int[] pixels,long age) {
        int a=(int)(255*style.alpha(age));
        if (a<5) return;
        x+=style.offset(age,w+24);
        var font=Minecraft.getInstance().font;
        int alpha=a<<24;
        panel(g,x,y,w,30,((a*2/3)<<24)|style.color(.5),((a*9/10)<<24)|0x100f1c);
        g.fill(x+3,y+5,x+23,y+25,alpha|style.color(0));
        head(g,info,x+5,y+7,a);
        String name=info.getProfile().getName();
        int available = w-59;
        float scale=Math.min(1f,available/(float)Math.max(1,font.width(name)));
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+27,y+15-4*scale,0);
        pose.scale(scale,scale,1);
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
        pose.popPose();
        int len=(int)((w-34)*Math.clamp(1-age/(double)Style.LIFETIME,0,1));
        for(int i=0;i<len;i+=2)
            g.fill(x+4+i,y+27,x+4+Math.min(i+2,len),y+28,alpha|style.color(i/(double)Math.max(1,len-1)));
        icon(g,pixels,x+w-28,y+3,24,a,style.enabled(Style.STILL)?-1:age);
    }
}
