package com.kineticboost.core;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-tick queue of kinetic networks whose recalculation was coalesced.
 *
 * <p>Why this exists: {@code KineticBlockEntity.tick()} drains its own
 * {@code networkDirty} flag by calling {@code network.updateNetwork()}, and every
 * such call rescans the whole network. When many members of one network are dirty
 * in the same tick (world load, schematic paste, contraption assembly, redstone
 * toggling a row of machines) the same network is fully rescanned once per dirty
 * member, i.e. O(n^2) per tick. Collapsing those requests to one recalculation per
 * network makes it O(n).
 *
 * <p>The queue is cleared at the end of every server tick, so it never holds a
 * network across ticks and cannot leak.
 */
public final class KbDeferral {

	private static final Map<Object, Boolean> PENDING = new IdentityHashMap<Object, Boolean>();

	/**
	 * Guards re-entry: while a deferred recalculation is running, the injected
	 * guard must let the call through instead of queueing it again.
	 */
	private static volatile boolean bypassing;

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

	/**
	 * @return true when the network was queued (so the caller must cancel the
	 *         original method), false when it was already queued or the queue is
	 *         full
	 */
	public static boolean defer(Object network) {
		if (network == null)
			return false;
		synchronized (PENDING) {
			if (PENDING.containsKey(network))
				return true;
			PENDING.put(network, Boolean.TRUE);
		}
		KbStats.DEFERRED_CALLS.incrementAndGet();
		return true;
	}

	/**
	 * Runs every queued recalculation and clears the queue.
	 *
	 * @return how many networks were recalculated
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
				if (KbHooks.flush(snapshot.get(i)))
					flushed++;
			}
		} finally {
			bypassing = previous;
		}

		KbStats.FLUSH_BATCHES.incrementAndGet();
		KbStats.FLUSHED_NETWORKS.addAndGet(flushed);
		return flushed;
	}
}
