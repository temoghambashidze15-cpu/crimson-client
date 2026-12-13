package dev.crimson.mixin;

import dev.crimson.Crimson;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class GlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void crimson$glow(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Crimson.glows(e)) cir.setReturnValue(true);
    }
}
