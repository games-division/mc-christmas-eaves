// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * The town's lights, one set for the whole server: which controllers have joined, whether they're on, and when they're
 * next to be switched on (the server clock's local time).
 */
public final class TownLightsData extends SavedData {
	public static final Codec<TownLightsData> CODEC = RecordCodecBuilder.create(i -> i.group(
			GlobalPos.CODEC.listOf().optionalFieldOf("controllers", List.of()).forGetter(d -> List.copyOf(d.controllers)),
			Codec.BOOL.optionalFieldOf("on", false).forGetter(d -> d.on),
			Codec.LONG.optionalFieldOf("since", 0L).forGetter(d -> d.since),
			GlobalPos.CODEC.optionalFieldOf("switch").forGetter(d -> Optional.ofNullable(d.switchPos)),
			Codec.LONG.optionalFieldOf("at").forGetter(d -> Optional.ofNullable(d.at).map(TownLightsData::seconds))
	).apply(i, TownLightsData::new));

	public static final SavedDataType<TownLightsData> TYPE =
			new SavedDataType<>(Xmas.id("town_lights"), TownLightsData::new, CODEC, null);

	private final Set<GlobalPos> controllers = new HashSet<>();
	private boolean on;
	/** Overworld game time of the last switch-on. */
	private long since;
	/** The switch that was used: the light spreads from it. */
	private @Nullable GlobalPos switchPos;
	private @Nullable LocalDateTime at;

	public TownLightsData() {}

	private TownLightsData(List<GlobalPos> controllers, boolean on, long since, Optional<GlobalPos> switchPos, Optional<Long> at) {
		this.controllers.addAll(controllers);
		this.on = on;
		this.since = since;
		this.switchPos = switchPos.orElse(null);
		this.at = at.map(TownLightsData::time).orElse(null);
	}

	public static TownLightsData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Local times travel and are saved as if they were UTC: nobody's time zone matters but the server's. */
	public static long seconds(LocalDateTime t) {
		return t.toEpochSecond(ZoneOffset.UTC);
	}

	public static LocalDateTime time(long seconds) {
		return LocalDateTime.ofEpochSecond(seconds, 0, ZoneOffset.UTC);
	}

	public int size() {
		return controllers.size();
	}

	public boolean has(GlobalPos controller) {
		return controllers.contains(controller);
	}

	/** Joins, or leaves if it had joined. Returns whether it's in now. */
	public boolean toggle(GlobalPos controller) {
		setDirty();
		return controllers.add(controller) || !controllers.remove(controller);
	}

	public void remove(GlobalPos controller) {
		if (controllers.remove(controller)) {
			setDirty();
		}
	}

	public boolean on() {
		return on;
	}

	public void setOn(boolean on, long gameTime) {
		this.on = on;
		this.since = gameTime;
		setDirty();
	}

	public @Nullable LocalDateTime at() {
		return at;
	}

	public @Nullable GlobalPos switchPos() {
		return switchPos;
	}

	public void schedule(@Nullable LocalDateTime at, @Nullable GlobalPos switchPos) {
		this.at = at;
		if (switchPos != null) {
			this.switchPos = switchPos;
		}
		setDirty();
	}

	/** Whether the town switch has this controller's lights on at {@code gameTime}. */
	public boolean lights(GlobalPos controller, long gameTime) {
		if (!on || !controllers.contains(controller)) {
			return false;
		}
		long gone = gameTime - since;
		if (gone < 0 || gone >= SwitchOnTimes.MAX_SPREAD || switchPos == null || !switchPos.dimension().equals(controller.dimension())) {
			return true;
		}
		return gone >= SwitchOnTimes.spread(Math.sqrt(switchPos.pos().distSqr(controller.pos())));
	}
}
