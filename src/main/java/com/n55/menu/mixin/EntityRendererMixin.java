package com.n55.menu.mixin;

import com.n55.menu.NameTagFx;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true)
	private void n55$labelHead(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
		CameraRenderState camera, CallbackInfo ci) {
		try {
			if (NameTagFx.begin(state, matrices)) ci.cancel();
		} catch (RuntimeException e) {
			System.err.println("[55N Menu] NameTag hatasi: " + e);
		}
	}

	@Inject(method = "renderLabelIfPresent", at = @At("RETURN"))
	private void n55$labelTail(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
		CameraRenderState camera, CallbackInfo ci) {
		try {
			NameTagFx.end(state, matrices);
		} catch (RuntimeException e) {
			System.err.println("[55N Menu] NameTag hatasi: " + e);
		}
	}
}
