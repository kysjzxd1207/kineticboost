package com.kineticboost.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kineticboost.core.KbHooks;

/**
 * The entire Mixin surface of KineticBoost.
 *
 * <p>Deliberately minimal: one {@code @Inject} into one public, no-arg method.
 * No {@code @Shadow}, no {@code @Unique} members, no interface injection and no
 * {@code @Pseudo}. Those are the constructs that turn into hard load-time
 * failures when the target mod shifts, and shadows in particular ignore
 * {@code require = 0}. Here, if the target method ever stops existing, the
 * injection is simply skipped and Create keeps its original behaviour.
 *
 * <p>All logic lives in {@link KbHooks}, which cannot throw into the game.
 */
@Mixin(targets = "com.simibubi.create.content.kinetics.KineticNetwork", remap = false)
public class KineticNetworkMixin {

	@Inject(method = "updateNetwork", at = @At("HEAD"), cancellable = true, require = 0)
	private void kineticboost$coalesceRecalculation(CallbackInfo ci) {
		if (KbHooks.coalesce(this))
			ci.cancel();
	}
}
