// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WishesTest {
	private static Map<String, List<Identifier>> names;

	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
		names = Wishes.names();
	}

	private static List<String> named(String line) {
		return names.getOrDefault(WishText.tidy(line), List.of()).stream().map(Identifier::toString).toList();
	}

	@Test
	void smallTypingDifferencesDontMatter() {
		for (String s : List.of("Diamond Sword", "diamond sword", "  DIAMOND   sword ", "diamond_sword", "minecraft:diamond_sword")) {
			assertEquals(List.of("minecraft:diamond_sword"), named(s), s);
		}
		assertEquals("gray wool", WishText.tidy("Grey Wool"));
		assertEquals("leather horse armor", WishText.tidy("Leather Horse Armour"));
		assertEquals("eye of ender's", WishText.tidy("Eye of Ender\u2019s"));
	}

	@Test
	void misspeltAndHalfWrittenLinesMatchNothing() {
		for (String s : List.of("dimond sword", "diamond swor", "air", "", "a pony")) {
			assertEquals(List.of(), named(s), s);
		}
	}

	@Test
	void itemsWithSharedNamesCanBeAskedForAsAnyOfThemOrExactly() {
		assertTrue(named("music disc").size() > 10);
		assertEquals(List.of("minecraft:music_disc_cat"), named("music disc cat"));
		assertEquals(List.of("minecraft:silence_armor_trim_smithing_template"), named("Silence armour trim"));
	}

	@Test
	void everyLineFitsThePacketLimit() {
		names.forEach((name, ids) -> assertTrue(ids.size() <= ChristmasList.MAX_MATCHES, name));
	}

	@Test
	void onlyTheAuthorCanChangeAList() {
		UUID me = UUID.randomUUID();
		assertTrue(ChristmasList.BLANK.canEdit(me));
		ChristmasList mine = new ChristmasList("Me", Optional.of(me), List.of());
		assertTrue(mine.canEdit(me));
		assertFalse(mine.canEdit(UUID.randomUUID()));
	}

	@Test
	void listsSurviveSaving() {
		ChristmasList list = new ChristmasList("Me", Optional.of(UUID.randomUUID()), List.of(
				new ChristmasList.Line("Elytra", List.of(Identifier.parse("minecraft:elytra"))), new ChristmasList.Line("a pony", List.of())));
		var json = ChristmasList.CODEC.encodeStart(JsonOps.INSTANCE, list).getOrThrow();
		assertEquals(list, ChristmasList.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(1, list.wishes());
	}
}
