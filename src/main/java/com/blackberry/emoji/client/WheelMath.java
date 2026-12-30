package com.blackberry.emoji.client;

final class WheelMath {
    enum Action { PASS, WHEEL, SETTINGS }
    // Shift is a gameplay key, so a plain wheel binding also works while crouching.
    static Action shortcut(boolean wheel,boolean settings,boolean settingsChord,boolean wheelChord,boolean ctrl) {
        if (settings && settingsChord) return Action.SETTINGS;
        if (wheel && wheelChord) return Action.WHEEL;
        if (ctrl) return Action.PASS;
        if (wheel) return Action.WHEEL;
        return settings?Action.SETTINGS:Action.PASS;
    }

    static int pick(double dx, double dy, int radius) {
        if (Math.hypot(dx,dy) < radius * .30) return -1;
        return Math.floorMod((int)Math.round(Math.atan2(dx,-dy) * 4 / Math.PI),8);
    }
    static int radius(int w,int h) { return Math.clamp(Math.min(w,h)/3,40,78); }
    static int cardWidth(int w) { return Math.min(154, w*31/100); }
    static int rows(int h) { return Math.clamp((h/4-h/40)/33,1,3); }
}
