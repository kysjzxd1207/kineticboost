package com.kineticboost.config;

import org.apache.commons.lang3.tuple.Pair;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class KbConfig {

	public static final Common COMMON;
	public static final ModConfigSpec SPEC;

	static {
		Pair<Common, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(Common::new);
		COMMON = pair.getLeft();
		SPEC = pair.getRight();
	}

	private KbConfig() {
	}

	public static final class Common {

		/** Master switch for per-tick recalculation coalescing. */
		public final ModConfigSpec.BooleanValue enableNetworkCoalescing;
		/** Networks smaller than this keep Create's original synchronous behaviour. */
		public final ModConfigSpec.IntValue coalesceThreshold;
		/** Skip a full-network sync whose stress/capacity/size were already delivered. */
		public final ModConfigSpec.BooleanValue enableSyncDedup;
		/** Log a line whenever a flush batch runs. Debugging aid, very chatty. */
		public final ModConfigSpec.BooleanValue logFlushes;

		Common(ModConfigSpec.Builder builder) {
			enableNetworkCoalescing = builder
					.comment(
							"同一 tick 内对同一个动力学网络的重复全量重算，合并为一次结算。",
							"Coalesce repeated full-network recalculations of the same kinetic",
							"network into a single recalculation at the end of the server tick.",
							"Default: true")
					.define("enableNetworkCoalescing", true);

			coalesceThreshold = builder
					.comment(
							"只有成员数达到该值的网络才会被合并重算；小网络完全保持 Create 原行为。",
							"Networks with at least this many members are coalesced; smaller ones",
							"keep Create's original synchronous behaviour. 0 = coalesce everything.",
							"Range: 0 ~ 200000, default 16")
					.defineInRange("coalesceThreshold", 16, 0, 200000);

			enableSyncDedup = builder
					.comment(
							"当应力/产能/成员数都没有变化时，跳过向全网成员重复下发。",
							"Skip the full-network member sync when stress, capacity and member",
							"count are unchanged since the last delivery.",
							"Default: true")
					.define("enableSyncDedup", true);

			logFlushes = builder
					.comment(
							"每次结算时输出一行日志（调试用，日志量较大）。",
							"Log one line per flush batch. Debug only, very chatty.",
							"Default: false")
					.define("logFlushes", false);
		}
	}
}
