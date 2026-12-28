// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xmas.Xmas;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class VersionCheckTest {
	private static final Identifier OTHER = Xmas.id("santa_flight");

	@Test
	void theSameVersionGetsIn() {
		assertTrue(VersionCheck.refusal("0.27.1", List.of(OTHER, VersionCheck.channel("0.27.1"))).isEmpty());
	}

	@Test
	void anotherVersionIsToldBoth() {
		String why = VersionCheck.refusal("0.28.0", List.of(OTHER, VersionCheck.channel("0.27.1"))).orElseThrow();
		assertTrue(why.contains("needs Christmas Eaves 0.28.0"), why);
		assertTrue(why.contains("You have version 0.27.1"), why);
		assertTrue(why.contains("xmas-0.28.0.jar"), why);
	}

	/** 0.27.0 and before don't say what they are. */
	@Test
	void copiesFromBeforeTheCheckAreTurnedAway() {
		assertTrue(VersionCheck.refusal("0.27.1", List.of(OTHER)).orElseThrow().contains("an older version"));
		assertTrue(VersionCheck.refusal("0.27.1", List.of()).isPresent());
	}

	@Test
	void versionsWithAGameVersionMakeAValidChannel() {
		assertEquals("version/1.0.0_26.4", VersionCheck.channel("1.0.0+26.4").getPath());
		assertTrue(VersionCheck.refusal("1.0.0+26.4", List.of(VersionCheck.channel("1.0.0+26.4"))).isEmpty());
	}
}
