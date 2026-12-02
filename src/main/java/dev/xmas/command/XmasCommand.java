// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.xmas.gift.XmasDate;
import java.time.MonthDay;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/**
 * {@code /xmas date} (ops only): show the date the mod uses; {@code /xmas date MM-DD} pretends it is that day (this
 * year); {@code /xmas date real} goes back to the server clock. Kept in memory only.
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
								.executes(XmasCommand::set))));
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
			XmasDate.setOverride(null);
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.date.real", XmasDate.today().toString()), true);
			return 1;
		}
		MonthDay day = XmasDate.parse(arg);
		if (day == null) {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.date.bad", arg));
			return 0;
		}
		XmasDate.setOverride(day);
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.date.pretend", XmasDate.today().toString()), true);
		return 1;
	}
}
