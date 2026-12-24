// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.town;

import dev.xmas.registry.ModBlocks;
import it.unimi.dsi.fastutil.ints.IntList;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * The town light switch-on (owner, 2026-12-24): every controller that has joined lights up together, at a date and time
 * on the server's own clock, after a countdown everyone online sees. Always the real clock, never {@code /xmas date}.
 */
public final class TownLights {
	private TownLights() {}

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH);
	private static final int ROCKETS = 8, ROCKET_GAP = 12;
	private static final int[] COLOURS = {0xD82020, 0x20A030, 0xF8C82E, 0xFFFFFF};

	private static long lastSeconds = Long.MAX_VALUE;
	private static int rocketTicks;

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TownSwitchPayload.TYPE, TownSwitchPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(UseTownSwitchPayload.TYPE, UseTownSwitchPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(UseTownSwitchPayload.TYPE, (payload, ctx) -> use(ctx.player(), payload));
		ServerTickEvents.END_SERVER_TICK.register(TownLights::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			lastSeconds = Long.MAX_VALUE;
			rocketTicks = 0;
		});
	}

	public static String format(LocalDateTime t) {
		return WHEN.format(t);
	}

	public static void open(ServerPlayer player, BlockPos pos) {
		TownLightsData data = TownLightsData.get(player.level().getServer());
		ServerPlayNetworking.send(player, new TownSwitchPayload(pos, TownLightsData.seconds(LocalDateTime.now()),
				data.at() == null ? -1 : TownLightsData.seconds(data.at()), data.on(), data.size()));
	}

	private static void use(ServerPlayer player, UseTownSwitchPayload payload) {
		ServerLevel level = player.level();
		if (!player.isWithinBlockInteractionRange(payload.pos(), 4) || !level.getBlockState(payload.pos()).is(ModBlocks.TOWN_LIGHT_SWITCH)) {
			return;
		}
		MinecraftServer server = level.getServer();
		GlobalPos pos = GlobalPos.of(level.dimension(), payload.pos());
		switch (payload.action()) {
			case UseTownSwitchPayload.SET -> {
				// A date the client could really have picked: at most two years out.
				long now = TownLightsData.seconds(LocalDateTime.now());
				if (payload.at() <= now || payload.at() > now + 2 * 366 * 86400L) {
					player.sendOverlayMessage(Component.translatable("message.xmas.town_past"));
					return;
				}
				set(server, TownLightsData.time(payload.at()), pos, player.getDisplayName());
			}
			case UseTownSwitchPayload.CANCEL -> cancel(server, player.getDisplayName());
			case UseTownSwitchPayload.NOW -> startNow(server, pos);
			case UseTownSwitchPayload.OFF -> off(server);
			default -> { }
		}
	}

	/** Sets the date and time, and tells everyone. */
	public static void set(MinecraftServer server, LocalDateTime at, @Nullable GlobalPos pos, Component who) {
		schedule(server, at, pos);
		say(server, Component.translatable("message.xmas.town_set", who, format(at)));
	}

	public static void cancel(MinecraftServer server, Component who) {
		TownLightsData data = TownLightsData.get(server);
		if (data.at() != null) {
			schedule(server, null, null);
			say(server, Component.translatable("message.xmas.town_cancelled", who));
		}
	}

	/** The countdown, right away. */
	public static void startNow(MinecraftServer server, @Nullable GlobalPos pos) {
		schedule(server, LocalDateTime.now().plusSeconds(SwitchOnTimes.NOW_SECONDS), pos);
	}

	public static void off(MinecraftServer server) {
		TownLightsData.get(server).setOn(false, server.overworld().getGameTime());
	}

	private static void schedule(MinecraftServer server, @Nullable LocalDateTime at, @Nullable GlobalPos pos) {
		TownLightsData.get(server).schedule(at, pos);
		lastSeconds = Long.MAX_VALUE;
	}

	private static void tick(MinecraftServer server) {
		if (rocketTicks > 0 && rocketTicks-- % ROCKET_GAP == 0) {
			rocket(server);
		}
		TownLightsData data = TownLightsData.get(server);
		LocalDateTime at = data.at();
		if (at == null) {
			return;
		}
		long left = SwitchOnTimes.secondsLeft(LocalDateTime.now(), at);
		if (left > 0) {
			int announce = SwitchOnTimes.announcement(lastSeconds, left);
			lastSeconds = left;
			if (announce > SwitchOnTimes.NOW_SECONDS) {
				say(server, Component.translatable("message.xmas.town_soon." + announce));
			} else if (announce > 0) {
				title(server, Component.literal(Integer.toString(announce)).withStyle(announce % 2 == 0 ? ChatFormatting.RED : ChatFormatting.GREEN),
						Component.translatable("message.xmas.town_countdown"), 0, 25, 5);
				sound(server, SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F);
			}
			return;
		}
		boolean ceremony = !SwitchOnTimes.late(left);
		schedule(server, null, null);
		data.setOn(true, server.overworld().getGameTime());
		if (ceremony) {
			title(server, Component.translatable("message.xmas.town_on").withStyle(ChatFormatting.GOLD),
					Component.translatable("message.xmas.town_merry"), 5, 80, 20);
			sound(server, SoundEvents.BELL_BLOCK, 1.0F);
			rocketTicks = ROCKETS * ROCKET_GAP;
		}
	}

	private static void say(MinecraftServer server, Component message) {
		server.getPlayerList().broadcastSystemMessage(message, false);
	}

	private static void title(MinecraftServer server, Component title, Component subtitle, int in, int stay, int out) {
		server.getPlayerList().broadcastAll(new ClientboundSetTitlesAnimationPacket(in, stay, out));
		server.getPlayerList().broadcastAll(new ClientboundSetSubtitleTextPacket(subtitle));
		server.getPlayerList().broadcastAll(new ClientboundSetTitleTextPacket(title));
	}

	/** Heard by every player, wherever they are. */
	private static void sound(MinecraftServer server, SoundEvent sound, float pitch) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.BLOCKS,
					p.getX(), p.getY(), p.getZ(), 1.0F, pitch, 0L));
		}
	}

	/** One firework from above the switch, if it's loaded, still there and has a sky over it (not the Nether). */
	private static void rocket(MinecraftServer server) {
		GlobalPos pos = TownLightsData.get(server).switchPos();
		ServerLevel level = pos == null ? null : server.getLevel(pos.dimension());
		if (level == null || level.dimensionType().hasCeiling() || !level.isLoaded(pos.pos()) || !level.getBlockState(pos.pos()).is(ModBlocks.TOWN_LIGHT_SWITCH)) {
			return;
		}
		var random = level.getRandom();
		ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
		FireworkExplosion.Shape shape = random.nextBoolean() ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL;
		stack.set(DataComponents.FIREWORKS, new Fireworks(2, List.of(new FireworkExplosion(shape,
				IntList.of(COLOURS[random.nextInt(COLOURS.length)]), IntList.of(COLOURS[random.nextInt(COLOURS.length)]), true, true))));
		// From above whatever is there: one that hits a roof goes off at once, and hurts the people round the switch.
		int x = pos.pos().getX() + random.nextInt(-3, 4), z = pos.pos().getZ() + random.nextInt(-3, 4);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		level.addFreshEntity(new FireworkRocketEntity(level, x + 0.5, y + 0.2, z + 0.5, stack));
	}
}
