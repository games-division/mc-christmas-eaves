// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.witch;

import dev.xmas.Xmas;
import dev.xmas.block.LightsBlock;
import dev.xmas.lights.Edges;
import dev.xmas.lights.Icing;
import dev.xmas.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** One of the houses, cellar and all, drawn by tools/build_houses.py. */
public class WitchHousePiece extends TemplateStructurePiece {
	/** How far the floor is above the bottom of the template: the cellar. */
	public static final int FLOOR = 4;
	public static final List<Identifier> HOUSES = List.of(Xmas.id("witch_house/farm_house"), Xmas.id("witch_house/cottage"), Xmas.id("witch_house/tower"));
	/**
	 * The colours each house can be iced in, by dye id. The templates are drawn in white, red, lime, yellow and gray:
	 * {the main line, red's, lime's, yellow's, gray's}.
	 */
	static final int[][] COLOURS = {
			{0, 14, 5, 4, 7}, // as drawn
			{0, 6, 3, 4, 8}, // pink, light blue and yellow
			{0, 14, 13, 14, 0}, // white, red and green
			{6, 0, 2, 10, 0}, // pink, white, magenta and purple
			{0, 11, 3, 9, 8}, // white and blues
			{0, 1, 4, 14, 12}, // orange, yellow and red
	};
	private static final int[] DRAWN = {0, 14, 5, 4, 7};
	/** How far down the foundations go to meet the ground. */
	private static final int FOUNDATION = 12;

	private final int colours;
	private final boolean kids;

	public WitchHousePiece(StructureTemplateManager templates, Identifier house, BlockPos at, Rotation rotation, int colours, boolean kids) {
		super(WitchHouses.HOUSE_PIECE, 0, templates, house, house.toString(), settings(rotation, colours), at);
		this.colours = colours;
		this.kids = kids;
	}

	public WitchHousePiece(StructureTemplateManager templates, CompoundTag tag) {
		super(WitchHouses.HOUSE_PIECE, tag, templates, id -> settings(tag.read("Rot", Rotation.LEGACY_CODEC).orElse(Rotation.NONE), tag.getIntOr("Colours", 0)));
		this.colours = tag.getIntOr("Colours", 0);
		this.kids = tag.getBooleanOr("Kids", false);
	}

	/** Placed exactly as drawn: nothing is asked to join up again, as the rest of the house may be in a chunk that's still to come. */
	static StructurePlaceSettings settings(Rotation rotation, int colours) {
		return new StructurePlaceSettings().setRotation(rotation).setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
				.addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK).addProcessor(new IcingProcessor(Math.floorMod(colours, COLOURS.length)));
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.store("Rot", Rotation.LEGACY_CODEC, placeSettings.getRotation());
		tag.putInt("Colours", colours);
		tag.putBoolean("Kids", kids);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk,
			ChunkPos chunkPos, BlockPos reference) {
		super.postProcess(level, structures, generator, random, chunk, chunkPos, reference);
		// Foundations: from under the floor and the cellar down to firm ground.
		BlockState filling = ModBlocks.GINGERBREAD_BLOCK.defaultBlockState();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int floor = templatePosition.getY() + FLOOR;
		for (int x = Math.max(boundingBox.minX(), chunk.minX()); x <= Math.min(boundingBox.maxX(), chunk.maxX()); x++) {
			for (int z = Math.max(boundingBox.minZ(), chunk.minZ()); z <= Math.min(boundingBox.maxZ(), chunk.maxZ()); z++) {
				if (!isOurs(level.getBlockState(pos.set(x, floor, z)))) {
					continue;
				}
				boolean cellar = isOurs(level.getBlockState(pos.set(x, templatePosition.getY(), z)));
				int y = cellar ? templatePosition.getY() - 1 : floor - 1;
				for (int i = 0; i < FOUNDATION; i++, y--) {
					BlockState there = level.getBlockState(pos.set(x, y, z));
					if (!there.canBeReplaced() && !there.isAir() && there.getFluidState().isEmpty()) {
						break;
					}
					level.setBlock(pos, filling, 2);
				}
			}
		}
	}

	private static boolean isOurs(BlockState state) {
		return ModBlocks.GINGERBREAD.containsValue(state.getBlock());
	}

	@Override
	protected void handleDataMarker(String what, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox chunk) {
		if (!chunk.isInside(pos)) {
			return;
		}
		switch (what) {
			case "witch" -> GingerbreadWitch.moveIn(level, pos);
			case "kids" -> {
				if (kids) {
					// The cage is two by two, whichever way the house faces.
					Captives.lockUp(level, pos, pos.offset(StructureTemplate.calculateRelativePosition(
							new StructurePlaceSettings().setRotation(placeSettings.getRotation()), new BlockPos(1, 0, 1))));
				}
			}
			default -> {}
		}
	}

	/** Where the trail of crumbs starts, and the way it sets off. */
	BlockPos trailStart() {
		return template.filterBlocks(templatePosition, placeSettings, Blocks.STRUCTURE_BLOCK).stream()
				.filter(b -> b.nbt() != null && "trail".equals(b.nbt().getStringOr("metadata", ""))).map(StructureTemplate.StructureBlockInfo::pos)
				.findFirst().orElse(templatePosition);
	}

	/** Colours the icing for this house, and turns it round with the house: templates only turn block states. */
	record IcingProcessor(int colours) implements StructureProcessor {
		static final com.mojang.serialization.MapCodec<IcingProcessor> CODEC =
				com.mojang.serialization.Codec.INT.fieldOf("colours").xmap(IcingProcessor::new, IcingProcessor::colours);

		@Override
		public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos inTemplate,
				StructureTemplate.StructureBlockInfo block, StructurePlaceSettings settings) {
			if (block.nbt() == null || !(block.state().getBlock() instanceof LightsBlock)) {
				return block;
			}
			CompoundTag tag = block.nbt().copy();
			Icing icing = turn(new Icing(tag.getLongOr("icing_low", 0), tag.getLongOr("icing_high", 0)), settings.getRotation(), COLOURS[colours]);
			tag.putLong("icing_low", icing.low());
			tag.putLong("icing_high", icing.high());
			return new StructureTemplate.StructureBlockInfo(block.pos(), block.state(), tag);
		}

		@Override
		public com.mojang.serialization.MapCodec<IcingProcessor> codec() {
			return CODEC;
		}
	}

	static Icing turn(Icing icing, Rotation rotation, int[] colours) {
		Icing turned = Icing.NONE;
		for (int place = 0; place < Icing.PLACES; place++) {
			int colour = icing.colour(place);
			if (colour >= 0) {
				for (int i = 0; i < DRAWN.length; i++) {
					if (DRAWN[i] == colour) {
						colour = colours[i];
						break;
					}
				}
				turned = turned.with(Icing.place(turn(Icing.host(place), rotation), turn(Icing.side(place), rotation)), colour);
			}
		}
		return turned;
	}

	private static int turn(int face, Rotation rotation) {
		return face <= Edges.UP ? face : rotation.rotate(Direction.from3DDataValue(face)).get3DDataValue();
	}
}
