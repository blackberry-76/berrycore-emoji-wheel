package com.blackberry.emoji.client;

import com.blackberry.emoji.EmojiMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

@EventBusSubscriber(modid=EmojiMod.ID, value=Dist.CLIENT)
public final class Keys {
    static KeyMapping wheel, settings;

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        var category = new KeyMapping.Category(EmojiMod.id("main"));
        event.registerCategory(category);
        wheel = new KeyMapping("key.berry_emoji.wheel", KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category);
        settings = new KeyMapping("key.berry_emoji.settings", KeyConflictContext.IN_GAME, KeyModifier.ALT,
                InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category);
        event.register(wheel);
        event.register(settings);
        EmojiMod.receiver = Client::receive;
        EmojiFiles.client().prepare();
    }
}

