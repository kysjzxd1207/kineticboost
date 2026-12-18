package com.kineticboost;

import com.kineticboost.config.KbConfig;
import com.kineticboost.config.KbSettings;
import com.kineticboost.core.KbDeferral;
import com.kineticboost.core.KbStats;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(KineticBoost.MOD_ID)
public class KineticBoost {

	public static final String MOD_ID = "kineticboost";

	public KineticBoost(IEventBus modEventBus, ModContainer modContainer) {
		modContainer.registerConfig(ModConfig.Type.COMMON, KbConfig.SPEC);

		NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
		NeoForge.EVENT_BUS.addListener(this::onServerTick);
		NeoForge.EVENT_BUS.addListener(this::onServerStopping);
	}

	/**
	 * Drains every coalesced kinetic network recalculation. This runs after all
	 * levels have ticked, so the deferred work lands within the same server tick
	 * that requested it.
	 */
	private void onServerTick(ServerTickEvent.Post event) {
		int flushed = KbDeferral.flushAll();
		if (flushed > 0 && KbSettings.logFlushes())
			KbLog.LOGGER.info("KineticBoost: flushed {} coalesced kinetic network(s)", Integer.valueOf(flushed));
	}

	private void onServerStopping(ServerStoppingEvent event) {
		KbDeferral.flushAll();
	}

	private void onRegisterCommands(RegisterCommandsEvent event) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("kineticboost")
				.executes(ctx -> {
					report(ctx.getSource());
					return 1;
				})
				.then(Commands.literal("stats").executes(ctx -> {
					report(ctx.getSource());
					return 1;
				}))
				.then(Commands.literal("reset")
						.requires(source -> source.hasPermission(2))
						.executes(ctx -> {
							KbStats.reset();
							ctx.getSource().sendSuccess(() -> Component.literal(
									"[KineticBoost] 统计已清零 / counters reset"), false);
							return 1;
						}));
		event.getDispatcher().register(root);
	}

	private static void report(CommandSourceStack source) {
		boolean active = KbSettings.networkCoalescingEnabled();
		String text = String.format(
				"[KineticBoost] 合并重算=%s (阈值 %d) | 同步去重=%s\n"
						+ "  本 tick 待结算网络: %d\n"
						+ "  已合并的重算请求: %d\n"
						+ "  结算批次: %d 次 / 实算网络: %d 个\n"
						+ "  跳过的重复全网同步: %d 次 (省下 %d 次成员写入)\n"
						+ "  结算异常: %d",
				active ? "开" : "关", Integer.valueOf(KbSettings.coalesceThreshold()),
				KbSettings.syncDedupEnabled() ? "开" : "关",
				Integer.valueOf(KbDeferral.pendingCount()),
				Long.valueOf(KbStats.DEFERRED_CALLS.get()),
				Long.valueOf(KbStats.FLUSH_BATCHES.get()),
				Long.valueOf(KbStats.FLUSHED_NETWORKS.get()),
				Long.valueOf(KbStats.SKIPPED_SYNCS.get()),
				Long.valueOf(KbStats.SKIPPED_MEMBER_SYNCS.get()),
				Long.valueOf(KbStats.FLUSH_FAILURES.get()));

		source.sendSuccess(() -> Component.literal(text), false);
	}
}
