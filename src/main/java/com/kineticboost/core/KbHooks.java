package com.kineticboost.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

import com.kineticboost.KbLog;
import com.kineticboost.config.KbSettings;

/**
 * The only bridge between the Mixin and the rest of the mod.
 *
 * <p>Design rule: nothing here is allowed to throw into the game. Every entry
 * point is wrapped in {@code catch (Throwable)} and, on the first failure, the
 * affected behaviour is disabled permanently and logged once. Reflective lookup
 * is used instead of {@code @Shadow} on purpose, so a Create update can never
 * turn a missing member into a Mixin-level hard failure (shadows ignore
 * {@code require = 0} and abort the whole mixin).
 *
 * <p>If any reflective lookup fails, {@link #coalesce(Object)} simply returns
 * {@code false}, which means "do not cancel" -> Create's original code runs.
 * The worst possible outcome is therefore that the mod does nothing.
 */
public final class KbHooks {

	private static final int MAX_PENDING = 8192;

	/** {@code KineticNetwork#getSize()}, cached per target class. */
	private static final ClassValue<MethodHandle> SIZE = new ClassValue<MethodHandle>() {
		@Override
		protected MethodHandle computeValue(Class<?> type) {
			return find(type, "getSize");
		}
	};

	/** {@code KineticNetwork#updateNetwork()}, cached per target class. */
	private static final ClassValue<MethodHandle> UPDATE = new ClassValue<MethodHandle>() {
		@Override
		protected MethodHandle computeValue(Class<?> type) {
			return find(type, "updateNetwork");
		}
	};

	private static volatile boolean disabled;

	private KbHooks() {
	}

	private static MethodHandle find(Class<?> type, String name) {
		try {
			return MethodHandles.publicLookup().unreflect(type.getMethod(name));
		} catch (Throwable t) {
			KbLog.LOGGER.warn("KineticBoost: could not resolve {}.{}() - coalescing stays off",
					type.getName(), name);
			return null;
		}
	}

	public static int sizeOf(Object network) {
		MethodHandle handle = SIZE.get(network.getClass());
		if (handle == null)
			return 0;
		try {
			Object value = handle.invoke(network);
			return value instanceof Integer ? ((Integer) value).intValue() : 0;
		} catch (Throwable t) {
			return 0;
		}
	}

	/**
	 * Runs the real recalculation, ignoring the coalescing guard.
	 *
	 * @return true when the recalculation actually ran
	 */
	public static boolean flush(Object network) {
		MethodHandle handle = UPDATE.get(network.getClass());
		if (handle == null)
			return false;
		try {
			handle.invoke(network);
			return true;
		} catch (Throwable t) {
			KbStats.FLUSH_FAILURES.incrementAndGet();
			KbLog.LOGGER.error("KineticBoost: deferred kinetic network recalculation failed; "
					+ "this network keeps its previous stress values", t);
			return false;
		}
	}

	/**
	 * Decides whether the current {@code updateNetwork()} call should be
	 * deferred to the end of the tick.
	 *
	 * @return true when the caller must cancel the original method
	 */
	public static boolean coalesce(Object network) {
		if (disabled)
			return false;
		try {
			if (KbDeferral.isBypassing())
				return false;
			if (!KbSettings.networkCoalescingEnabled())
				return false;

			// Refuse to defer unless we are certain we can flush later on.
			if (UPDATE.get(network.getClass()) == null || SIZE.get(network.getClass()) == null)
				return false;

			int size = sizeOf(network);
			if (size < KbSettings.coalesceThreshold())
				return false;

			if (KbDeferral.pendingCount() >= MAX_PENDING)
				return false;

			return KbDeferral.defer(network);
		} catch (Throwable t) {
			disabled = true;
			KbStats.ERRORS.incrementAndGet();
			KbLog.LOGGER.error("KineticBoost: coalescing disabled after an unexpected error. "
					+ "Create keeps running with its original logic", t);
			return false;
		}
	}
}
