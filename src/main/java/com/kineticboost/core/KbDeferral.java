package com.kineticboost.core;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.kineticboost.KbLog;

/**
 * Per-tick queue of kinetic networks whose recalculation was coalesced.
 *
 * <p>Why this exists: in Create 6, {@code KineticBlockEntity.tick()} calls
 * {@code KineticNetwork.updateNetwork()} on every block entity that still has its
 * {@code networkDirty} flag set. Each of those calls walks the <em>whole</em>
 * network, so a network of n blocks where n blocks are dirty costs O(n^2) per
 * tick. Collapsing the requests to one recalculation per network per tick makes
 * that O(n).
 *
 * <p>The queue is drained at the end of every server tick, so the oldest possible
 * staleness of a stress value is one tick, which is exactly the granularity
 * Create itself works at.
 */
public final class KbDeferral {

	private static final Map<Object, Boolean> PENDING = new IdentityHashMap<Object, Boolean>();

	/**
	 * Guards re-entry: while a deferred recalculation is running, the injected
	 * guard must let every nested {@code updateNetwork/updateStress/updateCapacity}
	 * call through.
	 */
	private static volatile boolean bypassing = false;

	private KbDeferral() {
	}

	public static boolean isBypassing() {
		return bypassing;
	}

	public static int pendingCount() {
		synchronized (PENDING) {
			return PENDING.size();
		}
	}

	public static void defer(Object network) {
		if (network == null)
			return;
		synchronized (PENDING) {
			PENDING.put(network, Boolean.TRUE);
		}
		KbStats.DEFERRED_CALLS.incrementAndGet();
	}

	/**
	 * Runs every queued recalculation and clears the queue.
	 *
	 * @return how many networks were flushed
	 */
	public static int flushAll() {
		List<Object> snapshot;
		synchronized (PENDING) {
			if (PENDING.isEmpty())
				return 0;
			snapshot = new ArrayList<Object>(PENDING.keySet());
			PENDING.clear();
		}

		boolean previous = bypassing;
		bypassing = true;
		int flushed = 0;
		try {
			for (int i = 0; i < snapshot.size(); i++) {
				Object network = snapshot.get(i);
				if (!(network instanceof KbNetworkDuck))
					continue;
				try {
					((KbNetworkDuck) network).kb$flushNow();
					flushed++;
				} catch (Throwable t) {
					KbStats.FLUSH_FAILURES.incrementAndGet();
					KbLog.LOGGER.error("KineticBoost: deferred kinetic network recalculation failed, "
							+ "dropping this update", t);
				}
			}
		} finally {
			bypassing = previous;
		}

		KbStats.FLUSH_BATCHES.incrementAndGet();
		KbStats.FLUSHED_NETWORKS.addAndGet(flushed);
		return flushed;
	}
}
