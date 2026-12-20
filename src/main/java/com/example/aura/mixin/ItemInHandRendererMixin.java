package com.example.aura.mixin;

import com.example.aura.AuraClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person looks: sword smaller, lower, tilted, with a HORIZONTAL slash; raised shield lower.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

	/** Lift of the sword (blocks). Smaller = lower. */
	private static final float AURA_LIFT = 0.10f;
	/** Size of the sword in hand. */
	private static final float AURA_SCALE = 0.72f;
	/** Roll of the sword (degrees). 90 = lying flat. */
	private static final float AURA_TILT = 90.0f;
	/** Lean of the blade forward/back (degrees). */
	private static final float AURA_LEAN = 0.0f;
	/** How far the slash sweeps (degrees). */
	private static final float AURA_SWEEP = 55.0f;
	/** How far a raised shield moves down (blocks). */
	private static final float AURA_SHIELD_DROP = 0.28f;

	@Inject(method = "applyItemArmAttackTransform", at = @At("HEAD"), cancellable = true, require = 0)
	private void aura$horizontalSwing(PoseStack poseStack, HumanoidArm arm, float swingProgress, CallbackInfo ci) {
		if (!AuraClient.swordTweak) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (arm != mc.player.getMainArm()) return;
		if (!mc.player.getMainHandItem().is(ItemTags.SWORDS)) return;

		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		float s = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI); // 0 -> 1 -> 0 during the swing

		// lower + smaller
		poseStack.translate(0.0f, AURA_LIFT, 0.0f);
		poseStack.scale(AURA_SCALE, AURA_SCALE, AURA_SCALE);
		// 1) horizontal slash around the VERTICAL axis (done first, so it stays horizontal on screen)
		poseStack.translate(0.0f, 0.0f, -s * 0.45f); // the blade moves forward, towards the enemy
		poseStack.mulPose(Axis.YP.rotationDegrees(side * -s * AURA_SWEEP));
		// 2) then tilt the sword itself
		poseStack.mulPose(Axis.ZP.rotationDegrees(side * AURA_TILT));
		poseStack.mulPose(Axis.XP.rotationDegrees(AURA_LEAN));

		ci.cancel();
	}

	@Inject(method = "applyItemArmTransform", at = @At("HEAD"), require = 0)
	private void aura$lowerShield(PoseStack poseStack, HumanoidArm arm, float equipProgress, CallbackInfo ci) {
		if (!AuraClient.handsTweak) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (!mc.player.isUsingItem() || !mc.player.getUseItem().is(Items.SHIELD)) return;
		HumanoidArm shieldArm = mc.player.getUsedItemHand() == InteractionHand.MAIN_HAND
				? mc.player.getMainArm()
				: mc.player.getMainArm().getOpposite();
		if (arm != shieldArm) return;
		poseStack.translate(0.0f, -AURA_SHIELD_DROP, 0.0f);
	}
}
