package com.blackberry.emoji.client;

import java.awt.Color;

/** HSV state is kept separately for each gradient stop, even at zero brightness. */
final class ColorWheel {
    static final int X=62, Y=95, R=48, BAR_X=122, BAR_W=14;
    static final int[] DISC=disc();
    private static final double TAU=2*Math.PI;
    private float hue,saturation,value;

    ColorWheel(int rgb) { load(rgb); }

    private static float angle(double dx,double dy) {
        double turns=Math.atan2(-dy,dx)/(Math.PI*2);
        return (float)(turns<0 ? turns+1 : turns);
    }

    // One reusable texture for the entire hue/saturation field.
    private static int[] disc() {
        int[] pixels=new int[Art.TILE];
        double radius=Art.SIDE/2.0;
        for (int y=0;y<Art.SIDE;y++) for (int x=0;x<Art.SIDE;x++) {
            double dx=x+.5-radius,dy=y+.5-radius;
            double sat=Math.hypot(dx,dy)/radius;
            if (sat<=1) pixels[y*Art.SIDE+x]=Color.HSBtoRGB(angle(dx,dy),(float)sat,1);
        }
        return pixels;
    }

    void load(int rgb) {
        if (rgb<0 || rgb==rgb()) return;
        float[] hsv=Color.RGBtoHSB(rgb>>16,(rgb>>8)&255,rgb&255,null);
        if (hsv[1]>0) hue=hsv[0];
        if (hsv[2]>0) saturation=hsv[1];
        value=hsv[2];
    }

    int rgb() { return Color.HSBtoRGB(hue,saturation,value)&0xffffff; }
    int barColor(int row) { return Color.HSBtoRGB(hue,saturation,1-row/(float)(2*R)); }
    int markerX() { return X+(int)Math.round(R*saturation*Math.cos(TAU*hue)); }
    int markerY() { return Y-(int)Math.round(R*saturation*Math.sin(TAU*hue)); }
    int barY() { return Y-R+Math.round(2*R*(1-value)); }
    int percent() { return Math.round(100*value); }

    enum Drag { NONE, DISC, VALUE }

    static Drag hit(double x,double y) {
        if (Math.hypot(x-X,y-Y)<=R+2) return Drag.DISC;
        if (x>=BAR_X-4 && x<BAR_X+BAR_W+4 && Math.abs(y-Y)<=R+3) return Drag.VALUE;
        return Drag.NONE;
    }

    void drag(Drag part,double x,double y) {
        if (part==Drag.VALUE) {
            value=(float)Math.clamp((Y+R-y)/(2*R),0,1);
        } else if (part==Drag.DISC) {
            double radius=Math.hypot(x-X,y-Y);
            if (radius<1.5) saturation=0;
            else {
                hue=angle(x-X,y-Y);
                saturation=(float)Math.min(1,radius/R);
            }
        }
    }
}
