package com.kineticboost.core;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Runtime counters, readable in game through {@code /kineticboost stats}.
 */
public final class KbStats {

	/** Recalculation requests that were merged into an already queued network. */
	public static final AtomicLong DEFERRED_CALLS = new AtomicLong();
	/** Number of tick-end flush runs that actually had work to do. */
	public static final AtomicLong FLUSH_BATCHES = new AtomicLong();
	/** Number of network recalculations performed by those flushes. */
	public static final AtomicLong FLUSHED_NETWORKS = new AtomicLong();
	/** Recalculations that threw; that network keeps its previous values. */
	public static final AtomicLong FLUSH_FAILURES = new AtomicLong();
	/** Unexpected errors inside the guard; after the first one coalescing is off. */
	public static final AtomicLong ERRORS = new AtomicLong();

	private KbStats() {
	}

	public static void reset() {
		DEFERRED_CALLS.set(0L);
		FLUSH_BATCHES.set(0L);
		FLUSHED_NETWORKS.set(0L);
		FLUSH_FAILURES.set(0L);
		ERRORS.set(0L);
	}
}
