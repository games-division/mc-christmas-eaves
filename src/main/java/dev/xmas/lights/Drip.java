// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * The drip on icicle lights: now and then a drop of light runs down each icicle, from the top of its whole strip to
 * the drop's end. Each bulb flashes to full brightness the moment the drop reaches it, then fades out over the next
 * few bulbs' worth of travel, so a fading trail follows the bright head down, like water running down. Between drips
 * the bulbs sit dim. Each drop has its own period, phase and random gaps, seeded from where it hangs, so neighbours
 * never move in step. Pure: a function of (drop seed, distance from the strip top, drop length, time).
 */
public final class Drip {
	private Drip() {}

	/** How fast the drop runs down, in pixels per tick (one block in 0.8 s; a bulb every 4 px, so 0.16 s per bulb). */
	public static final float SPEED = 1.0f;
	/** How far the drop travels while a bulb fades from full back to dim, in pixels (about 4 bulbs). */
	public static final float TAIL = 16f;
	/** Brightness of the bulbs between drips (the head is 1): a soft glow, so lit icicles don't look switched off. */
	public static final float BASE = 0.35f;
	/** Each drop's own pause between drips: GAP_MIN + 0..GAP_RANGE ticks; every drip then starts a further 0..gap late. */
	public static final int GAP_MIN = 30, GAP_RANGE = 70;

	/** The seed for one drop: where its strip's top cell is, which side it hangs on, and which of the 4 drops it is. */
	public static long seed(int x, int topY, int z, int face, int drop) {
		return Pattern.hash(x * 31L + z, topY, face * 4L + drop + 0xD71BL);
	}

	/**
	 * Brightness (BASE..1) of a bulb {@code d} pixels below the strip top, on a drop {@code length} pixels long, at time
	 * {@code t} ticks: full as the head reaches it, then fading (fast at first, like a glow cooling) as the head moves on.
	 */
	public static float level(long seed, float d, float length, float t) {
		float travel = (length + TAIL) / SPEED;
		int gap = GAP_MIN + Pattern.hash(seed, 1, 0) % GAP_RANGE;
		float period = travel + gap;
		float tt = t + Pattern.hash(seed, 2, 0) % 4096;
		long cycle = (long) Math.floor(tt / period);
		float within = tt - cycle * period;
		float start = Pattern.hash(seed, 3, cycle) % gap;
		float behind = (within - start) * SPEED - d; // how far the head has gone past this bulb
		if (behind < 0 || behind > TAIL) {
			return BASE;
		}
		float f = 1 - behind / TAIL;
		return BASE + (1 - BASE) * f * f;
	}
}
