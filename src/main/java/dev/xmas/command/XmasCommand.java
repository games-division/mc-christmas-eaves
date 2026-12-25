// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.command;

import dev.xmas.town.TownLights;
import dev.xmas.town.TownLightsData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.xmas.gift.XmasDate;
import dev.xmas.santa.Santa;
import dev.xmas.santa.SantaData;
import dev.xmas.santa.SantaFlight;
import dev.xmas.santa.SantaLedger;
import dev.xmas.santa.SantaRules;
import dev.xmas.santa.WildPines;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /xmas date} (ops only): show the date the mod uses; {@code /xmas date MM-DD} pretends it is that day (this
 * year); {@code /xmas date real} goes back to the server clock. Kept in memory only.
 *
 * <p>{@code /xmas santa presents [players]}: leaves their three presents now, and nothing else; also uses nothing up.
 *
 * <p>{@code /xmas santa test [players]}: a pretend visit now, whatever the date, that uses nothing up
 * ({@link Santa#testVisit}), fly-over included; {@code /xmas santa fly} is just the fly-over.
 *
 * <p>{@code /xmas pine}: decorates the nearest wild pine now ({@link WildPines}).
 *
 * <p>{@code /xmas santa status} lists this Christmas's players and gifts; {@code /xmas santa run} wraps this year's
 * gifts now (whatever the date) and delivers to online players; {@code /xmas santa reset} forgets this year's gifts
 * and stockings, unclaimed gifts included (for testing). "This year" is the season's Christmas (25 Dec – 6 Jan) or the
 * calendar year, from {@link XmasDate#today()}.
 */
public final class XmasCommand {
	private XmasCommand() {}

	private static final SuggestionProvider<CommandSourceStack> DAYS =
			(ctx, b) -> SharedSuggestionProvider.suggest(new String[] {"real", "12-24", "12-25", "12-26"}, b);

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, selection) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("xmas")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("date")
						.executes(XmasCommand::show)
						.then(Commands.argument("day", StringArgumentType.word()).suggests(DAYS)
								.executes(XmasCommand::set)))
				.then(Commands.literal("lights")
						.then(Commands.literal("on").executes(ctx -> {
							TownLights.startNow(ctx.getSource().getServer(), null);
							return 1;
						}))
						.then(Commands.literal("off").executes(ctx -> {
							TownLights.off(ctx.getSource().getServer());
							return 1;
						}))
						.then(Commands.literal("cancel").executes(ctx -> {
							TownLights.cancel(ctx.getSource().getServer(), ctx.getSource().getDisplayName());
							return 1;
						}))
						.then(Commands.literal("status").executes(XmasCommand::lightsStatus)))
				.then(Commands.literal("pine").executes(XmasCommand::pine))
				.then(Commands.literal("santa")
						.then(Commands.literal("status").executes(XmasCommand::santaStatus))
						.then(Commands.literal("presents")
								.executes(ctx -> santaPresents(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
								.then(Commands.argument("players", EntityArgument.players())
										.executes(ctx -> santaPresents(ctx, EntityArgument.getPlayers(ctx, "players")))))
						.then(Commands.literal("test")
								.executes(ctx -> santaTest(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
								.then(Commands.argument("players", EntityArgument.players())
										.executes(ctx -> santaTest(ctx, EntityArgument.getPlayers(ctx, "players")))))
						.then(Commands.literal("fly").executes(XmasCommand::santaFly))
						.then(Commands.literal("run").executes(XmasCommand::santaRun))
						.then(Commands.literal("reset").executes(XmasCommand::santaReset))));
	}

	private static int santaStatus(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		SantaData data = SantaData.get(server);
		SantaLedger l = data.ledger();
		int year = SantaRules.currentYear(XmasDate.today());
		SantaLedger.Year y = l.year(year);
		long pending = data.pending().stream().filter(p -> p.year() == year).count();
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.status", year,
				XmasDate.today().toString(), y.seen().size(), names(l, y.seen()), y.generated().size(), pending,
				y.claimed().size(), y.stockings().size(), data.pending().size(), l.lastSeen().size()), false);
		return y.seen().size();
	}

	private static String names(SantaLedger l, Set<UUID> ids) {
		return ids.isEmpty() ? "-" : ids.stream().map(l::name).collect(Collectors.joining(", "));
	}

	private static int santaPresents(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
		for (ServerPlayer p : players) {
			Santa.TestVisit v = Santa.leavePresents(p);
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.presents",
					p.getDisplayName(), v.underTree(), v.carried()), true);
		}
		return players.size();
	}

	private static int santaTest(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
		for (ServerPlayer p : players) {
			Santa.TestVisit v = Santa.testVisit(p);
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.test",
					p.getDisplayName(), v.underTree(), v.carried(), v.stockings()), true);
		}
		SantaFlight.launch(ctx.getSource().getServer());
		return players.size();
	}

	private static int pine(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		net.minecraft.core.BlockPos at = WildPines.decorateNearest(ctx.getSource().getPlayerOrException());
		if (at == null) {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.pine.none"));
			return 0;
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.pine", at.toShortString()), true);
		return 1;
	}

	private static int santaFly(CommandContext<CommandSourceStack> ctx) {
		int seeing = SantaFlight.launch(ctx.getSource().getServer());
		if (seeing == 0) {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.santa.fly.nobody"));
		} else {
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.fly", seeing), true);
		}
		return seeing;
	}

	private static int santaRun(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		SantaData data = SantaData.get(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Santa.seen(data, p);
		}
		int year = SantaRules.currentYear(XmasDate.today());
		int made = Santa.generate(server, data, year);
		int delivered = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			delivered += Santa.deliver(data, p, 0);
		}
		int d = delivered;
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.run", made, year, d), true);
		return made;
	}

	private static int santaReset(CommandContext<CommandSourceStack> ctx) {
		int year = SantaRules.currentYear(XmasDate.today());
		SantaData.get(ctx.getSource().getServer()).reset(year);
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.santa.reset", year), true);
		return 1;
	}

	private static int lightsStatus(CommandContext<CommandSourceStack> ctx) {
		TownLightsData data = TownLightsData.get(ctx.getSource().getServer());
		ctx.getSource().sendSuccess(() -> Component.translatable(data.on() ? "commands.xmas.lights.on" : "commands.xmas.lights.off",
				data.size()), false);
		if (data.at() != null) {
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.lights.at", TownLights.format(data.at())), false);
		}
		return data.size();
	}

	private static int show(CommandContext<CommandSourceStack> ctx) {
		MonthDay o = XmasDate.override();
		ctx.getSource().sendSuccess(() -> o == null
				? Component.translatable("commands.xmas.date.real", XmasDate.today().toString())
				: Component.translatable("commands.xmas.date.pretend", XmasDate.today().toString()), false);
		return 1;
	}

	private static int set(CommandContext<CommandSourceStack> ctx) {
		String arg = StringArgumentType.getString(ctx, "day");
		if (arg.equalsIgnoreCase("real")) {
			XmasDate.setOverride((MonthDay) null);
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.date.real", XmasDate.today().toString()), true);
			return 1;
		}
		MonthDay day = XmasDate.parse(arg);
		LocalDate full = day == null ? XmasDate.parseFull(arg) : null;
		if (full != null) {
			XmasDate.setOverride(full);
		} else if (day != null) {
			XmasDate.setOverride(day);
		} else {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.date.bad", arg));
			return 0;
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.date.pretend", XmasDate.today().toString()), true);
		return 1;
	}
}
