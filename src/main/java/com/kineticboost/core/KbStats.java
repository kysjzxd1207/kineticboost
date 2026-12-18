package com.kineticboost.core;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Runtime counters, readable in game through {@code /kineticboost stats}.
 */
public final class KbStats {

	/** Recalculation requests that were dropped because the network was already queued. */
	public static final AtomicLong DEFERRED_CALLS = new AtomicLong();
	/** Number of tick-end flush runs that actually had work to do. */
	public static final AtomicLong FLUSH_BATCHES = new AtomicLong();
	/** Number of network recalculations performed by those flushes. */
	public static final AtomicLong FLUSHED_NETWORKS = new AtomicLong();
	/** Full-network syncs skipped because the values were already delivered. */
	public static final AtomicLong SKIPPED_SYNCS = new AtomicLong();
	/** Member writes saved by those skipped syncs. */
	public static final AtomicLong SKIPPED_MEMBER_SYNCS = new AtomicLong();
	/** Exceptions thrown while flushing; logged, never rethrown into the game loop. */
	public static final AtomicLong FLUSH_FAILURES = new AtomicLong();

	private KbStats() {
	}

	public static void reset() {
		DEFERRED_CALLS.set(0L);
		FLUSH_BATCHES.set(0L);
		FLUSHED_NETWORKS.set(0L);
		SKIPPED_SYNCS.set(0L);
		SKIPPED_MEMBER_SYNCS.set(0L);
		FLUSH_FAILURES.set(0L);
	}
}
