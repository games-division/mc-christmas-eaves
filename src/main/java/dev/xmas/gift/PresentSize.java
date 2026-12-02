// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

/** Present sizes: the model (half-width and height of the box, in pixels, plus the bow) and the slots inside. */
public enum PresentSize {
	SMALL("small_present", 9, 4, 7, 2),
	MEDIUM("medium_present", 18, 5, 10, 2),
	LARGE("large_present", 27, 7, 13, 3);

	public final String blockName;
	public final int slots;
	public final int half;
	public final int height;
	public final int bow;

	PresentSize(String blockName, int slots, int half, int height, int bow) {
		this.blockName = blockName;
		this.slots = slots;
		this.half = half;
		this.height = height;
		this.bow = bow;
	}
}
