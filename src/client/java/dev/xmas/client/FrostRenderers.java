// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import dev.xmas.frost.Freeze;
import dev.xmas.frost.IceSkeleton;
import dev.xmas.frost.WinterPiglin;
import dev.xmas.frostheim.GingerbreadMan;
import dev.xmas.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.piglin.AdultPiglinModel;
import net.minecraft.client.model.monster.piglin.PiglinModel;
import net.minecraft.client.renderer.entity.AbstractSkeletonRenderer;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.PiglinRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.ZombifiedPiglinRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.PiglinRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** How the cold ones of Frostheim are drawn: the Freeze, winter piglins living and dead, and ice skeletons. */
final class FrostRenderers {
	private FrostRenderers() {}

	static void register() {
		ModelLayerRegistry.registerModelLayer(GingerbreadManModel.LAYER, GingerbreadManModel::create);
		EntityRendererRegistry.register(ModEntities.GINGERBREAD_MAN, OfGingerbread::new);
		ModelLayerRegistry.registerModelLayer(FreezeModel.LAYER, FreezeModel::create);
		EntityRendererRegistry.register(ModEntities.FREEZE, OfFreeze::new);
		EntityRendererRegistry.register(ModEntities.ICE_SHARD, ctx -> new ThrownItemRenderer<>(ctx, 1, false));
		EntityRendererRegistry.register(ModEntities.FROST_BOLT, ctx -> new ThrownItemRenderer<>(ctx, 1.1F, true));
		EntityRendererRegistry.register(ModEntities.WINTER_PIGLIN, OfPiglin::new);
		EntityRendererRegistry.register(ModEntities.WINTER_ZOMBIE_PIGLIN, OfZombie::new);
		EntityRendererRegistry.register(ModEntities.ICE_SKELETON, OfSkeleton::new);
	}

	private static Identifier skin(String name) {
		return Xmas.id("textures/entity/frost/" + name + ".png");
	}

	private static final class OfFreeze extends MobRenderer<Freeze, FreezeModel.State, FreezeModel> {
		private static final Identifier SKIN = skin("freeze");
		private static final RenderType EYES = RenderTypes.eyes(skin("freeze_eyes"));

		OfFreeze(EntityRendererProvider.Context ctx) {
			super(ctx, new FreezeModel(ctx.bakeLayer(FreezeModel.LAYER)), 0.4F);
			addLayer(new EyesLayer<>(this) {
				@Override
				public RenderType renderType() {
					return EYES;
				}
			});
		}

		/** Lit a little from inside. */
		@Override
		protected int getBlockLightLevel(Freeze e, BlockPos pos) {
			return Math.max(9, super.getBlockLightLevel(e, pos));
		}

		@Override
		public Identifier getTextureLocation(FreezeModel.State s) {
			return SKIN;
		}

		@Override
		public FreezeModel.State createRenderState() {
			return new FreezeModel.State();
		}

		@Override
		public void extractRenderState(Freeze e, FreezeModel.State s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.whirl = e.whirl(partialTick);
			s.gathers = Mth.clamp((e.speed() - 1) / 2, 0, 1);
		}
	}

	private static final class OfGingerbread extends MobRenderer<GingerbreadMan, GingerbreadManModel.State, GingerbreadManModel> {
		private static final Identifier[][] SKINS = new Identifier[2][GingerbreadMan.LOOKS];

		static {
			for (int n = 0; n < GingerbreadMan.LOOKS; n++) {
				SKINS[0][n] = Xmas.id("textures/entity/gingerbread_man/asleep_" + n + ".png");
				SKINS[1][n] = Xmas.id("textures/entity/gingerbread_man/awake_" + n + ".png");
			}
		}

		OfGingerbread(EntityRendererProvider.Context ctx) {
			super(ctx, new GingerbreadManModel(ctx.bakeLayer(GingerbreadManModel.LAYER)), 0.4F);
		}

		@Override
		public Identifier getTextureLocation(GingerbreadManModel.State s) {
			return SKINS[s.awake ? 1 : 0][s.look];
		}

		/** Sodden biscuit goes dark. */
		@Override
		protected int getModelTint(GingerbreadManModel.State s) {
			return s.soggy ? 0xFFA08A78 : super.getModelTint(s);
		}

		@Override
		public GingerbreadManModel.State createRenderState() {
			return new GingerbreadManModel.State();
		}

		@Override
		public void extractRenderState(GingerbreadMan e, GingerbreadManModel.State s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.awake = e.awake();
			s.soggy = e.soggy();
			s.look = e.look();
			s.lost = e.lost();
			s.leftFirst = e.leftFirst();
			s.hits = e.getSwingAnimation(partialTick);
		}
	}

	private static final class OfPiglin extends HumanoidMobRenderer<WinterPiglin, PiglinRenderState, PiglinModel> {
		private static final Identifier SKIN = skin("winter_piglin"), CAPTAIN = skin("winter_piglin_captain");

		OfPiglin(EntityRendererProvider.Context ctx) {
			super(ctx, new AdultPiglinModel(ctx.bakeLayer(ModelLayers.PIGLIN)), new AdultPiglinModel(ctx.bakeLayer(ModelLayers.PIGLIN)), 0.5F, PiglinRenderer.PIGLIN_CUSTOM_HEAD_TRANSFORMS);
			addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PIGLIN_ARMOR, ctx.getModelSet(), AdultPiglinModel::new), ctx.getEquipmentRenderer()));
		}

		@Override
		public Identifier getTextureLocation(PiglinRenderState s) {
			return s.isBrute ? CAPTAIN : SKIN;
		}

		@Override
		public PiglinRenderState createRenderState() {
			return new PiglinRenderState();
		}

		@Override
		public void extractRenderState(WinterPiglin e, PiglinRenderState s, float partialTick) {
			super.extractRenderState(e, s, partialTick);
			s.isBrute = e.rank() == WinterPiglin.CAPTAIN;
			s.armPose = e.armPose();
			s.maxCrossbowChageDuration = s.maxCrossbowChargeDuration;
		}
	}

	private static final class OfZombie extends ZombifiedPiglinRenderer {
		private static final Identifier SKIN = skin("winter_zombie_piglin");

		OfZombie(EntityRendererProvider.Context ctx) {
			super(ctx, ModelLayers.ZOMBIFIED_PIGLIN, ModelLayers.ZOMBIFIED_PIGLIN_BABY, ModelLayers.ZOMBIFIED_PIGLIN_ARMOR, ModelLayers.ZOMBIFIED_PIGLIN_BABY_ARMOR);
		}

		@Override
		public Identifier getTextureLocation(ZombifiedPiglinRenderState s) {
			return SKIN;
		}
	}

	private static final class OfSkeleton extends AbstractSkeletonRenderer<IceSkeleton, SkeletonRenderState> {
		private static final Identifier SKIN = skin("ice_skeleton");
		private static final RenderType EYES = RenderTypes.eyes(skin("ice_skeleton_eyes"));

		OfSkeleton(EntityRendererProvider.Context ctx) {
			super(ctx, ModelLayers.STRAY, ModelLayers.STRAY_ARMOR);
			addLayer(new EyesLayer<>(this) {
				@Override
				public RenderType renderType() {
					return EYES;
				}
			});
		}

		@Override
		public Identifier getTextureLocation(SkeletonRenderState s) {
			return SKIN;
		}

		/** You can see a little way into the ice. */
		@Override
		protected @Nullable RenderType getRenderType(SkeletonRenderState s, boolean visible, boolean ghostly, boolean glowing) {
			return visible && !ghostly ? RenderTypes.entityTranslucent(SKIN) : super.getRenderType(s, visible, ghostly, glowing);
		}

		@Override
		public SkeletonRenderState createRenderState() {
			return new SkeletonRenderState();
		}
	}
}
