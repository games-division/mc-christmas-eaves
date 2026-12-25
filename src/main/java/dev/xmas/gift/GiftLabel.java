// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.gift;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Who a present (or stocking) is for, in the {@code xmas:gift_label} item component and the block entity.
 *
 * @param toName    the recipient's name as written on the name tag (or, once known, as the server spells it)
 * @param toId      the recipient's UUID, when the server could resolve it
 * @param fromName  who labelled it ("" if nobody, e.g. Santa leaves it blank and the text says Santa)
 * @param fromId    the giver's UUID
 * @param unlockDay the epoch day it may be opened from: the day the giver chose if {@code dated}, else the first
 *                  Christmas after it was labelled ({@link XmasDate#isLocked}); 0 = any time
 * @param opened    the recipient has opened it: it's theirs now (stockings are always "opened")
 * @param dated     the giver chose the day (a birthday), so it's locked until then whatever the season
 */
public record GiftLabel(String toName, Optional<UUID> toId, String fromName, Optional<UUID> fromId, long unlockDay,
		boolean opened, boolean dated) {
	public static final Codec<GiftLabel> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("to").forGetter(GiftLabel::toName),
			UUIDUtil.CODEC.optionalFieldOf("to_id").forGetter(GiftLabel::toId),
			Codec.STRING.optionalFieldOf("from", "").forGetter(GiftLabel::fromName),
			UUIDUtil.CODEC.optionalFieldOf("from_id").forGetter(GiftLabel::fromId),
			Codec.LONG.optionalFieldOf("unlock_day", 0L).forGetter(GiftLabel::unlockDay),
			Codec.BOOL.optionalFieldOf("opened", false).forGetter(GiftLabel::opened),
			Codec.BOOL.optionalFieldOf("dated", false).forGetter(GiftLabel::dated)
	).apply(i, GiftLabel::new));

	public static final StreamCodec<ByteBuf, GiftLabel> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, GiftLabel::toName,
			ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), GiftLabel::toId,
			ByteBufCodecs.STRING_UTF8, GiftLabel::fromName,
			ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), GiftLabel::fromId,
			ByteBufCodecs.VAR_LONG, GiftLabel::unlockDay,
			ByteBufCodecs.BOOL, GiftLabel::opened,
			ByteBufCodecs.BOOL, GiftLabel::dated,
			GiftLabel::new);

	public GiftLabel withRecipientId(UUID id, String name) {
		return new GiftLabel(name, Optional.of(id), fromName, fromId, unlockDay, opened, dated);
	}

	public GiftLabel asOpened() {
		return new GiftLabel(toName, toId, fromName, fromId, unlockDay, true, dated);
	}
}
