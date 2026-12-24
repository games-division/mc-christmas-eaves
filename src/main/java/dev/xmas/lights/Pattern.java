// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * The light controller's patterns. Each is a pure function of (base colour, strand seed, bulb index along the strand,
 * time in ticks), worked out on the client every frame, so nothing is sent per frame and nothing is re-meshed.
 */
public enum Pattern {
	STEADY("steady"),
	TWINKLE("twinkle"),
	RAINBOW("rainbow"),
	FADE("fade"),
	CHASE("chase");

	public final String key;

	Pattern(String key) {
		this.key = key;
	}

	public static Pattern byId(int id) {
		Pattern[] v = values();
		return v[Math.floorMod(id, v.length)];
	}

	/** The next pattern ({@code step} 1) or the one before ({@code step} -1), wrapping. */
	public Pattern cycle(int step) {
		return byId(ordinal() + step);
	}

	/** Does it switch single bulbs (on icicles: whole icicles)? */
	public boolean switches() {
		return this == TWINKLE || this == CHASE;
	}

	/** Do icicles drip under it? Not while it moves the brightness itself: the two together hid the pattern. */
	public boolean drips() {
		return this == STEADY || this == RAINBOW;
	}

	/** Twinkle: a bulb dims for one slot of this many ticks, at random. */
	static final int TWINKLE_SLOT = 8;
	/** Rainbow: ticks for one full turn of the hue wheel. */
	static final float RAINBOW_PERIOD = 120f;
	/** Fade in/out: ticks for one breath. */
	static final float FADE_PERIOD = 60f;
	/** Chase: ticks per step, and one bulb in this many is bright. */
	static final int CHASE_STEP = 4, CHASE_GROUP = 3;
	static final float DIM = 0.18f;

	/** The colour (ARGB; the alpha is how brightly it's lit) of bulb {@code index} with base colour {@code rgb} at time {@code t} (ticks). */
	public int colour(int rgb, long seed, int index, float t) {
		return switch (this) {
			case STEADY -> 0xFF000000 | rgb;
			case TWINKLE -> {
				int phase = Math.floorMod(hash(seed, index, 0), TWINKLE_SLOT);
				long slot = (long) Math.floor((t + phase) / TWINKLE_SLOT);
				yield scale(rgb, Math.floorMod(hash(seed, index, slot), 6) == 0 ? DIM : 1f);
			}
			case RAINBOW -> {
				float h = (index * 0.07f + t / RAINBOW_PERIOD) % 1f;
				yield hsv(h < 0 ? h + 1 : h, 0.85f, 1f);
			}
			case FADE -> scale(rgb, 0.12f + 0.88f * (0.5f - 0.5f * (float) Math.cos(t * 2 * Math.PI / FADE_PERIOD)));
			case CHASE -> {
				long step = (long) Math.floor(t / CHASE_STEP);
				yield scale(rgb, Math.floorMod(index - step, CHASE_GROUP) == 0 ? 1f : DIM);
			}
		};
	}

	/**
	 * A colour lit at brightness {@code b} (0..1): it keeps its colour and goes down to the
	 * unlit glass bulb, a deeper shade (owner, 2026-12-24: lights shouldn't go black when they're off).
	 */
	public static int scale(int rgb, float b) {
		return Math.round(255 * b) << 24 | (rgb & 0xFFFFFF);
	}

	static int hsv(float h, float s, float v) {
		float c = v * s, hp = h * 6f, x = c * (1 - Math.abs(hp % 2 - 1)), m = v - c;
		float r, g, b;
		switch ((int) hp) {
			case 0 -> { r = c; g = x; b = 0; }
			case 1 -> { r = x; g = c; b = 0; }
			case 2 -> { r = 0; g = c; b = x; }
			case 3 -> { r = 0; g = x; b = c; }
			case 4 -> { r = x; g = 0; b = c; }
			default -> { r = c; g = 0; b = x; }
		}
		return 0xFF000000 | Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
	}

	/** A cheap integer hash (no Random, no allocation). */
	public static int hash(long a, long b, long c) {
		long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (int) (h ^ (h >>> 32)) & 0x7FFFFFFF;
	}
}
