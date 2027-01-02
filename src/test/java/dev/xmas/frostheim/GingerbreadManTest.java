package dev.xmas.frostheim;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GingerbreadManTest {
	@Test
	void anArmGoesThenALeg() {
		assertEquals(0, GingerbreadMan.lost(24, 24));
		assertEquals(0, GingerbreadMan.lost(16.5F, 24));
		assertEquals(1, GingerbreadMan.lost(16, 24));
		assertEquals(1, GingerbreadMan.lost(8.5F, 24));
		assertEquals(2, GingerbreadMan.lost(8, 24));
	}
}
