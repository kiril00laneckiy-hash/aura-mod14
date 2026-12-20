package com.example.aura.mixin;

import com.example.aura.AuraClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.21.11 sky and fog are driven by "environment attributes" that the camera reads.
 * We replace some of them on the client only: dark night sky with a purple horizon glow, moon instead of sun, stars, no clouds, fog.
 * A value is only replaced when it has the same type (Integer / Float) as the original.
 */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class EnvironmentAttributeProbeMixin {

	@Inject(method = "getValue", at = @At("RETURN"), cancellable = true, require = 0)
	private void aura$attributes(EnvironmentAttribute<?> attribute, float tickProgress,
			CallbackInfoReturnable<Object> cir) {
		if (!AuraClient.nightSky && !AuraClient.fog) return;
		var key = BuiltInRegistries.ENVIRONMENT_ATTRIBUTE.getKey(attribute);
		if (key == null) return;
		String id = key.getPath();
		Object cur = cir.getReturnValue();

		if (AuraClient.nightSky) {
			if (id.endsWith("sky_color")) {
				setInt(cir, cur, 0x080320);          // deep dark night sky
			} else if (id.endsWith("cloud_color")) {
				setInt(cir, cur, 0x00000000);        // no clouds
			} else if (id.endsWith("sunrise_sunset_color")) {
				setInt(cir, cur, 0x00000000);
			} else if (id.endsWith("sun_angle")) {
				setFloat(cir, cur, 180.0f);          // sun under the horizon
			} else if (id.endsWith("moon_angle")) {
				setFloat(cir, cur, 20.0f);           // moon high in the sky
			} else if (id.endsWith("fog_color") && !id.contains("water")) {
				setInt(cir, cur, 0x7A2BE0);          // purple glow on the horizon
			} else if (id.endsWith("star_brightness")) {
				setFloat(cir, cur, 1.0f);            // full stars
			}
		}
		if (AuraClient.fog) {
			if (id.endsWith("fog_color") && !id.contains("water") && !AuraClient.nightSky) {
				setInt(cir, cur, 0xC9B8E8);          // light violet haze
			} else if (id.endsWith("fog_start_distance") && !id.contains("water")) {
				setFloat(cir, cur, 1.0f);
			} else if (id.endsWith("fog_end_distance") && !id.contains("water")
					&& !id.contains("sky") && !id.contains("cloud")) {
				setFloat(cir, cur, 56.0f);
			}
		}
	}

	private static void setInt(CallbackInfoReturnable<Object> cir, Object cur, int v) {
		if (cur instanceof Integer) cir.setReturnValue(Integer.valueOf(v));
	}

	private static void setFloat(CallbackInfoReturnable<Object> cir, Object cur, float v) {
		if (cur instanceof Float) cir.setReturnValue(Float.valueOf(v));
	}
}
