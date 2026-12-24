// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.inflatable.Inflatable;
import dev.xmas.inflatable.InflatableBlockEntity;
import dev.xmas.inflatable.Placed;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Draws inflatables: any mob at all, by its own renderer, plumper than life and never quite still. */
final class InflatableRenderer implements BlockEntityRenderer<InflatableBlockEntity, InflatableRenderer.State> {
	/** How much wider than the mob, for a blown-up look. */
	private static final float PLUMP = 1.15F;
	private static final int CACHED = 128;

	static final class State extends BlockEntityRenderState {
		final List<Standing> standing = new ArrayList<>();
	}

	/** One on the block, where it is and how it's swaying. */
	private record Standing(Placed placed, Figure figure, int light, float sway, float lean, float squash, @Nullable Vec3 push, float tip) {}

	/** Something ready to draw, and the room it takes up at life size. A null mob is one of ours (Santa and co). */
	private record Figure(@Nullable EntityRenderState mob, Measure.Box box) {
		/** Life size, as its own renderer has it. */
		void draw(Inflatable shape, int light, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			if (mob != null) {
				mob.lightCoords = light;
				Minecraft.getInstance().getEntityRenderDispatcher().submit(mob, camera, 0, 0, 0, pose, collector);
			} else {
				SleighModel.submitOrnament(shape.shape(), pose, collector, light);
			}
		}
	}

	private static final CameraRenderState NO_CAMERA = new CameraRenderState();
	private static final Measure.Box CUBE = new Measure.Box(-0.5F, 0, -0.5F, 0.5F, 1, 0.5F);

	/** A mob made only to be looked at (it's in no world), and its measurements. */
	private record Model(@Nullable LivingEntity mob, Measure.Box box) {}

	/** By look alone: size and glow don't matter. */
	private static final Map<Inflatable, Model> MODELS = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Inflatable, Model> eldest) {
			return size() > CACHED;
		}
	};
	private static @Nullable Level madeIn;
	private static int lastId;
	/** Mobs whose own code or renderer can't cope with this (most likely another mod's): drawn as nothing, rather than crash. */
	private static final Set<Identifier> BROKEN = new HashSet<>();

	private static @Nullable Figure figure(Inflatable shape) {
		Level level = Minecraft.getInstance().level;
		if (level != madeIn) {
			MODELS.clear();
			madeIn = level;
		}
		if (level == null || BROKEN.contains(shape.shape())) {
			return null;
		}
		try {
			Inflatable key = new Inflatable(shape.shape(), shape.look(), 0, false);
			Model model = MODELS.get(key);
			if (model == null) {
				LivingEntity mob = shape.isMob() ? make(level, shape) : null;
				Figure unmeasured = new Figure(mob == null ? null : still(mob, shape), CUBE);
				model = new Model(mob, Measure.of((pose, collector) -> unmeasured.draw(shape, 0, pose, collector, NO_CAMERA), CUBE));
				MODELS.put(key, model);
			}
			return new Figure(model.mob == null ? null : still(model.mob, shape), model.box);
		} catch (RuntimeException e) {
			BROKEN.add(shape.shape());
			Xmas.LOG.warn("Can't draw an inflatable {}", shape.shape(), e);
			return null;
		}
	}

	private static LivingEntity make(Level level, Inflatable shape) {
		var type = BuiltInRegistries.ENTITY_TYPE.getOptional(shape.shape()).orElse(null);
		// Skipping the checks, or there'd be no monsters on Peaceful.
		if (type == null || !(type.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true)) instanceof LivingEntity mob)) {
			throw new IllegalArgumentException("not a mob here");
		}
		mob.setId(--lastId); // renderers ask for one; below zero, it can't be a real mob's
		mob.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), shape.look()));
		mob.setOnGround(true);
		mob.setYRot(0);
		mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = 0;
		return mob;
	}

	private static EntityRenderState still(LivingEntity mob, Inflatable shape) {
		EntityRenderState s = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(mob, 1);
		s.nameTag = null;
		s.scoreText = null;
		if (s instanceof AvatarRenderState avatar) { // skins arrive when they've been fetched; until then, the usual stand-in
			shape.player().ifPresent(player -> avatar.skin = Minecraft.getInstance().playerSkinRenderCache().getOrDefault(player).playerSkin());
		}
		s.displayFireAnimation = false;
		s.isInvisible = false;
		s.outlineColor = EntityRenderState.NO_OUTLINE;
		s.leashStates = null;
		s.shadowPieces.clear();
		return s;
	}

	/** Draws it standing on the origin, facing +Z, its longest side {@code blocks} long. */
	private static void draw(Inflatable shape, Figure figure, float blocks, int light, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Measure.Box box = figure.box;
		float scale = blocks / box.longest();
		pose.scale(scale * PLUMP, scale, scale * PLUMP);
		pose.translate(-(box.minX() + box.maxX()) / 2, -box.minY(), -(box.minZ() + box.maxZ()) / 2);
		figure.draw(shape, light, pose, collector, camera);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(InflatableBlockEntity be, State s, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(be, s, crumbling);
		s.standing.clear();
		float t = be.getLevel() == null ? 0 : Math.floorMod(be.getLevel().getGameTime(), 24000L) + partialTick;
		for (int i = 0; i < be.placed().size(); i++) {
			Placed p = be.placed().get(i);
			Figure figure = figure(p.shape());
			if (figure == null) {
				continue;
			}
			// Each sways in its own time; a knock sets it rocking and squashing, then it settles.
			float own = Math.floorMod((be.getBlockPos().asLong() + i * 7L) * 31, 1000L) / 1000F * Mth.TWO_PI;
			float since = be.sinceKnock(i, partialTick), knock = since < 0 || since > 60 ? 0 : (float) Math.exp(-since / 12);
			Vec3 push = knock == 0 ? null : be.push(i);
			s.standing.add(new Standing(p, figure, p.shape().glow() ? LightCoordsUtil.FULL_BRIGHT : s.lightCoords,
					1.8F * Mth.sin(t * 0.05F + own) + (push == null ? 9 * knock * Mth.sin(since * 0.6F) : 0),
					1.2F * Mth.sin(t * 0.037F + own * 2),
					0.012F * Mth.sin(t * 0.09F + own) - (push == null ? 0.28F : 0.16F) * knock * Mth.cos(since * 0.7F),
					push, 24 * knock * Mth.sin(since * 0.45F)));
		}
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		for (Standing one : s.standing) {
			pose.pushPose();
			pose.translate(one.placed.x() / 16F, 0, one.placed.z() / 16F);
			if (one.push != null) { // rocks away from whoever walked into it, and back
				pose.rotateDegrees(Axis.of(new Vector3f((float) one.push.z, 0, (float) -one.push.x)), one.tip);
			}
			pose.rotateDegrees(Axis.YP, -one.placed.yaw());
			pose.rotateDegrees(Axis.ZP, one.sway);
			pose.rotateDegrees(Axis.XP, one.lean);
			pose.scale(1 - one.squash / 2, 1 + one.squash, 1 - one.squash / 2);
			draw(one.placed.shape(), one.figure, one.placed.shape().blocks(), one.light, pose, collector, camera);
			pose.popPose();
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // a big one reaches well outside its block
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	/** The item: a little one of whatever it is. */
	static final class AsItem implements SpecialModelRenderer<Inflatable> {
		record Unbaked() implements SpecialModelRenderer.Unbaked<Inflatable> {
			static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

			@Override
			public SpecialModelRenderer<Inflatable> bake(BakingContext ctx) {
				return new AsItem();
			}

			@Override
			public MapCodec<Unbaked> type() {
				return CODEC;
			}
		}

		static void register() {
			dev.xmas.client.mixin.SpecialModelRenderersAccessor.xmas$idMapper().put(Xmas.id("inflatable"), Unbaked.CODEC);
		}

		@Override
		public @Nullable Inflatable extractArgument(ItemStack stack) {
			return stack.get(ModItems.INFLATABLE_SHAPE);
		}

		@Override
		public void submit(@Nullable Inflatable shape, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
			Figure figure = shape == null ? null : figure(shape);
			if (figure == null) {
				return;
			}
			pose.pushPose();
			// Centred in the item's cube, whatever its proportions.
			pose.translate(0.5F, 0.5F - 0.5F * figure.box.height() / figure.box.longest(), 0.5F);
			draw(shape, figure, 1, light, pose, collector, NO_CAMERA);
			pose.popPose();
		}

		@Override
		public void getExtents(Consumer<Vector3fc> out) {
			for (int i = 0; i < 8; i++) {
				out.accept(new Vector3f(i & 1, i >> 1 & 1, i >> 2));
			}
		}
	}
}
