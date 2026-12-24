// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import dev.xmas.Xmas;
import dev.xmas.block.RadiataRootLogBlock;
import dev.xmas.block.entity.RadiataRootBlockEntity;
import dev.xmas.gift.Gifts;
import dev.xmas.gift.PresentSize;
import dev.xmas.gift.XmasDate;
import dev.xmas.ornament.HungItem;
import dev.xmas.registry.ModBlocks;
import dev.xmas.registry.ModItems;
import dev.xmas.tree.RadiataShape;
import dev.xmas.tree.RadiataTree;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The easter egg of DESIGN §6: at Christmas (25 December to 6 January) the odd wild radiata pine turns up decorated, with
 * a star on top and presents underneath for whoever finds it. It happens out of sight of everyone, away from where people
 * live, and once to a tree.
 */
public final class WildPines {
	private WildPines() {}

	private static final int CHECK_TICKS = 5 * 20;
	/** Chunks round each player that are looked at; and nobody may be this near (blocks) to see it happen. */
	private static final int CHUNKS = 7, UNSEEN = 40;
	/** One pine in this many, and never two within this many blocks. */
	static final int ONE_IN = 25, APART = 128;
	/** Big enough to be worth finding, small enough to see all of. */
	private static final int MIN_HEIGHT = 9, MAX_HEIGHT = 14;
	/** A chunk that players have been near for longer than this (30 minutes, all told) isn't the wild. */
	private static final long LIVED_IN = 30 * 60 * 20;
	/** No two ornaments nearer than this squared distance or less: never on neighbouring needles. */
	private static final int ORNAMENTS_APART = 2;
	private static final ResourceKey<LootTable> SMALL = ResourceKey.create(Registries.LOOT_TABLE, Xmas.id("santa_small"));

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_TICKS == CHECK_TICKS / 2) {
				OptionalInt year = SantaRules.seasonYear(XmasDate.today());
				if (year.isPresent()) {
					look(server, year.getAsInt());
				}
			}
		});
	}

	/** Is this pine one of the lucky ones this Christmas? The same answer every time. */
	static boolean chosen(long seed, BlockPos root, int year) {
		return new Random(seed ^ root.asLong() * 31 + year * 0x9E3779B97F4A7C15L).nextInt(ONE_IN) == 0;
	}

	private static void look(MinecraftServer server, int year) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			for (RadiataRootBlockEntity pine : pines(player.level(), player.blockPosition(), CHUNKS)) {
				BlockPos root = pine.getBlockPos();
				ServerLevel level = player.level();
				if (pine.decorated() == 0 && chosen(level.getSeed(), root, year) && isWild(level, pine) && unseen(level, root)
						&& pines(level, root, APART >> 4).stream().noneMatch(p -> p.decorated() == year && p.getBlockPos().closerThan(root, APART))) {
					decorate(level, pine, year);
					return; // one at a time
				}
			}
		}
	}

	private static boolean unseen(ServerLevel level, BlockPos root) {
		return level.players().stream().noneMatch(p -> p.blockPosition().closerThan(root, UNSEEN));
	}

	private static boolean isWild(ServerLevel level, RadiataRootBlockEntity pine) {
		return level.getChunkAt(pine.getBlockPos()).getInhabitedTime() < LIVED_IN && canDecorate(level, pine);
	}

	private static boolean canDecorate(ServerLevel level, RadiataRootBlockEntity pine) {
		RadiataRootLogBlock.ensureInitialised(level, pine.getBlockPos(), pine);
		return !pine.frozen() && pine.decorated() == 0 && pine.height() >= MIN_HEIGHT && pine.height() <= MAX_HEIGHT
				&& RadiataTree.trunkIntact(level, pine.getBlockPos(), pine.height());
	}

	private static List<RadiataRootBlockEntity> pines(ServerLevel level, BlockPos round, int chunks) {
		List<RadiataRootBlockEntity> found = new ArrayList<>();
		for (int x = (round.getX() >> 4) - chunks; x <= (round.getX() >> 4) + chunks; x++) {
			for (int z = (round.getZ() >> 4) - chunks; z <= (round.getZ() >> 4) + chunks; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof RadiataRootBlockEntity pine) {
						found.add(pine);
					}
				}
			}
		}
		return found;
	}

	/** For ops to see one: decorate the nearest pine that's big enough, whatever the date. Returns where, or null. */
	public static @Nullable BlockPos decorateNearest(ServerPlayer player) {
		ServerLevel level = player.level();
		RadiataRootBlockEntity pine = pines(level, player.blockPosition(), CHUNKS).stream().filter(p -> canDecorate(level, p))
				.min(java.util.Comparator.comparingDouble(p -> p.getBlockPos().distSqr(player.blockPosition()))).orElse(null);
		if (pine == null) {
			return null;
		}
		decorate(level, pine, SantaRules.currentYear(XmasDate.today()));
		return pine.getBlockPos();
	}

	private static void decorate(ServerLevel level, RadiataRootBlockEntity pine, int year) {
		BlockPos root = pine.getBlockPos();
		pine.setDecorated(year);
		Random random = new Random(root.asLong() + year);
		hang(level, root.above(pine.height() - 1), Direction.UP, new ItemStack(ModItems.STARS.get("gold")), random);
		// Baubles and candy canes on the outside of the tree, spread out.
		List<Direction> sides = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
		List<BlockPos> needles = new ArrayList<>();
		RadiataShape.shape(pine.seed(), pine.height()).forEach((at, part) -> {
			if (part.kind() == RadiataShape.Kind.NEEDLES) {
				needles.add(root.offset(at));
			}
		});
		Collections.sort(needles);
		Collections.shuffle(needles, random);
		List<BlockPos> used = new ArrayList<>();
		List<Item> baubles = List.of(DyeColor.RED, DyeColor.YELLOW, DyeColor.BLUE, DyeColor.WHITE, DyeColor.LIME, DyeColor.MAGENTA).stream()
				.map(ModItems.BAUBLES::get).toList();
		int most = pine.height() * 3;
		for (BlockPos at : needles) {
			if (used.size() >= most) {
				break;
			}
			if (used.stream().anyMatch(u -> u.distSqr(at) <= ORNAMENTS_APART)) {
				continue;
			}
			Item item = random.nextInt(4) == 0 ? ModItems.CANDY_CANES.get(random.nextInt(ModItems.CANDY_CANES.size()))
					: baubles.get(random.nextInt(baubles.size()));
			for (Direction side : sides) {
				BlockPos out = at.relative(side);
				boolean outward = out.distToCenterSqr(root.getX() + 0.5, out.getY() + 0.5, root.getZ() + 0.5)
						> at.distToCenterSqr(root.getX() + 0.5, at.getY() + 0.5, root.getZ() + 0.5);
				if (outward && level.getBlockState(out).isAir() && hang(level, at, side, new ItemStack(item), random)) {
					used.add(at);
					break;
				}
			}
		}
		presents(level, root, random);
		Xmas.LOG.info("A wild pine at {} is decorated for Christmas {}, with {} ornaments", root.toShortString(), year, used.size());
	}

	private static boolean hang(ServerLevel level, BlockPos needles, Direction hook, ItemStack item, Random random) {
		if (!HungItem.canHang(level, needles, hook, item) || HungItem.on(level, needles, hook).isPresent()) {
			return false;
		}
		HungItem hung = new HungItem(level, needles, hook, item);
		if (hook == Direction.UP) {
			hung.setYRot(random.nextInt(8) * 45);
		}
		level.addFreshEntity(hung);
		hung.placeLight();
		return true;
	}

	/** For whoever finds them: no label, so anyone can open them. One as good as Santa's small one, and two of treats. */
	private static void presents(ServerLevel level, BlockPos root, Random random) {
		DyeColor[] paper = {DyeColor.RED, DyeColor.GREEN, DyeColor.WHITE, DyeColor.BLUE, DyeColor.PURPLE};
		int first = random.nextInt(paper.length);
		PresentSize[] sizes = {PresentSize.MEDIUM, PresentSize.SMALL, PresentSize.SMALL};
		for (int i = 0; i < sizes.length; i++) {
			List<ItemStack> inside = Santa.roll(level, i == 0 ? SMALL : Santa.STOCKING_TABLE, null, Vec3.atCenterOf(root));
			Santa.placeUnderTree(level, root, Gifts.makePresent(sizes[i], paper[(first + i) % paper.length].getTextureDiffuseColor() & 0xFFFFFF, null, inside));
		}
	}
}
