// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.snow;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Now and then, walks up to a window of a building with a player or villager in it, looks in at them and waves (owner,
 * 2026-12-24). A window is glass at its eye level with the open sky on its side and a roof over the other.
 */
final class PeekInWindowGoal extends Goal {
	private static final int SEARCH = 24, NEAR = 6, WAIT_MIN = 20 * 20, WAIT_MAX = 60 * 20, WALK_TICKS = 15 * 20, STAY_TICKS = 6 * 20;

	/** Where to stand, and the glass to look through. */
	record Window(BlockPos stand, BlockPos glass) {}

	private final SnowPerson snow;
	private @Nullable LivingEntity who;
	private @Nullable Window window;
	private long nextTry;
	private int walking, looking;

	PeekInWindowGoal(SnowPerson snow) {
		this.snow = snow;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private void waitAgain() {
		nextTry = snow.level().getGameTime() + Mth.nextInt(snow.getRandom(), WAIT_MIN, WAIT_MAX);
	}

	@Override
	public boolean canUse() {
		long now = snow.level().getGameTime();
		if (nextTry == 0) {
			nextTry = now + 100;
		}
		if (now < nextTry || snow.getTarget() != null) {
			return false;
		}
		waitAgain();
		Level level = snow.level();
		List<LivingEntity> inside = level.getEntitiesOfClass(LivingEntity.class, snow.getBoundingBox().inflate(SEARCH, 8, SEARCH),
				e -> SnowPerson.isFriend(e) && !level.canSeeSky(e.blockPosition().above()));
		if (inside.isEmpty()) {
			return false;
		}
		who = inside.get(snow.getRandom().nextInt(inside.size()));
		List<Window> windows = windows(level, who);
		windows.removeIf(w -> !snow.isWithinHome(w.stand));
		// A few tries: working out a path isn't free.
		for (int i = 0; i < 4 && !windows.isEmpty(); i++) {
			Window w = windows.remove(snow.getRandom().nextInt(windows.size()));
			var path = snow.getNavigation().createPath(w.stand, 0);
			if (path != null && path.canReach()) {
				window = w;
				return true;
			}
		}
		return false;
	}

	/** The windows {@code who} can be seen through from outside. */
	static List<Window> windows(Level level, LivingEntity who) {
		List<Window> found = new ArrayList<>();
		BlockPos at = who.blockPosition();
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-NEAR, -1, -NEAR), at.offset(NEAR, 2, NEAR))) {
			BlockState glass = level.getBlockState(p);
			if (!glass.is(ConventionalBlockTags.GLASS_BLOCKS) && !glass.is(ConventionalBlockTags.GLASS_PANES)) {
				continue;
			}
			for (Direction out : Direction.Plane.HORIZONTAL) {
				BlockPos outside = p.relative(out), inside = p.relative(out.getOpposite()), stand = outside.below();
				if (open(level, outside) && open(level, stand) && open(level, inside)
						&& level.getBlockState(stand.below()).isFaceSturdy(level, stand.below(), Direction.UP)
						&& outdoors(level, outside, out) && !level.canSeeSky(inside)
						&& level.clip(new ClipContext(Vec3.atCenterOf(inside), who.getEyePosition(), ClipContext.Block.VISUAL,
								ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS) {
					found.add(new Window(stand.immutable(), p.immutable()));
				}
			}
		}
		return found;
	}

	/** Under the sky, or under eaves or a porch no more than three deep. */
	private static boolean outdoors(Level level, BlockPos p, Direction out) {
		for (int i = 0; i <= 3 && open(level, p); i++, p = p.relative(out)) {
			if (level.canSeeSky(p)) {
				return true;
			}
		}
		return false;
	}

	private static boolean open(Level level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
	}

	@Override
	public boolean canContinueToUse() {
		return who != null && who.isAlive() && window != null && snow.getTarget() == null && walking > 0 && looking > 0
				&& who.blockPosition().closerThan(window.glass, NEAR + 4);
	}

	@Override
	public void start() {
		walking = WALK_TICKS;
		looking = STAY_TICKS;
		snow.getNavigation().moveTo(window.stand.getX() + 0.5, window.stand.getY(), window.stand.getZ() + 0.5, 1);
	}

	@Override
	public void stop() {
		who = null;
		window = null;
		snow.getNavigation().stop();
		waitAgain();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		Vec3 spot = Vec3.atBottomCenterOf(window.stand);
		if (looking == STAY_TICKS && snow.position().distanceToSqr(spot) > 0.3) {
			walking--;
			if (snow.getNavigation().isDone()) {
				// The path stops just short: shuffle the rest of the way to the glass.
				snow.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 0.7);
			}
			return;
		}
		snow.getNavigation().stop();
		Vec3 eyes = who.getEyePosition();
		snow.getLookControl().setLookAt(eyes.x, eyes.y, eyes.z, 30, 30);
		// Square up to the glass, not side on.
		Vec3 glass = Vec3.atCenterOf(window.glass);
		float yaw = (float) (Mth.atan2(glass.z - snow.getZ(), glass.x - snow.getX()) * Mth.RAD_TO_DEG) - 90;
		snow.setYRot(Mth.approachDegrees(snow.getYRot(), yaw, 15));
		snow.yBodyRot = snow.getYRot();
		if (--looking == STAY_TICKS - 20) {
			snow.greet(who);
		}
	}
}
