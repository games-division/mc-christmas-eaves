// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import com.mojang.serialization.MapCodec;
import dev.xmas.Xmas;
import dev.xmas.block.LightsBlock;
import dev.xmas.lights.Edges;
import dev.xmas.lights.Icing;
import dev.xmas.lights.IcingLines;
import dev.xmas.lights.LightGeometry;
import dev.xmas.lights.LightKind;
import dev.xmas.lights.LightsData;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.CustomUnbakedBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The chunk-mesh model of a light cell: the wire and, while they're off, the clear glass bulbs, built from the block entity's render data
 * ({@link LightsData}) with {@link LightGeometry}. It changes only when lights are added or removed; lit bulbs and
 * their patterns are drawn on top by {@link LightsRenderer}, so animation never re-meshes the chunk.
 */
public final class LightsModel implements BlockStateModel {
	public static final Identifier TYPE = Xmas.id("lights");
	/** A plain light texture, tinted per box. */
	private static final Identifier WIRE = Xmas.id("block/light_wire"), ICING = Xmas.id("block/icing"), BULB = Xmas.id("block/light_bulb");

	/** Referenced from the blockstate file: {"variants": {"": {"fabric:type": "xmas:lights"}}}. */
	public record Unbaked() implements CustomUnbakedBlockStateModel {
		public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

		@Override
		public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
			return CODEC;
		}

		@Override
		public void resolveDependencies(ResolvableModel.Resolver resolver) {}

		@Override
		public BlockStateModel bake(ModelBaker baker) {
			Map<LightKind, Material.Baked> ropes = new EnumMap<>(LightKind.class);
			for (LightKind k : LightKind.values()) {
				if (k.trim()) {
					ropes.put(k, baker.materials().get(new Material(Xmas.id("block/" + k.itemName)), () -> "xmas:lights"));
				}
			}
			return new LightsModel(baker.materials().get(new Material(WIRE), () -> "xmas:lights"),
					baker.materials().get(new Material(ICING), () -> "xmas:lights"),
					baker.materials().get(new Material(BULB), () -> "xmas:lights"), ropes);
		}
	}

	private final Material.Baked wire, icing, bulb;

	private final Map<LightKind, Material.Baked> ropes;

	private LightsModel(Material.Baked wire, Material.Baked icing, Material.Baked bulb, Map<LightKind, Material.Baked> ropes) {
		this.wire = wire;
		this.icing = icing;
		this.bulb = bulb;
		this.ropes = ropes;
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<Direction> cullTest) {
		Object data = level.getBlockEntityRenderData(pos);
		LightsData d = LightsData.of(data);
		if (d == null || d.isEmpty()) {
			return;
		}
		int walls = 0; // which sides have a block against them, so that nobody sees what faces that way
		for (Direction side : Direction.values()) if (level.getBlockState(pos.relative(side)).isSolidRender()) walls |= 1 << side.get3DDataValue();
		LightGeometry.Layout layout = LightGeometry.layout(d, pos.getX(), pos.getY(), pos.getZ());
		for (LightGeometry.Box b : layout.wire()) {
			box(emitter, b, 0xFF000000 | b.rgb(), ChunkSectionLayer.CUTOUT, walls);
		}
		for (LightGeometry.Rope r : layout.ropes()) {
			rope(emitter, r);
		}
		int light = d.icing().isEmpty() ? 0 : LightCoordsUtil.getLightCoords(level, pos);
		for (int p = 0; p < Icing.PLACES; p++) {
			int colour = d.icing().colour(p);
			if (colour >= 0) {
				int argb = 0xFF000000 | DyeColor.byId(colour).getTextureDiffuseColor();
				for (Icing.Bead b : IcingLines.beads(level, pos, p)) {
					ice(emitter, b, argb, light);
				}
			}
		}
		if (data instanceof LightsData.Steady) {
			for (LightGeometry.Bulb b : layout.bulbs()) {
				if (b.drop() < 0) {
					glowing(emitter, b.box(), walls);
				}
			}
			return;
		}
		if (state.getValue(LightsBlock.LIT)) {
			return; // the renderer draws the bulbs: glass in the mesh would be drawn over their glow and wash it out
		}
		for (LightGeometry.Bulb b : layout.bulbs()) {
			box(emitter, b.box(), glass(b.box().rgb()), ChunkSectionLayer.TRANSLUCENT, walls);
		}
	}

	/** A bulb lit at the brightness in {@code argb}'s alpha (see {@link dev.xmas.lights.Pattern#scale}): from clear glass to its full colour. */
	static int lit(int argb) {
		int glass = glass(argb), level = argb >>> 24, out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int from = (glass >>> shift) & 0xFF, to = shift == 24 ? 0xFF : (argb >>> shift) & 0xFF;
			out |= (from + (to - from) * level / 255) << shift;
		}
		return out;
	}

	/**
	 * An unlit bulb (ARGB): glass in a deeper shade of its own colour (owner, 2026-12-24: not black, but not whitish
	 * either, or the patterns hardly show). Pale colours are deepened, so a white icicle goes ice blue, not grey.
	 */
	static int glass(int rgb) {
		int out = 0xD8;
		float max = Math.max(1, Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF)));
		boolean icy = (rgb & 0xFF) == max; // near-white blues need a stronger push to read as ice, warm ones less or they go brown
		for (int shift = 16; shift >= 0; shift -= 8) {
			float share = ((rgb >> shift) & 0xFF) / max;
			float depth = (float) Math.pow(icy ? Math.max(share, 0.8f) : share, icy ? 6 : 2.5);
			out = out << 8 | Math.round(max * (0.08f + 0.44f * depth));
		}
		return out;
	}

	/** Garland and tinsel are three crossed strips along the edge's {@link LightGeometry#rope line}, this wide each side of it (pixels). */
	private static final float ROPE_HALF = 4;

	private void rope(QuadEmitter e, LightGeometry.Rope r) {
		int axis = Edges.axis(r.edge());
		// The two directions across it. Upright "across" (not square to the line) keeps one block's swag meeting the next.
		int across = axis == Edges.X ? Edges.Z : Edges.X, up = axis == Edges.Y ? Edges.Z : Edges.Y;
		int steps = LightGeometry.sags(r.edge()) ? 4 : 1; // as many as it takes to look curved: there may be thousands in view
		Material.Baked sprite = ropes.get(r.kind());
		for (int plane = 0; plane < 3; plane++) {
			double a = Math.PI * plane / 3;
			float dx = (float) Math.cos(a) * ROPE_HALF, dy = (float) Math.sin(a) * ROPE_HALF;
			int shade = plane == 0 ? 0xFFD0D0D0 : plane == 1 ? 0xFFFFFFFF : 0xFFE8E8E8;
			boolean mirrored = plane == 1; // so the strips' patterns don't line up
			for (int i = 0; i < steps; i++) {
				float t0 = (float) i / steps, t1 = (float) (i + 1) / steps;
				float[][] c = new float[4][];
				for (int n = 0; n < 4; n++) {
					float side = n == 1 || n == 2 ? -1 : 1;
					c[n] = LightGeometry.rope(r.edge(), n < 2 ? t0 : t1);
					c[n][across] += side * dx;
					c[n][up] += side * dy;
				}
				float v0 = plane == 1 ? 0.5f : 0, u0 = mirrored ? 1 - t0 : t0, u1 = mirrored ? 1 - t1 : t1;
				for (boolean back : new boolean[] {false, true}) {
					for (int n = 0; n < 4; n++) {
						int k = back ? 3 - n : n;
						e.pos(n, c[k][0] / 16, c[k][1] / 16, c[k][2] / 16);
						e.uv(n, k < 2 ? u0 : u1, k == 1 || k == 2 ? v0 + 0.5f : v0);
						e.color(n, shade);
					}
					e.cullFace(null);
					e.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
					e.shadeDirectionOverride(Direction.UP);
					e.chunkLayer(ChunkSectionLayer.CUTOUT);
					e.ambientOcclusion(TriState.FALSE);
					e.emit();
				}
			}
		}
	}

	/** One box of icing. It can reach outside the cell (down onto a slab), so each face takes its own piece of the texture. */
	private void ice(QuadEmitter e, Icing.Bead b, int argb, int light) {
		float[] lo = {b.x0() / 16, b.y0() / 16, b.z0() / 16}, hi = {b.x1() / 16, b.y1() / 16, b.z1() / 16};
		for (Direction face : Direction.values()) {
			int f = face.get3DDataValue(), axis = Edges.axisOfFace(f), up = axis == Edges.Y ? Edges.Z : Edges.Y, across = 3 - axis - up;
			boolean high = Edges.positive(f);
			// Round the corners in the order that faces outwards: which way round depends on the axis and the side.
			boolean flip = high == (axis != Edges.Z);
			float w = Math.min(1, hi[across] - lo[across]), h = Math.min(1, hi[up] - lo[up]);
			for (int n = 0; n < 4; n++) {
				int c = flip ? 3 - n : n;
				float[] at = new float[3];
				at[axis] = high ? hi[axis] : lo[axis];
				boolean right = c == 1 || c == 2, top = c >= 2;
				at[across] = right ? hi[across] : lo[across];
				at[up] = top ? hi[up] : lo[up];
				e.pos(n, at[0], at[1], at[2]).uv(n, right ? w : 0, top ? h : 0).color(n, argb);
			}
			e.nominalFace(face);
			e.cullFace(null);
			e.materialBake(icing, MutableQuadView.BAKE_NORMALIZED);
			e.minLightmap(light); // the back shows past the block's edge, and would take its light from inside the block
			e.chunkLayer(ChunkSectionLayer.CUTOUT);
			e.ambientOcclusion(TriState.FALSE);
			e.emit();
		}
	}

	/** A bulb that stays lit: as {@link LightsRenderer} draws one, a little bigger and at full brightness. */
	private void glowing(QuadEmitter e, LightGeometry.Box b, int walls) {
		float g = LightsRenderer.GROW;
		float[] lo = {b.x0() - g, b.y0() - g, b.z0() - g}, hi = {b.x1() + g, b.y1() + g, b.z1() + g};
		int argb = lit(0xFF000000 | b.rgb());
		for (Direction face : Direction.values()) {
			int f = face.get3DDataValue(), axis = Edges.axisOfFace(f), up = axis == Edges.Y ? Edges.Z : Edges.Y, across = 3 - axis - up;
			if ((walls >> f & 1) == 1) continue;
			boolean high = Edges.positive(f), flip = high == (axis != Edges.Z);
			for (int n = 0; n < 4; n++) {
				int c = flip ? 3 - n : n;
				boolean right = c == 1 || c == 2, top = c >= 2;
				float[] at = new float[3];
				at[axis] = high ? hi[axis] : lo[axis];
				at[across] = right ? hi[across] : lo[across];
				at[up] = top ? hi[up] : lo[up];
				e.pos(n, at[0], at[1], at[2]).uv(n, right ? 1 : 0, top ? 0 : 1).color(n, argb);
			}
			e.nominalFace(face);
			e.cullFace(null);
			e.materialBake(bulb, MutableQuadView.BAKE_NORMALIZED);
			e.minLightmap(LightCoordsUtil.FULL_BRIGHT);
			e.shadeDirectionOverride(Direction.UP);
			e.chunkLayer(ChunkSectionLayer.CUTOUT);
			e.ambientOcclusion(TriState.FALSE);
			e.emit();
		}
	}

	private void box(QuadEmitter e, LightGeometry.Box b, int argb, ChunkSectionLayer layer, int walls) {
		float x0 = b.x0(), y0 = b.y0(), z0 = b.z0(), x1 = b.x1(), y1 = b.y1(), z1 = b.z1();
		if ((walls >> 0 & 1) == 0) quad(e, Direction.DOWN, argb, layer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
		if ((walls >> 1 & 1) == 0) quad(e, Direction.UP, argb, layer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		if ((walls >> 2 & 1) == 0) quad(e, Direction.NORTH, argb, layer, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
		if ((walls >> 3 & 1) == 0) quad(e, Direction.SOUTH, argb, layer, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
		if ((walls >> 4 & 1) == 0) quad(e, Direction.WEST, argb, layer, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
		if ((walls >> 5 & 1) == 0) quad(e, Direction.EAST, argb, layer, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
	}

	private void quad(QuadEmitter e, Direction face, int argb, ChunkSectionLayer layer, float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, float dx, float dy, float dz) {
		e.pos(0, ax, ay, az).pos(1, bx, by, bz).pos(2, cx, cy, cz).pos(3, dx, dy, dz);
		e.nominalFace(face);
		e.cullFace(null);
		e.materialBake(wire, MutableQuadView.BAKE_LOCK_UV);
		e.color(0, argb).color(1, argb).color(2, argb).color(3, argb);
		e.chunkLayer(layer);
		e.ambientOcclusion(TriState.FALSE);
		e.emit();
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> out) {}

	@Override
	public Material.Baked particleMaterial() {
		return wire;
	}

	@Override
	public int materialFlags() {
		return 0;
	}
}
