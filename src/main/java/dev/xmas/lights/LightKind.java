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
	GARLAND(6, "pine_garland", false, 0, new int[] {0}),
	GOLD_TINSEL(7, "gold_tinsel", false, 0, new int[] {0}),
	SILVER_TINSEL(8, "silver_tinsel", false, 0, new int[] {0}),
	RED_TINSEL(9, "red_tinsel", false, 0, new int[] {0});

	private static final LightKind[] BY_ID = {NONE, MULTI, WARM_WHITE, ICICLE, STAR, CABLE, GARLAND, GOLD_TINSEL, SILVER_TINSEL, RED_TINSEL};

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

	public static LightKind byId(int id) {
		return id >= 0 && id < BY_ID.length ? BY_ID[id] : NONE;
	}

	/** Garland or tinsel: only for looks, never part of a controller's strand. */
	public boolean trim() {
		return id >= 6;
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
