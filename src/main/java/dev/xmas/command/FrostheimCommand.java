// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.command;

import com.mojang.brigadier.context.CommandContext;
import dev.xmas.frostheim.FireplaceTravel;
import dev.xmas.frostheim.Frostheim;
import dev.xmas.frostheim.FrostheimWeather;
import dev.xmas.village.Hamlets;
import dev.xmas.village.Village;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.Vec3;

/**
 * Commands for the world of Frostheim (owner, 2026-12-30); {@code /xmas} keeps the ones about Christmas. Ops only.
 *
 * <p>{@code /frostheim go [players]}: there without a fireplace, to where one from here would lead; {@code /frostheim home
 * [players]}: back to where they'd respawn, or the Overworld's spawn if their bed is in Frostheim.
 *
 * <p>{@code /frostheim village}: how far Santa's village is; {@code go} takes you to its gates; {@code elves} to the nearest of the elves' small ones, {@code giants} of the Frost Giants', {@code castle} to a frozen castle and {@code yeti} to a yeti's cave; {@code save} writes it, as it
 * stands now, to the folder xmas_village, to be put in the mod.
 *
 * <p>{@code /frostheim snow}: is it snowing, and how long for; {@code on} and {@code off} change it, for a while.
 */
public final class FrostheimCommand {
	private FrostheimCommand() {}

	private interface Trip {
		void send(ServerPlayer player);
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, selection) -> dispatcher.register(Commands.literal("frostheim")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("go")
						.executes(ctx -> go(ctx, List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("players", EntityArgument.players())
								.executes(ctx -> go(ctx, EntityArgument.getPlayers(ctx, "players")))))
				.then(Commands.literal("home")
						.executes(ctx -> home(ctx, List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("players", EntityArgument.players())
								.executes(ctx -> home(ctx, EntityArgument.getPlayers(ctx, "players")))))
				.then(Commands.literal("village")
						.executes(FrostheimCommand::village)
						.then(Commands.literal("go").executes(FrostheimCommand::toVillage))
						.then(Commands.literal("elves").executes(ctx -> toSmall(ctx, Hamlets.ELVES)))
						.then(Commands.literal("giants").executes(ctx -> toSmall(ctx, Hamlets.GIANTS)))
						.then(Commands.literal("castle").executes(ctx -> toSmall(ctx, Hamlets.CASTLES)))
						.then(Commands.literal("yeti").executes(FrostheimCommand::toYeti))
						.then(Commands.literal("save").executes(FrostheimCommand::saveVillage)))
				.then(Commands.literal("snow")
						.executes(FrostheimCommand::weather)
						.then(Commands.literal("on").executes(ctx -> snow(ctx, true)))
						.then(Commands.literal("off").executes(ctx -> snow(ctx, false))))));
	}

	private static int go(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
		ServerLevel to = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		if (to == null) return none(ctx);
		return trip(ctx, players, true, p -> {
			double scale = p.level().dimension() == Level.OVERWORLD ? 1 / to.dimensionType().coordinateScale() : 0;
			BlockPos at = FireplaceTravel.landing(to, BlockPos.containing(p.getX() * scale, 0, p.getZ() * scale));
			p.teleport(new TeleportTransition(to, Vec3.atBottomCenterOf(at), Vec3.ZERO, p.getYRot(), p.getXRot(), Set.of(), TeleportTransition.DO_NOTHING));
		});
	}

	private static int home(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
		return trip(ctx, players, false, p -> {
			p.teleport(FireplaceTravel.home(p, TeleportTransition.DO_NOTHING));
		});
	}

	/** Moves only those on the wrong side. */
	private static int trip(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players, boolean there, Trip trip) {
		int moved = 0;
		for (ServerPlayer p : players) {
			if ((p.level().dimension() == Frostheim.LEVEL) == there) continue;
			trip.send(p);
			moved++;
		}
		int n = moved;
		if (n == 0) {
			ctx.getSource().sendFailure(Component.translatable(there ? "commands.xmas.frostheim.go.already" : "commands.xmas.frostheim.home.already"));
		} else {
			ctx.getSource().sendSuccess(() -> Component.translatable(there ? "commands.xmas.frostheim.go" : "commands.xmas.frostheim.home", n), true);
		}
		return n;
	}

	private static int snow(CommandContext<CommandSourceStack> ctx, boolean on) {
		if (ctx.getSource().getServer().getLevel(Frostheim.LEVEL) == null) return none(ctx);
		FrostheimWeather.set(ctx.getSource().getServer(), on);
		ctx.getSource().sendSuccess(() -> Component.translatable(on ? "commands.xmas.frostheim.snow.on" : "commands.xmas.frostheim.snow.off"), true);
		return 1;
	}

	private static int village(CommandContext<CommandSourceStack> ctx) {
		ServerLevel level = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		Village.Site site = level == null ? null : Village.site(level);
		if (site == null) return none(ctx);
		BlockPos at = site.onPlan(0, 1, 0);
		ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.frostheim.village", at.getX(), at.getY(), at.getZ(), Component.translatable("commands.xmas.frostheim.village.look." + site.look())), false);
		return 1;
	}

	/** Outside the gates, looking at them. */
	private static int toVillage(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerLevel level = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		Village.Site site = level == null ? null : Village.site(level);
		if (site == null) return none(ctx);
		player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(site.onPlan(4, 1, 108)), Vec3.ZERO, 180 + 90 * site.turns(), 0, Set.of(), TeleportTransition.DO_NOTHING));
		return 1;
	}

	/** To the way into the nearest yeti's cave. */
	private static int toYeti(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerLevel level = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		if (level == null) return none(ctx);
		var cave = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, dev.xmas.Xmas.id("yeti_cave")));
		var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(cave), player.level() == level ? player.blockPosition() : BlockPos.ZERO, 60, false);
		var start = found == null ? null : level.getChunk(found.getFirst()).getStartForStructure(cave.value());
		if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof dev.xmas.yeti.YetiCave.Piece piece) || Village.near(level, piece.middle(), 3)) {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.frostheim.yeti.none"));
			return 0;
		}
		BlockPos at = FireplaceTravel.landing(level, piece.mouth()), in = piece.middle();
		float yaw = (float) Math.toDegrees(Math.atan2(at.getX() - in.getX(), in.getZ() - at.getZ()));
		player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(at), Vec3.ZERO, yaw, 0, Set.of(), TeleportTransition.DO_NOTHING));
		return 1;
	}

	/** To the nearest of the elves' small villages, the giants', or a frozen castle: outside its gate. */
	private static int toSmall(CommandContext<CommandSourceStack> ctx, Hamlets kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ServerLevel level = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		if (level == null) return none(ctx);
		Village.Site site = kind.nearest(level, player.level() == level ? player.blockPosition() : BlockPos.ZERO, 5);
		if (site == null) {
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.frostheim.village.small.none"));
			return 0;
		}
		BlockPos at = FireplaceTravel.landing(level, site.onPlan(0, 1, kind == Hamlets.CASTLES ? 58 : 40));
		player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(at), Vec3.ZERO, 180 + 90 * site.turns(), 0, Set.of(), TeleportTransition.DO_NOTHING));
		return 1;
	}

	private static int saveVillage(CommandContext<CommandSourceStack> ctx) {
		ServerLevel level = ctx.getSource().getServer().getLevel(Frostheim.LEVEL);
		Village.Site site = level == null ? null : Village.site(level);
		if (site == null) return none(ctx);
		java.nio.file.Path folder = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("xmas_village");
		try {
			int files = Village.save(level, folder);
			ctx.getSource().sendSuccess(() -> Component.translatable("commands.xmas.frostheim.village.save", files, folder.toString()), true);
			return files;
		} catch (java.io.IOException | IllegalStateException e) {
			dev.xmas.Xmas.LOG.error("Couldn't save the village", e);
			ctx.getSource().sendFailure(Component.translatable("commands.xmas.frostheim.village.save.failed", String.valueOf(e.getMessage())));
			return 0;
		}
	}

	private static int weather(CommandContext<CommandSourceStack> ctx) {
		WeatherData now = FrostheimWeather.get(ctx.getSource().getServer());
		int minutes = Math.max(1, Math.round(Math.max(now.getClearWeatherTime(), now.getRainTime()) / 1200f));
		ctx.getSource().sendSuccess(() -> Component.translatable(now.isRaining() ? "commands.xmas.frostheim.snow.snowing" : "commands.xmas.frostheim.snow.clear", minutes), false);
		return now.isRaining() ? 1 : 0;
	}

	private static int none(CommandContext<CommandSourceStack> ctx) {
		ctx.getSource().sendFailure(Component.translatable("commands.xmas.frostheim.none"));
		return 0;
	}
}
