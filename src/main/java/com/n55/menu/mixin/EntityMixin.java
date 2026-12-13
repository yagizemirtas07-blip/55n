package com.n55.menu.mixin;

import com.n55.menu.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void n55$freelook(double dx, double dy, CallbackInfo ci) {
		com.n55.menu.Diag.hit("look");
		if (Freelook.active && (Object) this == MinecraftClient.getInstance().player) {
			Freelook.turn(dx, dy);
			ci.cancel();
		}
	}
}
