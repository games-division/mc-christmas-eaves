// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import dev.xmas.Xmas;
import dev.xmas.block.entity.LightsBlockEntity;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import org.jspecify.annotations.Nullable;

/**
 * One chunk of the village, as it faces on the plan: data/xmas/village/{x}_{z}.nbt, or village_red and so on where another look differs, made by tools/build_village.py or saved
 * from the game. {@code edge} is 0 where the village itself stands; elsewhere it's how far away that is, and the land is
 * reshaped to meet it.
 */
record VillageTile(int y, BlockState[] palette, byte[] blocks, byte[] edge, ListTag entities, ListTag giants, ListTag garrison, byte[] rim) {
	/** How far out the land is reshaped, as in tools/build_village.py. */
	private static final int BLEND = 24;
	/** The furthest down to fill, over caves. */
	private static final int DEEP = 48;
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	/** How much higher than the site the land should meet it, in each column. Only a castle's isn't level. */
	private static final byte[] FLAT = new byte[256];

	private static String file(int i, int j) {
		return i + "_" + j + ".nbt";
	}

	private static @Nullable InputStream open(int i, int j, String look) {
		if (Hamlets.is(look)) return Village.class.getResourceAsStream("/data/xmas/" + look + "/" + file(i, j));
		InputStream own = look.equals(Village.LOOKS.getFirst()) ? null : Village.class.getResourceAsStream("/data/xmas/village_" + look + "/" + file(i, j));
		return own != null ? own : Village.class.getResourceAsStream("/data/xmas/village/" + file(i, j));
	}

	static @Nullable VillageTile load(int i, int j, String look) {
		try (InputStream in = open(i, j, look)) {
			if (in == null) return null;
			CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			ListTag names = tag.getListOrEmpty("palette");
			BlockState[] palette = new BlockState[names.size()];
			for (int n = 0; n < palette.length; n++) palette[n] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, names.getCompoundOrEmpty(n));
			return new VillageTile(tag.getIntOr("y", 0), palette, tag.getByteArray("blocks").orElseThrow(), tag.getByteArray("edge").orElseThrow(), tag.getListOrEmpty("entities"), tag.getListOrEmpty("giants"),
					tag.getListOrEmpty("garrison"), tag.getByteArray("rim").orElse(FLAT));
		} catch (IOException e) {
			throw new IllegalStateException("Can't read part of Santa's village: " + file(i, j), e);
		}
	}

	/** Which columns of this chunk the village itself stands on, by z * 16 + x. */
	static java.util.BitSet stands(Village.Site site, int chunkX, int chunkZ) {
		java.util.BitSet out = new java.util.BitSet(256);
		int[] at = Village.turn(chunkX - site.x(), chunkZ - site.z(), -site.turns());
		VillageTile tile = load(at[0], at[1], site.look());
		if (tile == null) return out;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int[] in = Village.turnIn(x, z, site.turns());
				if (tile.edge[z * 16 + x] == 0) out.set(in[1] * 16 + in[0]);
			}
		}
		return out;
	}

	/** What the plan has here: {@code plan} as in {@link Village.Site#onPlan}, for the small ones. */
	static BlockState planned(String look, BlockPos plan) {
		VillageTile tile = load(Math.floorDiv(plan.getX() + 8, 16), Math.floorDiv(plan.getZ() + 8, 16), look);
		int up = tile == null ? -1 : plan.getY() - tile.y;
		if (up < 0 || up >= tile.height()) return Blocks.AIR.defaultBlockState();
		return tile.palette[tile.blocks[(up * 16 + Math.floorMod(plan.getZ() + 8, 16)) * 16 + Math.floorMod(plan.getX() + 8, 16)] & 0xFF];
	}

	int height() {
		return blocks.length / 256;
	}

	private static Rotation back(int turns) {
		return Rotation.values()[-turns & 3];
	}

	static void place(WorldGenLevel level, ChunkAccess chunk, Village.Site site) {
		int[] at = Village.turn(chunk.getPos().x() - site.x(), chunk.getPos().z() - site.z(), -site.turns());
		VillageTile tile = load(at[0], at[1], site.look());
		if (tile == null) return;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockState[] turned = new BlockState[tile.palette.length];
		for (int n = 0; n < turned.length; n++) turned[n] = tile.palette[n].rotate(site.rotation());
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int edge = tile.edge[z * 16 + x] & 0xFF;
				if (edge > BLEND) continue;
				int[] in = Village.turnIn(x, z, site.turns());
				pos.set(chunk.getPos().getMinBlockX() + in[0], 0, chunk.getPos().getMinBlockZ() + in[1]);
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) - 1;
				if (edge == 0) {
					tile.column(level, chunk, pos, x, z, site.y(), top, turned);
				} else {
					blend(level, pos, site.y() + tile.rim[z * 16 + x], top, edge);
				}
			}
		}
		for (int n = 0; n < tile.entities.size(); n++) {
			CompoundTag entry = tile.entities.getCompoundOrEmpty(n);
			int[] in = Village.turnIn(entry.getIntOr("x", 0), entry.getIntOr("z", 0), site.turns());
			pos.set(chunk.getPos().getMinBlockX() + in[0], site.y() + tile.y + entry.getIntOr("y", 0), chunk.getPos().getMinBlockZ() + in[1]);
			BlockEntity be = level.getBlockEntity(pos);
			if (be != null) be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), entry.getCompoundOrEmpty("nbt")));
			if (be instanceof LightsBlockEntity lights) lights.turn(site.rotation());
		}
		tile.garrison(level, chunk, site);
		for (int n = 0; n < tile.giants.size(); n++) { // who lives here, at their places round the fire
			CompoundTag entry = tile.giants.getCompoundOrEmpty(n);
			int[] in = Village.turnIn(entry.getIntOr("x", 0), entry.getIntOr("z", 0), site.turns());
			pos.set(chunk.getPos().getMinBlockX() + in[0], site.y() + entry.getIntOr("y", 0), chunk.getPos().getMinBlockZ() + in[1]);
			dev.xmas.giant.GiantVillage.moveIn(level, pos.immutable(), site.onPlan(0, 1, 0), entry.getIntOr("look", 0));
		}
	}

	private void garrison(WorldGenLevel level, ChunkAccess chunk, Village.Site site) {
		for (int n = 0; n < garrison.size(); n++) {
			CompoundTag entry = garrison.getCompoundOrEmpty(n);
			int[] in = Village.turnIn(entry.getIntOr("x", 0), entry.getIntOr("z", 0), site.turns());
			BlockPos post = new BlockPos(chunk.getPos().getMinBlockX() + in[0], site.y() + entry.getIntOr("y", 0), chunk.getPos().getMinBlockZ() + in[1]);
			dev.xmas.frost.Castle.post(level, post, entry.getIntOr("yaw", 0) + 90 * site.turns(), entry.getIntOr("kind", 0));
		}
	}

	private void column(WorldGenLevel level, ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z, int base, int top, BlockState[] turned) {
		for (int up = 0; up < height() || base + y + up <= top; up++) {
			BlockState state = up < height() ? turned[blocks[(up * 16 + z) * 16 + x] & 0xFF] : Blocks.AIR.defaultBlockState();
			pos.setY(base + y + up);
			if (level.getBlockState(pos) == state) continue;
			level.setBlock(pos, state, QUIETLY);
			// Only one part of a tree or snowman has a block entity: without this the game looks for one in the others too, and says so in the log.
			if (state.getBlock() instanceof EntityBlock block && block.newBlockEntity(pos, state) == null) chunk.removeBlockEntity(pos);
			// The rough version leaves fences to join themselves up, once the chunk is in use.
			if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) chunk.markPosForPostProcessing(pos);
		}
		for (int down = 1; down <= DEEP; down++) {
			pos.setY(base + y - down);
			if (level.getBlockState(pos).isSolid()) break;
			level.setBlock(pos, Blocks.STONE.defaultBlockState(), QUIETLY);
		}
	}

	/** Raises or lowers the land, less and less further out, keeping what it's made of on top. */
	private static void blend(WorldGenLevel level, BlockPos.MutableBlockPos pos, int base, int top, int edge) {
		double t = edge / (BLEND + 1.0);
		int to = base + (int) Math.round((top - base) * t * t * (3 - 2 * t));
		if (to == top) return;
		BlockState cap = level.getBlockState(pos.setY(top));
		if (!cap.isSolid() || !cap.getFluidState().isEmpty() || cap.is(Blocks.ICE)) cap = Blocks.SNOW_BLOCK.defaultBlockState();
		for (int y = top; y > to; y--) level.setBlock(pos.setY(y), Blocks.AIR.defaultBlockState(), QUIETLY);
		for (int y = Math.min(top, to - 2); y <= to; y++) level.setBlock(pos.setY(y), y > to - 3 ? cap : Blocks.STONE.defaultBlockState(), QUIETLY);
	}

	/** Writes the village as it stands now, after building in it, turned back to face as on the plan. Returns how many files. */
	static int save(ServerLevel level, Village.Site site, Path folder) throws IOException {
		Files.createDirectories(folder);
		int files = 0;
		for (int i = -Village.TILES; i <= Village.TILES; i++) {
			for (int j = -Village.TILES; j <= Village.TILES; j++) {
				VillageTile was = load(i, j, site.look());
				if (was == null) continue;
				int[] at = Village.turn(i, j, site.turns());
				NbtIo.writeCompressed(was.now(level, site, site.x() + at[0] << 4, site.z() + at[1] << 4), folder.resolve(file(i, j)));
				files++;
			}
		}
		return files;
	}

	private CompoundTag now(ServerLevel level, Village.Site site, int minX, int minZ) {
		level.getChunk(minX >> 4, minZ >> 4);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int tall = 0;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int[] in = Village.turnIn(x, z, site.turns());
				if (edge[z * 16 + x] == 0) tall = Math.max(tall, level.getHeight(Heightmap.Types.WORLD_SURFACE, minX + in[0], minZ + in[1]) - site.y() - y);
			}
		}
		Object2IntLinkedOpenHashMap<BlockState> used = new Object2IntLinkedOpenHashMap<>();
		used.put(Blocks.AIR.defaultBlockState(), 0);
		byte[] all = new byte[tall * 256];
		ListTag things = new ListTag();
		for (int up = 0; up < tall; up++) {
			for (int z = 0; z < 16; z++) {
				for (int x = 0; x < 16; x++) {
					if (edge[z * 16 + x] != 0) continue;
					int[] in = Village.turnIn(x, z, site.turns());
					pos.set(minX + in[0], site.y() + y + up, minZ + in[1]);
					BlockState state = level.getBlockState(pos).rotate(back(site.turns()));
					int id = used.computeIfAbsent(state, s -> used.size());
					if (id > 255) throw new IllegalStateException("More than 256 kinds of block in the chunk at " + minX + ", " + minZ);
					all[(up * 16 + z) * 16 + x] = (byte) id;
					BlockEntity be = level.getBlockEntity(pos);
					if (be instanceof LightsBlockEntity lights) be = lights.forVillage(back(site.turns()));
					if (be != null) {
						CompoundTag entry = new CompoundTag();
						entry.putInt("x", x);
						entry.putInt("y", up);
						entry.putInt("z", z);
						entry.put("nbt", be.saveWithFullMetadata(level.registryAccess()));
						things.add(entry);
					}
				}
			}
		}
		ListTag names = new ListTag();
		used.keySet().forEach(state -> names.add(NbtUtils.writeBlockState(state)));
		CompoundTag tag = new CompoundTag();
		tag.putInt("y", y);
		tag.put("palette", names);
		tag.putByteArray("blocks", all);
		tag.putByteArray("edge", edge);
		tag.put("entities", things);
		return tag;
	}
}
