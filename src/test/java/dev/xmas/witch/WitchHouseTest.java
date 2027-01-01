// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.lights.Edges;
import dev.xmas.lights.Icing;
import dev.xmas.registry.ModBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The witch's houses (DESIGN 0.26.0): the drawings, and turning them. */
class WitchHouseTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	@Test
	void icingTurnsWithTheHouse() {
		// On the front of a block, along its right-hand side as you face it (east).
		Icing front = Icing.NONE.with(Icing.place(Edges.NORTH, Edges.EAST), 14).with(Icing.place(Edges.DOWN, Edges.SOUTH), 0);
		Icing turned = WitchHousePiece.turn(front, Rotation.CLOCKWISE_90, WitchHousePiece.COLOURS[0]);
		assertEquals(14, turned.colour(Icing.place(Edges.EAST, Edges.SOUTH)));
		assertEquals(0, turned.colour(Icing.place(Edges.DOWN, Edges.WEST)));
		Icing all = Icing.NONE;
		for (int p = 0; p < Icing.PLACES; p++) {
			all = all.with(p, new int[] {0, 14, 5, 4, 7}[p % 5]);
		}
		Icing round = all;
		for (int i = 0; i < 4; i++) {
			round = WitchHousePiece.turn(round, Rotation.CLOCKWISE_90, WitchHousePiece.COLOURS[0]);
		}
		assertEquals(all, round);
	}

	@Test
	void icingTakesTheHousesColours() {
		Icing red = Icing.NONE.with(3, 14);
		for (int[] colours : WitchHousePiece.COLOURS) {
			assertEquals(5, colours.length);
			assertEquals(colours[1], WitchHousePiece.turn(red, Rotation.NONE, colours).colour(3));
		}
	}

	@Test
	void everyHouseIsWellDrawn() throws Exception {
		for (Identifier house : WitchHousePiece.HOUSES) {
			CompoundTag tag;
			try (var in = WitchHouseTest.class.getResourceAsStream("/data/xmas/structure/" + house.getPath() + ".nbt")) {
				assertNotNull(in, house.toString());
				tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			}
			ListTag palette = tag.getListOrEmpty("palette");
			for (int i = 0; i < palette.size(); i++) {
				CompoundTag state = palette.getCompoundOrEmpty(i);
				Identifier id = Identifier.parse(state.getStringOr("id", ""));
				assertTrue(BuiltInRegistries.BLOCK.containsKey(id), house + ": " + id);
				Block block = BuiltInRegistries.BLOCK.getValue(id);
				assertTrue(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, state).is(block), "the game reads " + id);
				CompoundTag props = state.getCompoundOrEmpty("properties");
				for (String key : props.keySet()) {
					Property<?> property = block.getStateDefinition().getProperty(key);
					assertNotNull(property, id + " " + key);
					assertTrue(property.getValue(props.getStringOr(key, "")).isPresent(), id + " " + key + "=" + props.getStringOr(key, ""));
				}
			}
			Map<BlockPos, String> names = new HashMap<>();
			Map<String, Integer> markers = new HashMap<>();
			Set<String> loot = new HashSet<>();
			ListTag blocks = tag.getListOrEmpty("blocks");
			for (int i = 0; i < blocks.size(); i++) {
				CompoundTag b = blocks.getCompoundOrEmpty(i), nbt = b.getCompoundOrEmpty("nbt");
				ListTag p = b.getListOrEmpty("pos");
				BlockPos pos = new BlockPos(p.getIntOr(0, -1), p.getIntOr(1, -1), p.getIntOr(2, -1));
				names.put(pos, palette.getCompoundOrEmpty(b.getIntOr("state", 0)).getStringOr("id", ""));
				if (nbt.contains("metadata")) {
					markers.merge(nbt.getStringOr("metadata", ""), 1, Integer::sum);
				}
				if (nbt.contains("LootTable")) {
					loot.add(nbt.getStringOr("LootTable", ""));
				}
			}
			assertEquals(Map.of("witch", 1, "kids", 1, "trail", 1), markers, house.toString());
			assertEquals(Set.of("xmas:witch_house", "xmas:witch_cellar"), loot, house.toString());
			assertTrue(names.containsValue("xmas:witch_oven"), house.toString());
			assertTrue(names.containsValue("minecraft:furnace"), house.toString());
			// Icing is always on something.
			for (int i = 0; i < blocks.size(); i++) {
				CompoundTag b = blocks.getCompoundOrEmpty(i), nbt = b.getCompoundOrEmpty("nbt");
				if (!nbt.contains("icing_low")) {
					continue;
				}
				ListTag p = b.getListOrEmpty("pos");
				BlockPos pos = new BlockPos(p.getIntOr(0, -1), p.getIntOr(1, -1), p.getIntOr(2, -1));
				Icing icing = new Icing(nbt.getLongOr("icing_low", 0), nbt.getLongOr("icing_high", 0));
				assertFalse(icing.isEmpty());
				for (int place = 0; place < Icing.PLACES; place++) {
					if (icing.colour(place) >= 0) {
						String host = names.getOrDefault(pos.relative(Direction.from3DDataValue(Icing.host(place))), "nothing");
						assertTrue(host.startsWith("xmas:gingerbread"), house + " " + pos + ": iced " + host);
					}
				}
			}
		}
	}

	@Test
	void fourBitesAndItsGone() {
		BlockState block = ModBlocks.GINGERBREAD_BLOCK.defaultBlockState();
		for (int i = 0; i < 3; i++) {
			assertTrue(Nibbling.edible(block));
			block = Nibbling.bitten(block);
			assertNotNull(block);
		}
		assertNull(Nibbling.bitten(block));
		assertFalse(Nibbling.edible(ModBlocks.GINGERBREAD_DOOR.defaultBlockState()));
	}

	@Test
	void theTrailStartsAtTheDoorAndStaysInItsBox() {
		for (int wiggle = 0; wiggle < 1024; wiggle++) {
			assertEquals(0, CrumbTrailPiece.aside(0, wiggle));
			for (int out = 0; out <= CrumbTrailPiece.LENGTH; out++) {
				// Sweets go two either side, near the house.
				assertTrue(Math.abs(CrumbTrailPiece.aside(out, wiggle)) + (out < 8 ? 2 : 0) <= CrumbTrailPiece.WIDE, wiggle + " " + out);
			}
		}
	}

	@Test
	void theOvensMouthIsAtTheFront() {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			var shape = ModBlocks.WITCH_OVEN.defaultBlockState().setValue(WitchOvenBlock.FACING, d).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
			double x = 0.5 + d.getStepX() * 0.3, z = 0.5 + d.getStepZ() * 0.3;
			assertTrue(shape.toAabbs().stream().noneMatch(b -> b.contains(x, 0.5, z)), d.toString());
			assertTrue(shape.toAabbs().stream().anyMatch(b -> b.contains(1 - x, 0.5, 1 - z)), d.toString());
		}
	}

	/** The dice as the game throws them, for houses all over a world. */
	@Test
	void everyKindOfHouseAndTheChildrenInTwoOfFive() {
		int n = 0, kids = 0;
		Map<Object, Integer> seen = new HashMap<>();
		var random = new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0));
		for (int x = -60; x < 60; x++) {
			for (int z = -60; z < 60; z++, n++) {
				random.setLargeFeatureSeed(12345, x * 32 + (x * 7 & 15), z * 32 + (z * 5 & 15));
				var plan = WitchHouseStructure.Plan.pick(random);
				kids += plan.kids() ? 1 : 0;
				seen.merge(plan.house(), 1, Integer::sum);
				seen.merge(plan.rotation(), 1, Integer::sum);
				seen.merge(plan.colours(), 1, Integer::sum);
			}
		}
		assertEquals(0.4, kids / (double) n, 0.03);
		assertEquals(3 + 4 + 6, seen.size());
		for (var e : seen.entrySet()) {
			double share = e.getKey() instanceof Identifier ? 1 / 3.0 : e.getKey() instanceof Rotation ? 0.25 : 1 / 6.0;
			assertEquals(share, e.getValue() / (double) n, 0.03, e.getKey().toString());
		}
	}

	/** Rain and snow stop at the blocks on this list, and nothing else: gingerbread houses leaked until 0.26.0. */
	@Test
	void roofsKeepTheSnowOut() throws Exception {
		try (var in = WitchHouseTest.class.getResourceAsStream("/data/minecraft/tags/block/blocks_motion_no_leaves.json")) {
			String list = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			for (String block : ModBlocks.GINGERBREAD.keySet()) {
				assertTrue(list.contains("\"xmas:" + block + "\""), block);
			}
		}
	}

	@Test
	void wallsOnTheOvenAreItsChimney() {
		Map<BlockPos, BlockState> world = new HashMap<>();
		var level = new net.minecraft.world.level.BlockGetter() {
			@Override
			public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
				return null;
			}

			@Override
			public BlockState getBlockState(BlockPos pos) {
				return world.getOrDefault(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}

			@Override
			public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
				return getBlockState(pos).getFluidState();
			}

			@Override
			public int getHeight() {
				return 384;
			}

			@Override
			public int getMinY() {
				return -64;
			}
		};
		BlockPos oven = new BlockPos(0, 1, 0);
		assertNull(WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)));
		for (int y = 2; y < 6; y++) {
			world.put(new BlockPos(0, y, 0), ModBlocks.GINGERBREAD_WALL.defaultBlockState());
			assertEquals(new BlockPos(0, y, 0), WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)));
		}
		world.put(new BlockPos(0, 6, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		assertNull(WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)), "blocked off");
		world.put(new BlockPos(0, 7, 0), ModBlocks.GINGERBREAD_WALL.defaultBlockState());
		assertEquals(new BlockPos(0, 7, 0), WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)), "through the roof");
		world.put(new BlockPos(0, 7, 0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		world.put(new BlockPos(0, 8, 0), ModBlocks.GINGERBREAD_WALL.defaultBlockState());
		assertNull(WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)), "two blocks thick");
		world.put(new BlockPos(0, 6, 0), net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
		world.put(new BlockPos(0, 7, 0), net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
		assertEquals(new BlockPos(0, 8, 0), WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)), "brick, with a wall on top");
		world.put(new BlockPos(0, 8, 0), net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
		assertNull(WitchOvenBlock.chimneyTop(level, oven, b -> b.getBlock() instanceof net.minecraft.world.level.block.WallBlock, b -> b.is(net.minecraft.world.level.block.Blocks.BRICKS)), "brick at the top lets nothing out");
	}

	private static final int NEAREST = 16, FURTHEST = 24;

	/** From the door to the village without going back through the house, or further than the structures that make each section can build. */
	@Test
	void theTrailFromTheVillage() {
		var village = new net.minecraft.world.level.ChunkPos(0, 0);
		for (int x = -FURTHEST; x <= FURTHEST; x++) {
			for (int z = -FURTHEST; z <= FURTHEST; z++) {
				if (x * x + z * z < NEAREST * NEAREST || x * x + z * z > FURTHEST * FURTHEST) {
					continue;
				}
				var house = new net.minecraft.world.level.ChunkPos(x, z);
				BlockPos middle = house.getMiddleBlockPosition(70);
				Direction away = WitchHouseStructure.facing(BlockPos.ZERO.subtract(middle)).rotate(Direction.SOUTH);
				BlockPos from = middle.relative(away, 8 + CrumbTrailPiece.LENGTH), to = VillageTrailPiece.end(middle, BlockPos.ZERO);
				for (int wiggle : new int[] {0, 90, 777}) {
					var path = VillageTrailPiece.path(from, away, to, wiggle);
					BlockPos last = from;
					int parts = 0;
					for (int section = 0; section < VillageTrailPiece.SECTIONS; section++) {
						var start = NearVillagePlacement.section(section, house, village);
						for (BlockPos p : VillageTrailPiece.part(path, section)) {
							assertTrue(Math.max(Math.abs((p.getX() >> 4) - start.x()), Math.abs((p.getZ() >> 4) - start.z())) <= 8, house + " " + section + " " + p);
							assertTrue(Math.max(Math.abs(p.getX() - middle.getX()), Math.abs(p.getZ() - middle.getZ())) > 12, "through the house: " + house + " " + p);
							assertTrue(p.distManhattan(last) <= 4, house + " " + last + " " + p);
							last = p;
							parts++;
						}
					}
					assertEquals(path.size(), parts);
					assertTrue(Math.sqrt(last.distSqr(BlockPos.ZERO.atY(70))) < 32, house + " " + last);
				}
			}
		}
	}

	/** Never too near, and in the village's own square of the grid, or the game's search would miss it. The trail's sections too. */
	@Test
	void everyHouseIsAHikeFromItsVillage() {
		for (int square : new int[] {-3, -1, 0, 5}) {
			for (int vx = 0; vx < 26; vx++) {
				for (int vz = 0; vz < 26; vz++) {
					var village = new net.minecraft.world.level.ChunkPos(square * 34 + vx, -square * 34 + vz);
					var places = NearVillagePlacement.places(village, 34, NEAREST, FURTHEST);
					assertTrue(places.size() >= 96, village + ": " + places.size());
					Set<Object> tried = new HashSet<>();
					for (int turn = 0; turn < 96; turn++) {
						var house = NearVillagePlacement.pick(places, 0.999F, turn);
						tried.add(house);
						assertTrue(Math.hypot(house.x() - village.x(), house.z() - village.z()) >= NEAREST);
						for (var at : new net.minecraft.world.level.ChunkPos[] {house, NearVillagePlacement.section(0, house, village), NearVillagePlacement.section(1, house, village)}) {
							assertEquals(square, Math.floorDiv(at.x(), 34));
							assertEquals(-square, Math.floorDiv(at.z(), 34));
						}
					}
					assertTrue(tried.size() > 80, "different ones each turn: " + tried.size());
				}
			}
		}
	}

	@Test
	void aVillagesTwoHousesAreInDifferentDirections() {
		var village = new net.minecraft.world.level.ChunkPos(10, 10);
		var one = new net.minecraft.world.level.ChunkPos(30, 10);
		assertFalse(WitchHouseStructure.apart(village, one, new net.minecraft.world.level.ChunkPos(33, 14)));
		assertTrue(WitchHouseStructure.apart(village, one, new net.minecraft.world.level.ChunkPos(26, 26)));
		assertTrue(WitchHouseStructure.apart(village, one, new net.minecraft.world.level.ChunkPos(-10, 10)));
	}

	@Test
	void hillsHideTheHouse() {
		int[] flat = new int[40], hill = new int[40];
		hill[20] = 6;
		assertTrue(Villages.clear(flat, 7, 39));
		assertFalse(Villages.clear(hill, 7, 39));
	}
}
