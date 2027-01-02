// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TradesTest {
	@BeforeAll
	static void start() {
		dev.xmas.registry.CandyCaneTest.start();
	}

	private static JsonObject read(String path) throws Exception {
		InputStream in = TradesTest.class.getResourceAsStream("/data/xmas/" + path + ".json");
		assertNotNull(in, path);
		try (InputStreamReader r = new InputStreamReader(in)) {
			return JsonParser.parseReader(r).getAsJsonObject();
		}
	}

	/** The item and how many, which must exist and fit in one slot. */
	private static int count(JsonObject stack, String where) {
		Identifier id = Identifier.parse(stack.get("id").getAsString());
		assertTrue(BuiltInRegistries.ITEM.containsKey(id), where + ": there's no " + id);
		int n = stack.has("count") ? stack.get("count").getAsInt() : 1;
		assertTrue(n <= new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getMaxStackSize(), where + ": too many " + id + " for a slot");
		return n;
	}

	/** Everybody who sells has all five levels, and something to earn a first emerald with; and nothing can be bought from one to sell to another at a profit. */
	@Test
	void everyShopHasItsStock() throws Exception {
		Set<String> shops = new HashSet<>();
		for (Townsfolk.Resident r : Townsfolk.all()) if (!r.trades().isEmpty()) shops.add(r.trades());
		assertEquals(40, shops.size());
		for (String look : Hamlets.ELVES.looks) for (Townsfolk.Resident r : Townsfolk.all(look)) if (!r.trades().isEmpty()) shops.add(r.trades());
		assertEquals(42, shops.size(), "the small villages have a store and a pathfinder");
		assertTrue(shops.contains("santa") && shops.contains("mrs_claus"));
		Map<String, Double> cheapest = new HashMap<>(), most = new HashMap<>();
		for (String shop : shops) {
			boolean buys = false;
			for (int level = 1; level <= 5; level++) {
				JsonObject set = read("trade_set/village/" + shop + "/level_" + level);
				assertFalse(set.getAsJsonArray("trades").isEmpty());
				for (JsonElement e : set.getAsJsonArray("trades")) {
					String name = e.getAsString().substring("xmas:".length());
					JsonObject t = read("villager_trade/" + name), wants = t.getAsJsonObject("wants"), gives = t.getAsJsonObject("gives");
					double in = count(wants, name), out = count(gives, name);
					if (gives.get("id").getAsString().equals("minecraft:emerald")) {
						most.merge(wants.get("id").getAsString(), out / in, Math::max);
						buys |= level == 1;
					} else {
						assertEquals("minecraft:emerald", wants.get("id").getAsString(), name);
						cheapest.merge(gives.get("id").getAsString(), in / out, Math::min);
					}
				}
			}
			assertTrue(buys, shop + " has no way to earn a first emerald");
		}
		most.forEach((item, paid) -> assertTrue(cheapest.getOrDefault(item, 99.0) > paid, item + " can be sold for more than it costs"));
	}

	@Test
	void levelsAndRestocking() {
		Trades.Stock s = new Trades.Stock(1, 0, 0, Map.of("a", new Trades.Count(3, 2)));
		assertFalse(s.learn(9));
		assertTrue(s.learn(1));
		assertEquals(2, s.level());
		assertTrue(s.learn(1000));
		assertEquals(5, s.level());
		assertFalse(s.learn(1000));
		assertFalse(s.restock(Trades.RESTOCK - 1));
		assertTrue(s.restock(Trades.RESTOCK));
		assertFalse(s.restock(Trades.RESTOCK + 1));
		assertEquals(new Trades.Count(0, 12), new Trades.Count(12, 0).restocked(12, 1), "sold out, so it costs more");
		assertEquals(new Trades.Count(0, 0), new Trades.Count(12, 0).restocked(12, 2), "nobody came, so it doesn't");
		assertEquals(new Trades.Count(0, -12), new Trades.Count(0, 0).restocked(12, 900));
		Trades.Stock again = Trades.Stock.CODEC.parse(NbtOps.INSTANCE, Trades.Stock.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow()).getOrThrow();
		assertEquals(5, again.level());
		assertEquals(s.xp(), again.xp());
	}
}
