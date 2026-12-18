package com.kineticboost.config;

/**
 * Null-safe, exception-safe reads of the config values that Mixin-injected code
 * needs. Config values can legitimately be unavailable (early class loading,
 * config not yet baked), and a mixin must never throw in that situation, so every
 * accessor falls back to the built-in default.
 */
public final class KbSettings {

	private KbSettings() {
	}

	public static boolean networkCoalescingEnabled() {
		try {
			return KbConfig.COMMON.enableNetworkCoalescing.get();
		} catch (Throwable t) {
			return true;
		}
	}

	public static int coalesceThreshold() {
		try {
			return KbConfig.COMMON.coalesceThreshold.get();
		} catch (Throwable t) {
			return 16;
		}
	}

	public static boolean syncDedupEnabled() {
		try {
			return KbConfig.COMMON.enableSyncDedup.get();
		} catch (Throwable t) {
			return true;
		}
	}

	public static boolean logFlushes() {
		try {
			return KbConfig.COMMON.logFlushes.get();
		} catch (Throwable t) {
			return false;
		}
	}
}
