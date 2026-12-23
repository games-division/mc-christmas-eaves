// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.santa;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Server-wide saved data for Santa ({@code world/data/xmas/santa.dat}): the {@link SantaLedger} plus the unclaimed
 * gifts (each a wrapped present item). Every change calls {@link #setDirty()}.
 */
public final class SantaData extends SavedData {
	/** An unclaimed gift: a wrapped present for {@code player}, from {@code year}'s Christmas. */
	public record Pending(UUID player, int year, ItemStack gift) {
		static final Codec<Pending> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("player").forGetter(Pending::player),
				Codec.INT.fieldOf("year").forGetter(Pending::year),
				ItemStack.CODEC.fieldOf("gift").forGetter(Pending::gift)
		).apply(i, Pending::new));
	}

	private record YearRecord(int year, Set<UUID> seen, Set<UUID> generated, Set<UUID> claimed, Set<UUID> stockings) {
		static final Codec<YearRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("year").forGetter(YearRecord::year),
				UUIDUtil.CODEC_LINKED_SET.optionalFieldOf("seen", Set.of()).forGetter(YearRecord::seen),
				UUIDUtil.CODEC_LINKED_SET.optionalFieldOf("generated", Set.of()).forGetter(YearRecord::generated),
				UUIDUtil.CODEC_LINKED_SET.optionalFieldOf("claimed", Set.of()).forGetter(YearRecord::claimed),
				UUIDUtil.CODEC_LINKED_SET.optionalFieldOf("stockings", Set.of()).forGetter(YearRecord::stockings)
		).apply(i, YearRecord::new));
	}

	public static final Codec<SantaData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("last_seen", Map.of())
					.forGetter(d -> d.ledger.lastSeen()),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).optionalFieldOf("names", Map.of())
					.forGetter(d -> d.ledger.names()),
			YearRecord.CODEC.listOf().optionalFieldOf("years", List.of()).forGetter(SantaData::yearRecords),
			Pending.CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(d -> d.pending),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Identifier.CODEC.listOf().listOf()).optionalFieldOf("wishes", Map.of())
					.forGetter(d -> d.wishes)
	).apply(i, SantaData::new));

	public static final SavedDataType<SantaData> TYPE = new SavedDataType<>(Xmas.id("santa"), SantaData::new, CODEC, null);

	private final SantaLedger ledger = new SantaLedger();
	private final List<Pending> pending = new ArrayList<>();

	/** Each player's latest posted Christmas list: for every line that names something, the items it could mean. */
	private final Map<UUID, List<List<Identifier>>> wishes = new HashMap<>();

	public SantaData() {}

	private SantaData(Map<UUID, Long> lastSeen, Map<UUID, String> names, List<YearRecord> years, List<Pending> pending,
			Map<UUID, List<List<Identifier>>> wishes) {
		ledger.lastSeen().putAll(lastSeen);
		ledger.names().putAll(names);
		for (YearRecord r : years) {
			SantaLedger.Year y = ledger.year(r.year());
			y.seen().addAll(r.seen());
			y.generated().addAll(r.generated());
			y.claimed().addAll(r.claimed());
			y.stockings().addAll(r.stockings());
		}
		this.pending.addAll(pending);
		this.wishes.putAll(wishes);
	}

	private List<YearRecord> yearRecords() {
		return ledger.years().entrySet().stream().map(e -> new YearRecord(e.getKey(),
				new LinkedHashSet<>(e.getValue().seen()), new LinkedHashSet<>(e.getValue().generated()),
				new LinkedHashSet<>(e.getValue().claimed()), new LinkedHashSet<>(e.getValue().stockings()))).toList();
	}

	public static SantaData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Read it freely; call {@link #setDirty()} after changing it. */
	public SantaLedger ledger() {
		return ledger;
	}

	public List<Pending> pending() {
		return pending;
	}

	public List<Pending> pendingFor(UUID player) {
		return pending.stream().filter(p -> p.player().equals(player)).toList();
	}

	public void addPending(Pending p) {
		pending.add(p);
		setDirty();
	}

	public List<List<Identifier>> wishes(UUID player) {
		return wishes.getOrDefault(player, List.of());
	}

	public void setWishes(UUID player, List<List<Identifier>> list) {
		if (list.isEmpty()) {
			wishes.remove(player);
		} else {
			wishes.put(player, list);
		}
		setDirty();
	}

	/** The gift has been placed or handed over. */
	public void claimed(Pending p) {
		pending.remove(p);
		ledger.claim(p.player(), p.year());
		setDirty();
	}

	/** Op testing: forget {@code year}'s gifts, unclaimed ones included, and its stockings. */
	public void reset(int year) {
		ledger.reset(year);
		pending.removeIf(p -> p.year() == year);
		setDirty();
	}
}
