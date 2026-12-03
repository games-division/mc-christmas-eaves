// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.lights;

/**
 * The drip on icicle lights: now and then a bright pulse runs down each icicle drop, from the top of its whole strip
 * to the drop's end, with a short fading tail, like water running down. Between drips the drop's bulbs sit dimmer.
 * Each drop has its own period, phase and random gaps, seeded from where it hangs, so neighbours never move in step.
 * Pure: a function of (drop seed, distance from the strip top, drop length, time), worked out on the client.
 */
public final class Drip {
	private Drip() {}

	/** How fast the pulse runs down, in pixels per tick (one block in 0.64 s). */
	public static final float SPEED = 1.25f;
	/** Length of the fading tail behind the pulse, in pixels (about 2.5 bulbs). */
	public static final float TAIL = 10f;
	/** The pulse's soft leading edge, in pixels. */
	public static final float LEAD = 1.5f;
	/** Brightness of a drop's bulbs between drips (the pulse is 1). */
	public static final float BASE = 0.3f;
	/** Each drop's own pause between drips: GAP_MIN + 0..GAP_RANGE ticks; every drip then starts a further 0..gap late. */
	public static final int GAP_MIN = 30, GAP_RANGE = 60;

	/** The seed for one drop: where its strip's top cell is, which side it hangs on, and which of the 4 drops it is. */
	public static long seed(int x, int topY, int z, int face, int drop) {
		return Pattern.hash(x * 31L + z, topY, face * 4L + drop + 0xD71BL);
	}

	/**
	 * Brightness (BASE..1) of a bulb {@code d} pixels below the strip top, on a drop {@code length} pixels long, at time
	 * {@code t} ticks.
	 */
	public static float level(long seed, float d, float length, float t) {
		float travel = (length + TAIL) / SPEED;
		int gap = GAP_MIN + Pattern.hash(seed, 1, 0) % GAP_RANGE;
		float period = travel + gap;
		float tt = t + Pattern.hash(seed, 2, 0) % 4096;
		long cycle = (long) Math.floor(tt / period);
		float within = tt - cycle * period;
		float start = Pattern.hash(seed, 3, cycle) % gap;
		float behind = (within - start) * SPEED - d;
		if (behind < -LEAD || behind > TAIL) {
			return BASE;
		}
		float up = behind < 0 ? 1 + behind / LEAD : 1 - behind / TAIL;
		return BASE + (1 - BASE) * up;
	}
}
