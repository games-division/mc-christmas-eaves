// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xmas.registry.ModSounds;
import dev.xmas.santa.SantaFlight;
import dev.xmas.santa.SantaFlightPayload;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa's fly-over on the client: a straight line across the sky past this player, drawn by {@link SleighModel}, with
 * sleigh bells that swell and fade. Nothing exists in the world; the server only says when.
 */
final class SantaFlightClient {
	private SantaFlightClient() {}

	/** How far off he appears and disappears, how far to one side he passes, and how high above the player and the ground. */
	private static final double REACH = 140, ASIDE = 30, ABOVE_PLAYER = 22, ABOVE_GROUND = 14;
	private static final float SCALE = 1.8F;
	/** Bells are at full volume this near, and silent this far off. */
	private static final double LOUD = 35, SILENT = 135;

	private record Flight(ClientLevel level, Vec3 from, Vec3 step, float yaw) {
		Vec3 at(float t) {
			return from.add(step.scale(t));
		}
	}

	private static @Nullable Flight flight;
	private static int age;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SantaFlightPayload.TYPE, (payload, ctx) -> start(ctx.client(), ctx.player(), payload.seed()));
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (flight != null && (flight.level() != level || ++age >= SantaFlight.DURATION)) {
				flight = null;
			}
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(SantaFlightClient::draw);
	}

	private static void start(Minecraft mc, LocalPlayer player, long seed) {
		ClientLevel level = mc.level;
		if (level == null) {
			return;
		}
		java.util.Random r = new java.util.Random(seed);
		double heading = r.nextDouble() * Math.PI * 2;
		Vec3 dir = new Vec3(Math.sin(heading), 0, Math.cos(heading));
		double aside = r.nextBoolean() ? ASIDE : -ASIDE;
		double reach = Math.min(REACH, mc.options.getEffectiveRenderDistance() * 16 * 0.95);
		Vec3 middle = new Vec3(player.getX() + dir.z * aside, 0, player.getZ() - dir.x * aside);
		double y = player.getY() + ABOVE_PLAYER;
		for (double d = -reach; d <= reach; d += 8) { // clear of any hills on the way
			Vec3 p = middle.add(dir.scale(d));
			y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p.x), (int) Math.floor(p.z)) + ABOVE_GROUND);
		}
		flight = new Flight(level, middle.add(0, y, 0).subtract(dir.scale(reach)), dir.scale(2 * reach / SantaFlight.DURATION),
				(float) Math.toDegrees(heading));
		age = 0;
		mc.getSoundManager().play(new Bells(flight));
	}

	private static void draw(LevelRenderContext ctx) {
		Flight f = flight;
		Minecraft mc = Minecraft.getInstance();
		if (f == null || f.level() != mc.level) {
			return;
		}
		float t = age + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 at = f.at(t).subtract(ctx.levelState().cameraRenderState.pos);
		PoseStack pose = ctx.poseStack();
		pose.pushPose();
		pose.translate(at.x, at.y + 0.8 * Math.sin(t * 0.05), at.z);
		pose.rotateDegrees(Axis.YP, f.yaw());
		pose.scale(SCALE, SCALE, SCALE);
		SleighModel.submit(pose, ctx.submitNodeCollector(), t);
		SleighModel.submitTrail(pose, ctx.submitNodeCollector(), t, (float) f.step().length() / SCALE);
		pose.popPose();
	}

	/** The bells, coming from the sleigh; the volume is worked out here, as the game's own falloff is far too short. */
	private static final class Bells extends AbstractTickableSoundInstance {
		private final Flight mine;

		Bells(Flight f) {
			super(ModSounds.SLEIGH_BELLS, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			this.mine = f;
			this.looping = true;
			this.attenuation = Attenuation.NONE;
			tick();
		}

		@Override
		public void tick() {
			LocalPlayer player = Minecraft.getInstance().player;
			if (flight != mine || player == null) {
				stop();
				return;
			}
			Vec3 at = mine.at(age);
			x = at.x;
			y = at.y;
			z = at.z;
			double near = Math.clamp((SILENT - at.distanceTo(player.getEyePosition())) / (SILENT - LOUD), 0, 1);
			volume = (float) (near * near);
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeat) {
			return loader.getStream(id, repeat).thenApply(OneChannel::new);
		}
	}

	/** Mixes a stereo stream down to one channel: the game can only place single-channel sounds in the world. */
	private record OneChannel(AudioStream stereo) implements AudioStream {
		@Override
		public AudioFormat getFormat() {
			AudioFormat f = stereo.getFormat();
			return new AudioFormat(f.getSampleRate(), 16, 1, true, false);
		}

		@Override
		public ByteBuffer read(int size) throws IOException {
			ByteBuffer in = stereo.read(size * 2).order(ByteOrder.LITTLE_ENDIAN);
			if (stereo.getFormat().getChannels() == 1) {
				return in;
			}
			ByteBuffer out = ByteBuffer.allocateDirect(in.remaining() / 2).order(ByteOrder.LITTLE_ENDIAN);
			while (in.remaining() >= 4) {
				out.putShort((short) ((in.getShort() + in.getShort()) / 2));
			}
			return out.flip();
		}

		@Override
		public void close() throws IOException {
			stereo.close();
		}
	}
}
