package com.blackberry.emoji.client;

import com.blackberry.emoji.EmojiMod;
import com.blackberry.emoji.Style;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid=EmojiMod.ID, value=Dist.CLIENT)
public final class Client {
    static Library library;
    private static Wheel active;
    private record Toast(PlayerInfo player, EmojiMod.Send message, long start) {}
    private static final List<Toast> toasts = new ArrayList<>();
    static long now() { return System.nanoTime()/1_000_000L; }

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn e) {
        library = new Library(EmojiFiles.client(),e.getPlayer().getUUID());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        active=null;
        library = null;
        toasts.clear();
        Paint.releaseAll();
    }

    static void receive(EmojiMod.Display packet) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || library == null) return;
        var info = connection.getPlayerInfo(packet.sender());
        if (info == null) return;
        if (toasts.size() == 3) toasts.removeLast();
        toasts.addFirst(new Toast(info,packet.body(),now()));
    }

    static void show(Screen next) { Minecraft.getInstance().gui.setScreen(next); }

    private static boolean playing(Minecraft mc) {
        return library!=null && mc.player!=null && !mc.player.isDeadOrDying() && mc.gui.screen()==null &&
                mc.gui.overlay()==null && mc.isWindowActive() && mc.mouseHandler.isMouseGrabbed();
    }

    public static boolean moveWheel(double dx,double dy) {
        if(active==null || !playing(Minecraft.getInstance())) return false;
        active.move(dx,dy);
        return true;
    }

    private static void finish() {
        Wheel current=active;
        active=null;
        if(current!=null && playing(Minecraft.getInstance())) current.finish();
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening e) {
        if (active!=null && e.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen &&
                playing(Minecraft.getInstance())) e.setCanceled(true);
        active=null;
    }

    @SubscribeEvent
    public static void press(InputEvent.Key e) {
        Minecraft mc=Minecraft.getInstance();
        if(active!=null) {
            if(e.getKey()==active.trigger && mc.options.keyQuickActions.matches(e.getKeyEvent()))
                while(mc.options.keyQuickActions.consumeClick()) {}
            if(e.getAction()==InputConstants.RELEASE && e.getKey()==active.trigger) finish();
            return;
        }
        if(e.getAction()!=InputConstants.PRESS || !playing(mc)) return;
        var key = e.getKeyEvent();
        if (mc.options.keyDebugModifier.isDown()) return;
        boolean settings=Keys.settings.isActiveAndMatches(key);
        boolean wheel=Keys.wheel.isActiveAndMatches(key);
        var action=WheelMath.shortcut(wheel,settings,Keys.settings.getKeyModifier()!=KeyModifier.NONE,
                Keys.wheel.getKeyModifier()!=KeyModifier.NONE,KeyModifier.CONTROL.isActive(null));
        if(action==WheelMath.Action.PASS) return;
        while (mc.options.keyQuickActions.matches(key) && mc.options.keyQuickActions.consumeClick()) {}
        if(action==WheelMath.Action.SETTINGS) show(new Settings(library));
        else active=new Wheel(library,e.getKey());
    }

    static void send(Library.Icon icon) {
        if (library!=null && Minecraft.getInstance().getConnection()!=null)
            ClientPacketDistributor.sendToServer(new EmojiMod.Send(library.style,icon.key()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc=Minecraft.getInstance();
        if(Keys.wheel!=null) {
            while(Keys.wheel.consumeClick()) {}
            while(Keys.settings.consumeClick()) {}
        }
        if(active!=null) {
            if(!playing(mc)) active=null;
            else if(!InputConstants.isKeyDown(active.trigger)) finish();
        }
        long time=now();
        while (!toasts.isEmpty() && time-toasts.getLast().start >= Style.LIFETIME)
            toasts.removeLast();
    }

    @SubscribeEvent
    public static void hud(RenderHudEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (library==null || mc.player==null || mc.gui.hud.isHidden() || (toasts.isEmpty() && active==null)) return;
        var g=e.getGuiGraphics();
        if(active!=null && playing(mc)) active.render(g);
        int w=g.guiWidth(), h=g.guiHeight(), width=WheelMath.cardWidth(w);
        int right=w-w/50;
        long time=now();
        for (int i=0;i<Math.min(toasts.size(),WheelMath.rows(h));i++) {
            var t=toasts.get(i);
            var msg=t.message();
            int[] pixels=library.received(msg.key()).pixels();
            Paint.card(g,right-width,h/40+i*33,width,t.player,msg.style(),pixels,time-t.start);
        }
    }
}
