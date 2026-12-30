// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sugar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.xmas.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Coloured sugar and its patterns (FROSTHEIM.md). */
class SugarTest {
	private static final int R = DyeColor.RED.ordinal(), S = SugarPattern.PLAIN;

	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	private static SugarPattern of(String rows) {
		return new SugarPattern(rows.replace(" ", "").chars().mapToObj(c -> c == 'R' ? R : S).toList());
	}

	private static ItemStack craft(int width, int height, ItemStack... in) {
		return SugarRecipe.INSTANCE.assemble(CraftingInput.of(width, height, List.of(in)));
	}

	private static ItemStack sugar(int colour) {
		return new ItemStack(colour == S ? Items.SUGAR : ModItems.COLOURED_SUGAR.get(DyeColor.byId(colour)));
	}

	@Test
	void oneDyeColoursUpToEight() {
		ItemStack two = craft(2, 1, sugar(S), new ItemStack(BuiltIn.dye("red")));
		assertTrue(two.is(ModItems.COLOURED_SUGAR.get(DyeColor.RED)));
		assertEquals(1, two.getCount());
		List<ItemStack> eight = new ArrayList<>();
		for (int i = 0; i < 8; i++) eight.add(sugar(S));
		eight.add(5, new ItemStack(BuiltIn.dye("lime")));
		ItemStack made = craft(3, 3, eight.toArray(ItemStack[]::new));
		assertTrue(made.is(ModItems.COLOURED_SUGAR.get(DyeColor.LIME)));
		assertEquals(8, made.getCount());
		assertTrue(craft(2, 1, sugar(R), new ItemStack(BuiltIn.dye("lime"))).isEmpty());
		assertTrue(craft(3, 1, sugar(S), new ItemStack(BuiltIn.dye("lime")), new ItemStack(BuiltIn.dye("red"))).isEmpty());
	}

	@Test
	void nineSugarKeepTheirPattern() {
		SugarPattern stripe = of("SSS SSR SRR");
		ItemStack made = craft(3, 3, stripe.cells().stream().map(SugarTest::sugar).toArray(ItemStack[]::new));
		assertEquals(1, made.getCount());
		assertEquals(stripe, made.get(SugarPattern.TYPE));
		assertTrue(craft(2, 2, sugar(S), sugar(S), sugar(S), sugar(S)).isEmpty());
	}

	/** Owner: the two wide-stripe blocks, turn about, make unbroken diagonal lines; so does the thin one by itself. */
	@Test
	void stripesMeetAcrossBlocks() {
		SugarPattern a = of("SSS SSR SRR"), b = of("RRR RRS RSS"), thin = of("SSR SRS RSS");
		for (SugarPattern[] pair : new SugarPattern[][] {{a, b}, {thin, thin}}) {
			SugarPicture[] pictures = new SugarPicture[2];
			for (int n = 0; n < 2; n++) {
				int own = n;
				pictures[n] = SugarPicture.of(pair[n], (dx, dy) -> pair[Math.floorMod(own + dx + dy, 2)]);
			}
			for (int y = 1; y < 48; y++) {
				for (int x = 0; x < 47; x++) { // one pixel right and one up is the same line
					assertEquals(wall(pictures, x, y), wall(pictures, x + 1, y - 1), x + ", " + y);
				}
			}
		}
	}

	private static int wall(SugarPicture[] pictures, int x, int y) {
		return pictures[(x / 16 + y / 16) % 2].pixel(x % 16, y % 16);
	}

	/** An early drawing had stray marks beside the ends of a thin stripe: by itself, each row is one unbroken run of red. */
	@Test
	void thinStripesHaveNoStrayMarks() {
		for (String rows : new String[] {"SSR SRS RSS", "RSS SRS SSR"}) {
			SugarPicture p = SugarPicture.alone(of(rows));
			for (int y = 0; y < 16; y++) {
				int starts = 0;
				for (int x = 0; x < 16; x++) if (p.pixel(x, y) == R && (x == 0 || p.pixel(x - 1, y) != R)) starts++;
				assertEquals(1, starts, rows + " row " + y);
			}
		}
	}

	@Test
	void theBackIsTheMirrorImage() {
		assertEquals(of("SSS RSS RRS"), of("SSS SSR SRR").mirrored());
		SugarPicture front = SugarPicture.alone(of("SSR SRS RSS")), back = SugarPicture.alone(of("SSR SRS RSS").mirrored());
		for (int n = 0; n < 256; n++) assertEquals(front.pixel(n % 16, n / 16), back.pixel(15 - n % 16, n / 16));
	}

	@Test
	void straightStripesStaySquareAndPatchesCoverTheFace() {
		SugarPicture upright = SugarPicture.alone(of("SRR SRR SRR"));
		assertEquals(2, upright.patches().size());
		for (String rows : new String[] {"SSS SSR SRR", "SRS RSR SRS", "RSR SRS RSR", "SSR SRS RSS"}) {
			SugarPicture p = SugarPicture.alone(of(rows));
			assertEquals(256, p.patches().stream().mapToInt(q -> (q.x1() - q.x0()) * (q.y1() - q.y0())).sum(), rows);
			p.patches().forEach(q -> assertEquals(q.colour(), p.pixel(q.x1() - 1, q.y1() - 1), rows));
		}
	}

	@Test
	void savesByName() {
		SugarPattern p = of("SSS SSR SRR");
		var json = SugarPattern.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
		assertEquals("[\"sugar\",\"sugar\",\"sugar\",\"sugar\",\"sugar\",\"red\",\"sugar\",\"red\",\"red\"]", json.toString());
		assertEquals(p, SugarPattern.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
	}

	private static final class BuiltIn {
		static net.minecraft.world.item.Item dye(String colour) {
			return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(colour + "_dye"));
		}
	}
}
