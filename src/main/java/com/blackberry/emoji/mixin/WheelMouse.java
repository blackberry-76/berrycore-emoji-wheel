package com.blackberry.emoji.mixin;

import com.blackberry.emoji.client.Client;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Divert only movement generated during wheel selection. Leave gameplay key states intact. */
@Mixin(MouseHandler.class)
abstract class WheelMouse {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;
    @Unique private double berryEmoji$beforeX;
    @Unique private double berryEmoji$beforeY;

    @Inject(method="onMove",at=@At("HEAD"))
    private void berryEmoji$before(CallbackInfo ci) {
        berryEmoji$beforeX=accumulatedDX;
        berryEmoji$beforeY=accumulatedDY;
    }
    @Inject(method="onMove",at=@At("RETURN"))
    private void berryEmoji$after(CallbackInfo ci) {
        if (Client.moveWheel(accumulatedDX-berryEmoji$beforeX, accumulatedDY-berryEmoji$beforeY)) {
            accumulatedDX=berryEmoji$beforeX;
            accumulatedDY=berryEmoji$beforeY;
        }
    }
}
