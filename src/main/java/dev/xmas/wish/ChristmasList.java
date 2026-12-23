// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * What's written on a Christmas list (the {@code xmas:christmas_list} item component), and by whom.
 *
 * @param author the player whose list it is; empty until it's first written on
 */
public record ChristmasList(String authorName, Optional<UUID> author, List<Line> lines) {
	public static final int MAX_LINES = 10, MAX_LENGTH = 50, MAX_MATCHES = 64;
	public static final ChristmasList BLANK = new ChristmasList("", Optional.empty(), List.of());

	/** One line as typed, and the items that go by that name (several share "Music Disc"; none if it's misspelt). */
	public record Line(String text, List<Identifier> items) {
		public static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("text").forGetter(Line::text),
				Identifier.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Line::items)
		).apply(i, Line::new));
		public static final StreamCodec<ByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(MAX_LENGTH), Line::text,
				Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MATCHES)), Line::items,
				Line::new);
	}

	public static final StreamCodec<ByteBuf, List<Line>> LINES_CODEC = Line.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINES));

	public static final Codec<ChristmasList> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("author_name", "").forGetter(ChristmasList::authorName),
			UUIDUtil.CODEC.optionalFieldOf("author").forGetter(ChristmasList::author),
			Line.CODEC.listOf().optionalFieldOf("lines", List.of()).forGetter(ChristmasList::lines)
	).apply(i, ChristmasList::new));

	public static final StreamCodec<ByteBuf, ChristmasList> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChristmasList::authorName,
			ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), ChristmasList::author,
			LINES_CODEC, ChristmasList::lines,
			ChristmasList::new);

	public boolean canEdit(UUID player) {
		return author.isEmpty() || author.get().equals(player);
	}

	/** How many lines name an item. */
	public long wishes() {
		return lines.stream().filter(l -> !l.items().isEmpty()).count();
	}
}
