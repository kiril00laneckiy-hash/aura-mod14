package com.example.aura.mixin;

import com.example.aura.AuraClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Screen fire overlay sits lower. Works with any renderFire signature that has one PoseStack. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {

	@ModifyVariable(method = "renderFire", at = @At("HEAD"), argsOnly = true, require = 0)
	private static PoseStack aura$lowerFire(PoseStack poseStack) {
		if (AuraClient.handsTweak) {
			poseStack.translate(0.0f, -0.35f, 0.0f);
		}
		return poseStack;
	}
}
