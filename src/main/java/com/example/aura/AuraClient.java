package com.example.aura;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public class AuraClient implements ClientModInitializer {

	// ---- settings (toggled in the menu) ----
	/** KillAura + AutoAim are ONE feature. */
	public static boolean killAura = false;
	/** Hold W -> run after the target (plain vanilla movement, no velocity tricks). */
	public static boolean chase = true;
	public static boolean highlight = true;
	public static boolean autoAxe = true;
	public static boolean autoShield = true;
	/** Smaller, horizontal sword with a horizontal swing animation (first person). */
	public static boolean swordTweak = true;
	/** Visual effects (client-side particles). */
	public static boolean wings = true;
	/** Real (renderer) fog, not particles. */
	public static boolean fog = true;
	/** Shooting stars (particles). */
	public static boolean stars = true;
	/** Purple sky, moon instead of sun, big stars, no clouds (environment attributes). */
	public static boolean nightSky = true;
	/** Shield and screen fire sit lower so they do not cover the view. */
	public static boolean handsTweak = true;
	public static double range = 4.2;
	/** How far away we look for a target to aim at / chase. */
	public static double followRange = 8.0;

	private static KeyMapping menuKey;
	private static KeyMapping toggleKey;
	private static AbstractClientPlayer target;
	private static boolean shieldHeld = false;
	private static int shieldHold = 0;

	// screen shake control: view bobbing is switched off while the aura is active
	private static Boolean savedBob = null;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("auramod", "main"));
		menuKey = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.auramod.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
		toggleKey = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.auramod.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category));

		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft mc) {
		VisualFx.tick(mc);

		while (menuKey.consumeClick()) {
			if (mc.screen == null) {
				mc.setScreen(new AuraScreen());
			}
		}

		// R = toggle KillAura (with auto-aim)
		while (toggleKey.consumeClick()) {
			killAura = !killAura;
			if (mc.player != null) {
				mc.player.displayClientMessage(
						Component.literal("Килаура + автонаводка: " + (killAura ? "ВКЛ" : "ВЫКЛ")), true);
			}
		}

		if (mc.player == null || mc.level == null || mc.gameMode == null) {
			target = null;
			setNoBob(mc, false);
			stopShield(mc);
			return;
		}
		if (!killAura || mc.screen != null) {
			target = null;
			shieldHold = 0;
			setNoBob(mc, false);
			stopShield(mc);
			return;
		}

		LocalPlayer p = mc.player;

		// no view bobbing while the aura works -> no screen shake from walking / circling
		setNoBob(mc, true);

		target = findTarget(mc);

		// shield in the left hand: raised BEFORE a hit can land (enemy in reach and looking at us),
		// held a few ticks, then lowered again when there is no threat.
		// It is also dropped a few ticks BEFORE our own swing: a raised shield makes our hits not land.
		if (threatNear(mc)) {
			shieldHold = 14;
		} else if (shieldHold > 0) {
			shieldHold--;
		}
		boolean swingSoon = target != null && hitDist(p, target) <= reach(p) + 0.4
				&& p.getAttackStrengthScale(0.5f) >= (autoAxe && target.isBlocking() ? 0.35f : 0.8f);
		updateShield(mc, shieldHold > 0 && !swingSoon);

		if (target == null) {
			return;
		}

		// 1) auto-aim (smooth, with a dead zone, so the camera does not jerk)
		aimAt(p, target);

		// 2) shield break: the target blocks -> swap to the axe, hit at once, swap back (same tick)
		boolean inReach = hitDist(p, target) <= reach(p);
		boolean blocking = autoAxe && target.isBlocking() && inReach;
		if (blocking && p.getAttackStrengthScale(0.5f) >= 0.5f && axeStrike(mc)) {
			// done, the shield is down
		} else if (inReach && p.getAttackStrengthScale(0.5f) >= 1.0f) {
			// 3) normal sword hit. A raised shield (item in use) stops our own hits from landing:
			// lower it for this swing
			if (p.isUsingItem()) {
				mc.gameMode.releaseUsingItem(p);
			}
			mc.gameMode.attack(p, target);
			p.swing(InteractionHand.MAIN_HAND);
		}

		// 4) hold W -> chase: we already look at the target, so plain W (with sprint) runs after it.
		//    Movement is NOT touched, so there is no jitter and full vanilla speed.
		if (chase && mc.options.keyUp.isDown() && !p.isUsingItem() && !p.horizontalCollision
				&& p.getFoodData().getFoodLevel() > 6) {
			p.setSprinting(true);
		}
	}

	/** Distance from our eyes to the closest point of the target's hitbox - this is what the server checks. */
	private static double hitDist(LocalPlayer p, AbstractClientPlayer t) {
		return Math.sqrt(t.getBoundingBox().distanceToSqr(p.getEyePosition()));
	}

	/** Our reach: the menu value, but never more than the server accepts (otherwise hits are silently dropped). */
	private static double reach(LocalPlayer p) {
		return Math.min(range, p.entityInteractionRange() - 0.05);
	}

	private void setNoBob(Minecraft mc, boolean active) {
		if (active) {
			if (savedBob == null) {
				savedBob = mc.options.bobView().get();
				mc.options.bobView().set(false);
			}
		} else if (savedBob != null) {
			mc.options.bobView().set(savedBob);
			savedBob = null;
		}
	}

	/** True if some player is close enough to hit us and is looking in our direction. */
	private boolean threatNear(Minecraft mc) {
		LocalPlayer p = mc.player;
		for (AbstractClientPlayer o : mc.level.players()) {
			if (o == p || !o.isAlive() || o.isSpectator()) continue;
			if (p.distanceTo(o) > 6.0) continue;
			Vec3 toMe = p.getEyePosition().subtract(o.getEyePosition());
			if (toMe.lengthSqr() < 1.0E-6) return true;
			double facing = o.getViewVector(1.0f).dot(toMe.normalize());
			if (facing > 0.15) return true;
		}
		return false;
	}

	private void updateShield(Minecraft mc, boolean enemyClose) {
		boolean want = autoShield && enemyClose && mc.player.getOffhandItem().is(Items.SHIELD);
		if (want) {
			mc.options.keyUse.setDown(true);
			shieldHeld = true;
		} else {
			stopShield(mc);
		}
	}

	private void stopShield(Minecraft mc) {
		if (shieldHeld) {
			mc.options.keyUse.setDown(false);
			shieldHeld = false;
		}
	}

	private void aimAt(LocalPlayer p, AbstractClientPlayer t) {
		Vec3 eye = p.getEyePosition();
		Vec3 to = t.getBoundingBox().getCenter();
		double dx = to.x - eye.x;
		double dy = to.y - eye.y;
		double dz = to.z - eye.z;
		double flat = Math.sqrt(dx * dx + dz * dz);

		float wantYaw = (float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
		float wantPitch = (float) -(Mth.atan2(dy, flat) * 180.0 / Math.PI);

		float yawDiff = Mth.wrapDegrees(wantYaw - p.getYRot());
		float pitchDiff = wantPitch - p.getXRot();

		// dead zone: tiny errors are ignored, so the camera does not twitch
		float yawStep = Math.abs(yawDiff) < 0.6f ? 0.0f : Mth.clamp(yawDiff * 0.35f, -20.0f, 20.0f);
		float pitchStep = Math.abs(pitchDiff) < 1.0f ? 0.0f : Mth.clamp(pitchDiff * 0.3f, -10.0f, 10.0f);

		p.setYRot(p.getYRot() + yawStep);
		p.setXRot(Mth.clamp(p.getXRot() + pitchStep, -90.0f, 90.0f));
	}

	/** Swap to an axe from the hotbar, hit, swap back. Returns false if there is no axe. */
	private boolean axeStrike(Minecraft mc) {
		LocalPlayer p = mc.player;
		int prev = p.getInventory().getSelectedSlot();
		int axeSlot = -1;
		for (int i = 0; i < 9; i++) {
			if (p.getInventory().getItem(i).is(ItemTags.AXES)) {
				axeSlot = i;
				break;
			}
		}
		if (axeSlot == -1) return false;

		if (p.isUsingItem()) {
			mc.gameMode.releaseUsingItem(p);
		}
		if (axeSlot != prev) {
			p.getInventory().setSelectedSlot(axeSlot);
		}
		mc.gameMode.attack(p, target); // sends the slot change first, then the hit
		p.swing(InteractionHand.MAIN_HAND);
		if (axeSlot != prev) {
			p.getInventory().setSelectedSlot(prev);
		}
		return true;
	}

	private AbstractClientPlayer findTarget(Minecraft mc) {
		AbstractClientPlayer best = null;
		double bestDist = Double.MAX_VALUE;
		for (AbstractClientPlayer p : mc.level.players()) {
			if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
			double d = mc.player.distanceTo(p);
			if (d <= followRange && d < bestDist) {
				bestDist = d;
				best = p;
			}
		}
		return best;
	}
}
