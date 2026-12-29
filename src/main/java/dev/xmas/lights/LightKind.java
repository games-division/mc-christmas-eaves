// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/** The kinds of light, each its own item. String kinds run along edges; hanging kinds drape down a face. */
public enum LightKind {
	NONE(0, "none", false, 0x000000, new int[] {0xFFFFFF}),
	MULTI(1, "string_lights", false, 0x1E3A22, new int[] {0xFF2B2B, 0x2EE04E, 0x3F6BFF, 0xFFC21F, 0xE24BFF}),
	WARM_WHITE(2, "warm_white_string_lights", false, 0x1E3A22, new int[] {0xFFD69A}),
	ICICLE(3, "icicle_lights", true, 0xB8C4CE, new int[] {0xEEF8FF, 0xEEF8FF, 0xA6DCFF}),
	STAR(4, "star_lights", true, 0x6E5A2E, new int[] {0xFFD84A, 0xFFE98A}),
	/** XMAS power cable: placed like string lights, but only a wire that carries the controller's link (no bulbs). */
	CABLE(5, "power_cable", false, 0x24402C, new int[] {0x24402C}),
	/** Garland and tinsel: run along edges like string lights, but in a layer of their own, so lights can be woven through. */
	GARLAND(6, "pine_garland"),
	GOLD_TINSEL(7, "gold_tinsel"),
	SILVER_TINSEL(8, "silver_tinsel"),
	RED_TINSEL(9, "red_tinsel"),
	/** Tinsel in every other dye colour, and garland with other berries (owner, 2026-12-29). Saved by id: only add at the end. */
	WHITE_TINSEL(10, "white_tinsel"),
	ORANGE_TINSEL(11, "orange_tinsel"),
	MAGENTA_TINSEL(12, "magenta_tinsel"),
	LIGHT_BLUE_TINSEL(13, "light_blue_tinsel"),
	YELLOW_TINSEL(14, "yellow_tinsel"),
	LIME_TINSEL(15, "lime_tinsel"),
	PINK_TINSEL(16, "pink_tinsel"),
	GRAY_TINSEL(17, "gray_tinsel"),
	LIGHT_GRAY_TINSEL(18, "light_gray_tinsel"),
	CYAN_TINSEL(19, "cyan_tinsel"),
	PURPLE_TINSEL(20, "purple_tinsel"),
	BLUE_TINSEL(21, "blue_tinsel"),
	BROWN_TINSEL(22, "brown_tinsel"),
	GREEN_TINSEL(23, "green_tinsel"),
	BLACK_TINSEL(24, "black_tinsel"),
	GLOW_BERRY_GARLAND(25, "glow_berry_garland"),
	WHITE_BERRY_GARLAND(26, "white_berry_garland"),
	GOLD_BERRY_GARLAND(27, "gold_berry_garland"),
	BLUE_BERRY_GARLAND(28, "blue_berry_garland"),
	PURPLE_BERRY_GARLAND(29, "purple_berry_garland"),
	PINK_BERRY_GARLAND(30, "pink_berry_garland");

	/** In id order: each kind's id is its place in the list. */
	private static final LightKind[] BY_ID = values();

	public final int id;
	/** The item's registry path. */
	public final String itemName;
	public final boolean hanging;
	/** Wire colour (RGB). */
	public final int wire;
	private final int[] palette;

	LightKind(int id, String itemName, boolean hanging, int wire, int[] palette) {
		this.id = id;
		this.itemName = itemName;
		this.hanging = hanging;
		this.wire = wire;
		this.palette = palette;
	}

	/** Garland or tinsel: a texture of its own, no wire or bulbs. */
	LightKind(int id, String itemName) {
		this(id, itemName, false, 0, new int[] {0});
	}

	public static LightKind byId(int id) {
		return id >= 0 && id < BY_ID.length ? BY_ID[id] : NONE;
	}

	/** Garland or tinsel: only for looks, never part of a controller's strand. */
	public boolean trim() {
		return id >= 6;
	}

	/** Pine garland, with berries of any colour (tinsel's texture is animated, this isn't). */
	public boolean garland() {
		return trim() && itemName.endsWith("_garland");
	}

	/** Does this kind have bulbs? (Cable is only wire.) */
	public boolean bulbs() {
		return this != CABLE && this != NONE && !trim();
	}

	/** Bulb colour (RGB) for the n-th bulb along a run. */
	public int colour(int n) {
		return palette[Math.floorMod(n, palette.length)];
	}
}
