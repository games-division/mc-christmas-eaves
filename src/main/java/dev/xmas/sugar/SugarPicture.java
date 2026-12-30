// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.sugar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the front of a sugar block looks like, pixel by pixel: its nine squares, and the squares of the sugar round it so
 * that lines run on from block to block. {@code squares} is 5 by 5, the block's own in the middle; -1 where there's no sugar.
 */
public record SugarPicture(List<Integer> squares) {
	public static final int PIXELS = 16;
	private static final int SIDE = SugarPattern.SIDE, ACROSS = SIDE + 2, NONE = -1;

	/** One flat piece of the picture, in pixels from the top left. */
	public record Patch(int x0, int y0, int x1, int y1, int colour) {}

	/** The sugar beside a block, {@code dx} blocks to the right and {@code dy} down, as seen from its front; null if none. */
	public interface Beside {
		@org.jspecify.annotations.Nullable SugarPattern at(int dx, int dy);
	}

	private static final int REMEMBER = 4096;
	private static final Map<SugarPicture, List<Patch>> PATCHES = new ConcurrentHashMap<>();

	public SugarPicture {
		squares = List.copyOf(squares);
	}

	/** A block by itself, as in the hand. */
	public static SugarPicture alone(SugarPattern pattern) {
		return of(pattern, (dx, dy) -> null);
	}

	public static SugarPicture of(SugarPattern pattern, Beside beside) {
		SugarPattern[] all = new SugarPattern[9];
		for (int n = 0; n < 9; n++) all[n] = n == 4 ? pattern : beside.at(n % 3 - 1, n / 3 - 1);
		List<Integer> squares = new ArrayList<>(ACROSS * ACROSS);
		for (int j = -1; j <= SIDE; j++) {
			for (int i = -1; i <= SIDE; i++) {
				SugarPattern from = all[(Math.floorDiv(j, SIDE) + 1) * 3 + Math.floorDiv(i, SIDE) + 1];
				squares.add(from == null ? NONE : from.cells().get(Math.floorMod(j, SIDE) * SIDE + Math.floorMod(i, SIDE)));
			}
		}
		return new SugarPicture(squares);
	}

	private int at(int i, int j) {
		return i < -1 || j < -1 || i > SIDE || j > SIDE ? NONE : squares.get((j + 1) * ACROSS + i + 1);
	}

	/** How many of the block's own squares are this colour. */
	private int count(int colour) {
		int n = 0;
		for (int s = 0; s < SIDE * SIDE; s++) {
			if (at(s % SIDE, s / SIDE) == colour) n++;
		}
		return n;
	}

	/**
	 * The colour of a pixel. Squares that step diagonally are joined into a clean line: a corner of a square takes the
	 * colour of the two squares it points between, when they match.
	 */
	public int pixel(int x, int y) {
		double fx = (x + 0.5) * SIDE / PIXELS, fy = (y + 0.5) * SIDE / PIXELS;
		int i = (int) fx, j = (int) fy, own = at(i, j);
		double u = fx - i - 0.5, v = fy - j - 0.5;
		if (Math.abs(u) + Math.abs(v) <= 0.5) return own;
		int sx = u > 0 ? 1 : -1, sy = v > 0 ? 1 : -1;
		int a = at(i + sx, j), b = at(i, j + sy);
		// With no sugar beyond, a line that was already going this way carries on to the edge.
		if (a < 0 && b >= 0 && b != own && at(i - sx, j + sy) == own && at(i - sx, j + 2 * sy) == b) a = b;
		if (b < 0 && a >= 0 && a != own && at(i + sx, j - sy) == own && at(i + 2 * sx, j - sy) == a) b = a;
		if (a < 0 || a != b || a == own) return own;
		// Where two lines cross, the rarer colour is the line and the other is behind it.
		return at(i + sx, j + sy) == own && count(own) <= count(a) ? own : a;
	}

	/** The picture in as few rectangles as it takes. */
	public List<Patch> patches() {
		if (PATCHES.size() > REMEMBER) PATCHES.clear();
		return PATCHES.computeIfAbsent(this, SugarPicture::cut);
	}

	private List<Patch> cut() {
		List<Patch> out = new ArrayList<>();
		boolean[] done = new boolean[PIXELS * PIXELS];
		for (int y = 0; y < PIXELS; y++) {
			for (int x = 0; x < PIXELS; x++) {
				if (done[y * PIXELS + x]) continue;
				int colour = pixel(x, y), x1 = x, y1 = y;
				while (x1 < PIXELS && !done[y * PIXELS + x1] && pixel(x1, y) == colour) x1++;
				while (y1 < PIXELS && same(done, x, x1, y1, colour)) y1++;
				for (int py = y; py < y1; py++) {
					for (int px = x; px < x1; px++) done[py * PIXELS + px] = true;
				}
				out.add(new Patch(x, y, x1, y1, colour));
			}
		}
		return List.copyOf(out);
	}

	private boolean same(boolean[] done, int x0, int x1, int y, int colour) {
		for (int x = x0; x < x1; x++) {
			if (done[y * PIXELS + x] || pixel(x, y) != colour) return false;
		}
		return true;
	}
}
