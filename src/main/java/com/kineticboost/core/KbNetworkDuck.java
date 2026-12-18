package com.kineticboost.core;

/**
 * Duck interface that is merged into Create's
 * {@code com.simibubi.create.content.kinetics.KineticNetwork} by
 * {@code com.kineticboost.mixin.KineticNetworkMixin}.
 *
 * <p>KineticBoost never references a Create type directly at compile time. All
 * cross-mod interaction goes through this interface, which keeps the build free
 * of any Create dependency and makes the mod tolerant of Create updates.
 */
public interface KbNetworkDuck {

	/**
	 * Runs the deferred network recalculation once, ignoring the coalescing
	 * guard. Called by the flusher with the bypass flag set.
	 */
	void kb$flushNow();

	/**
	 * @return the number of loaded members plus the unloaded-member counter,
	 *         i.e. the value Create reports as the network size.
	 */
	int kb$memberCount();
}
