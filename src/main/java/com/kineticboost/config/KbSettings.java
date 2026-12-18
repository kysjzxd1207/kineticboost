package com.kineticboost.config;

/**
 * Exception-safe reads of the config values used by injected code. Config values
 * can legitimately be unavailable (early class loading, config not yet baked), and
 * nothing that runs inside a Create method call may throw, so every accessor falls
 * back to the built-in default.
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

	public static boolean logFlushes() {
		try {
			return KbConfig.COMMON.logFlushes.get();
		} catch (Throwable t) {
			return false;
		}
	}
}
