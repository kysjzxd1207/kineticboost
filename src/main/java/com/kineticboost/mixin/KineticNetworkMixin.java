package com.kineticboost.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kineticboost.config.KbSettings;
import com.kineticboost.core.KbDeferral;
import com.kineticboost.core.KbNetworkDuck;
import com.kineticboost.core.KbStats;

/**
 * Optimizations for {@code com.simibubi.create.content.kinetics.KineticNetwork}.
 *
 * <h2>1. Recalculation coalescing (O(n^2) -&gt; O(n))</h2>
 * {@code KineticBlockEntity.tick()} drains its own {@code networkDirty} flag by
 * calling {@code network.updateNetwork()}, and every such call rescans the entire
 * network. When many members of one network are dirty in the same tick (world
 * load, schematic paste, contraption assembly, redstone toggling a row of
 * machines) the same network is fully rescanned once per dirty member.
 *
 * <p>The injected guard turns those repeated calls into a single queue entry per
 * network and lets the server tick finish the work once.
 *
 * <h2>2. Redundant sync suppression</h2>
 * {@code sync()} pushes stress/capacity/size into every member block entity. If
 * those three values are identical to the ones already delivered, the push is a
 * no-op by definition (members only derive {@code overStressed} from them), so it
 * is skipped. The invariant is maintained by induction: {@code sync()} is the only
 * place that writes member stress, and add/remove change the member count, which is
 * part of the comparison.
 *
 * <p>Everything here is additive: no method body is overwritten, every injection
 * uses {@code require = 0} and the whole config is {@code required = false}, so a
 * Create update that renames or removes these methods degrades to vanilla Create
 * behaviour instead of crashing.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.KineticNetwork", remap = false)
public abstract class KineticNetworkMixin implements KbNetworkDuck {

	/** Current network stress, private in Create. */
	@Shadow
	private float currentStress;

	/** Current network capacity, private in Create. */
	@Shadow
	private float currentCapacity;

	@Shadow
	public abstract void updateNetwork();

	@Shadow
	public abstract int getSize();

	@Unique
	private boolean kb$hasSynced;

	@Unique
	private float kb$syncedStress;

	@Unique
	private float kb$syncedCapacity;

	@Unique
	private int kb$syncedSize;

	/**
	 * Defer a recalculation request instead of running it immediately, but only
	 * for networks that are big enough for the amortisation to be worth it.
	 */
	@Inject(method = { "updateNetwork", "updateStress", "updateCapacity" }, at = @At("HEAD"), cancellable = true, require = 0)
	private void kb$coalesceRecalculation(CallbackInfo ci) {
		if (KbDeferral.isBypassing())
			return;
		if (!KbSettings.networkCoalescingEnabled())
			return;

		int size = this.getSize();
		if (size < KbSettings.coalesceThreshold())
			return;

		KbDeferral.defer(this);
		ci.cancel();
	}

	/**
	 * Skip a member sync whose payload is identical to the last one delivered.
	 */
	@Inject(method = "sync", at = @At("HEAD"), cancellable = true, require = 0)
	private void kb$skipRedundantSync(CallbackInfo ci) {
		if (!KbSettings.syncDedupEnabled())
			return;

		int size = this.getSize();
		boolean identical = kb$hasSynced
				&& kb$syncedSize == size
				&& Float.compare(kb$syncedStress, this.currentStress) == 0
				&& Float.compare(kb$syncedCapacity, this.currentCapacity) == 0;

		if (identical) {
			KbStats.SKIPPED_SYNCS.incrementAndGet();
			KbStats.SKIPPED_MEMBER_SYNCS.addAndGet(size);
			ci.cancel();
			return;
		}

		kb$hasSynced = true;
		kb$syncedStress = this.currentStress;
		kb$syncedCapacity = this.currentCapacity;
		kb$syncedSize = size;
	}

	@Override
	public void kb$flushNow() {
		this.updateNetwork();
	}

	@Override
	public int kb$memberCount() {
		return this.getSize();
	}
}
