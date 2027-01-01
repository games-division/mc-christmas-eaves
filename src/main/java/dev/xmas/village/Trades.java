// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * What each shop, stall, Santa and Mrs Claus have to buy and sell, for emeralds (owner, 2027-01-01). The trades are ordinary
 * trade sets, xmas:village/&lt;whose&gt;/level_&lt;1 to 5&gt;, made by tools/village_trades.py. As the villagers aren't saved with the
 * world, how each is getting on is kept here: only that, not the trades, so a trade that's changed changes in every world.
 */
final class Trades extends SavedData {
	/** They stock up again this often, as villagers do twice a day. */
	static final int RESTOCK = 12_000;
	private static final int TOP = 5;

	/** How often a trade's been used since they last stocked up, and how much it's wanted, which puts the price up. */
	record Count(int uses, int demand) {
		static final Codec<Count> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("uses").forGetter(Count::uses),
				Codec.INT.fieldOf("demand").forGetter(Count::demand)).apply(i, Count::new));
		static final Count NONE = new Count(0, 0);

		/** After stocking up this many times. Nobody's bargains get better for ever by being left alone. */
		Count restocked(int most, long times) {
			int wanted = demand, used = uses;
			for (long n = Math.min(times, 8); n > 0; n--) {
				wanted = Math.max(wanted + used - (most - used), -most);
				used = 0;
			}
			return new Count(used, wanted);
		}
	}

	static final class Stock {
		static final Codec<Stock> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("level").forGetter(s -> s.level), Codec.INT.fieldOf("xp").forGetter(s -> s.xp),
				Codec.LONG.fieldOf("stocked").forGetter(s -> s.stocked), Codec.unboundedMap(Codec.STRING, Count.CODEC).fieldOf("counts").forGetter(s -> s.counts)).apply(i, Stock::new));
		private final Map<String, Count> counts;
		private int level, xp;
		private long stocked;
		/** Made when first asked for, with the name each is counted by. */
		private final MerchantOffers offers = new MerchantOffers();
		private final List<String> names = new ArrayList<>();
		private int made;

		Stock(int level, int xp, long stocked, Map<String, Count> counts) {
			this.level = Math.clamp(level, 1, TOP);
			this.xp = xp;
			this.stocked = stocked;
			this.counts = new HashMap<>(counts);
		}

		int level() {
			return level;
		}

		int xp() {
			return xp;
		}

		MerchantOffers offers() {
			return offers;
		}

		/** Learns from it. True if they've gone up a level, and have more to sell. */
		boolean learn(int more) {
			xp += more;
			int was = level;
			while (level < TOP && xp >= VillagerData.getMaxXpPerLevel(level)) level++;
			return level > was;
		}

		boolean sold(MerchantOffer offer) {
			for (int i = 0; i < names.size(); i++) if (offers.get(i) == offer) counts.put(names.get(i), new Count(offer.getUses(), offer.getDemand()));
			return learn(offer.getXp());
		}

		/** True if that made any difference. */
		boolean restock(long now) {
			long times = (now - stocked) / RESTOCK;
			if (times <= 0) return false;
			for (int i = 0; i < names.size(); i++) counts.put(names.get(i), counts.getOrDefault(names.get(i), Count.NONE).restocked(offers.get(i).getMaxUses(), times));
			stocked += times * RESTOCK;
			offers.clear();
			names.clear();
			made = 0;
			return true;
		}

		private void fill(ServerLevel in, String whose, Entity by) {
			while (made < level) {
				TradeSet set = in.registryAccess().lookupOrThrow(Registries.TRADE_SET).getOptional(ResourceKey.create(Registries.TRADE_SET, Xmas.id("village/" + whose + "/level_" + ++made))).orElse(null);
				if (set == null) continue;
				LootContext context = new LootContext.Builder(new LootParams.Builder(in).withParameter(LootContextParams.ORIGIN, by.position()).withParameter(LootContextParams.THIS_ENTITY, by)
						.withParameter(LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED, Unit.INSTANCE).create(LootContextParamSets.VILLAGER_TRADE)).create(set.randomSequence());
				int left = set.calculateNumberOfTrades(context), number = 0;
				for (Holder<VillagerTrade> trade : set.trades()) {
					String name = trade.unwrapKey().map(k -> k.identifier().toString()).orElse(made + "/" + number);
					number++;
					MerchantOffer o = left > 0 ? trade.value().getOffer(context) : null;
					if (o == null) continue;
					left--;
					Count c = counts.getOrDefault(name, Count.NONE);
					offers.add(new MerchantOffer(o.getItemCostA(), o.getItemCostB(), o.getResult(), Math.min(c.uses, o.getMaxUses()), o.getMaxUses(), o.getXp(), o.getPriceMultiplier(), c.demand));
					names.add(name);
				}
			}
		}
	}

	static final Codec<Trades> CODEC = Codec.unboundedMap(Codec.STRING, Stock.CODEC).xmap(Trades::new, t -> t.stocks);
	static final SavedDataType<Trades> TYPE = new SavedDataType<>(Xmas.id("village_trades"), Trades::new, CODEC, null);

	private final Map<String, Stock> stocks;

	Trades() {
		this(Map.of());
	}

	private Trades(Map<String, Stock> stocks) {
		this.stocks = new HashMap<>(stocks);
	}

	static Trades of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Whose stock it is in which village, stocked up if it's time. Two who work in one shop sell from the same shelves. */
	Stock stock(ServerLevel level, int village, String whose, Townsperson by) {
		Stock s = stocks.computeIfAbsent(village + "/" + whose, k -> new Stock(1, 0, level.getGameTime(), Map.of()));
		s.fill(level, whose, by);
		// Not while somebody's choosing.
		if (by.getTradingPlayer() == null && s.restock(level.getGameTime())) {
			s.fill(level, whose, by);
			setDirty();
		}
		return s;
	}
}
