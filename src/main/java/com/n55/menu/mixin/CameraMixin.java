package com.n55.menu.mixin;

import com.n55.menu.Freelook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float n55$yaw(float yaw) {
		com.n55.menu.Diag.hit("camera");
		return Freelook.active ? Freelook.yaw : yaw;
	}

	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float n55$pitch(float pitch) {
		return Freelook.active ? Freelook.pitch : pitch;
	}
}
