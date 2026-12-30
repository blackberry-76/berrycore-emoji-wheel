package com.blackberry.emoji.client;

import com.blackberry.emoji.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import static com.blackberry.emoji.client.Paint.*;

final class Wheel {
    private final Library lib;
    final int trigger;
    private double dx,dy;

    Wheel(Library lib,int trigger) {
        this.lib=lib;
        this.trigger=trigger;
    }
    void move(double x,double y) {
        var win=Minecraft.getInstance().getWindow();
        dx+=x*win.getGuiScaledWidth()/Math.max(1,win.getScreenWidth());
        dy+=y*win.getGuiScaledHeight()/Math.max(1,win.getScreenHeight());
    }
    private int pick() {
        var win=Minecraft.getInstance().getWindow();
        return WheelMath.pick(dx,dy,WheelMath.radius(win.getGuiScaledWidth(),win.getGuiScaledHeight()));
    }
    void finish() {
        int slot=pick();
        if(slot<0 || Client.library!=lib) return;
        var item=lib.slot(lib.slots[slot]);
        if(item!=null) Client.send(item);
    }
    void render(GuiGraphicsExtractor g) {
        int width=g.guiWidth(),height=g.guiHeight();
        long age=lib.style.enabled(Style.STILL)?-1:Client.now();
        int cx=width/2,cy=height/2,r=WheelMath.radius(width,height),s=(int)(r*.57);
        int chosen=pick();
        g.fill(0,0,width,height,0x44070110);
        int outer=r+s/2+5;
        for(int y=-outer;y<=outer;y++) {
            int span=(int)Math.sqrt(outer*outer-y*y);
            g.fill(cx-span,cy+y,cx+span,cy+y+1,0xa7100b18);
        }
        for(int i=0;i<8;i++) {
            double t=i*Math.PI/4;
            int side=s+(chosen==i?6:0);
            int x=cx+(int)Math.round(r*Math.sin(t))-side/2,y=cy-(int)Math.round(r*Math.cos(t))-side/2;
            icon(g,lib.art.frame,x,y,side,255,0);
            if (chosen==i) icon(g,lib.art.focus,x-3,y-3,side+6,255,0);
            var entry=lib.slot(lib.slots[i]);
            if (entry!=null) icon(g,entry.pixels(),x+3,y+3,side-6,255,age);
            else center(g,"+",x+side/2,y+side/2-4,MUTED);
        }
        var active=chosen>=0?lib.slot(lib.slots[chosen]):null;
        if (active!=null) icon(g,active.pixels(),cx-s/2,cy-s/2,s,255,age);
        else center(g,chosen<0?"×":"–",cx,cy-4,TEXT);
    }
}
