// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.inflatable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xmas.Xmas;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * What an inflatable lawn ornament looks like (owner, 2026-12-24).
 *
 * @param shape a mob's entity type, or one of {@link #SANTA}, {@link #REINDEER} and {@link #SLEIGH}
 * @param look  the few bits of the mob's data that change how it's drawn: its variant, colour, whether it's a baby
 * @param size  index into {@link #SIZES}
 * @param glow  lit from inside
 */
public record Inflatable(Identifier shape, CompoundTag look, int size, boolean glow) {
	public static final Identifier SANTA = Xmas.id("santa"), REINDEER = Xmas.id("reindeer"), SLEIGH = Xmas.id("sleigh");
	/** Blocks along its longest side: from table-top scenes to one that towers over the lawn. */
	private static final float[] SIZES = {0.5F, 1, 2, 4};
	public static final int MEDIUM = 2;

	/** Which player a mannequin is, for an inflatable of a player. */
	private static final String PROFILE = "profile";
	private static final Identifier PLAYER = Identifier.withDefaultNamespace("mannequin");

	/** Everything that changes how a mob is drawn. The rest (its owner, trades, what it carries...) stays with the mob. */
	private static final Set<String> LOOKS = Set.of("variant", "Variant", "Color", "Sheared", "sheared", "IsBaby", "VillagerData", "Size",
			"Type", "type", "RabbitType", "CollarColor", "MainGene", "HiddenGene", "HasLeftHorn", "HasRightHorn", "IsScreamingGoat",
			"powered", "Pumpkin", "PuffState", "weather_state", "woman", PROFILE);
	private static final int BABY_AGE = -24000;

	public static final Codec<Inflatable> CODEC = RecordCodecBuilder.create(i -> i.group(
			Identifier.CODEC.fieldOf("shape").forGetter(Inflatable::shape),
			CompoundTag.CODEC.optionalFieldOf("look", new CompoundTag()).forGetter(Inflatable::look),
			Codec.intRange(0, SIZES.length - 1).optionalFieldOf("size", MEDIUM).forGetter(Inflatable::size),
			Codec.BOOL.optionalFieldOf("glow", true).forGetter(Inflatable::glow)).apply(i, Inflatable::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, Inflatable> STREAM_CODEC =
			ByteBufCodecs.fromCodecWithRegistries(CODEC);

	public static Inflatable of(Identifier shape) {
		return new Inflatable(shape, new CompoundTag(), MEDIUM, true);
	}

	/** The likeness of a player, whose skin is looked up by whoever sees it. */
	public static Inflatable of(ResolvableProfile player) {
		CompoundTag look = new CompoundTag();
		look.store(PROFILE, ResolvableProfile.CODEC, player);
		return new Inflatable(PLAYER, look, MEDIUM, true);
	}

	/** The player it's of, if it's of one. */
	public Optional<ResolvableProfile> player() {
		return shape.equals(PLAYER) ? look.read(PROFILE, ResolvableProfile.CODEC) : Optional.empty();
	}

	/** The likeness of {@code mob}: any mob, a mannequin, or a player as they look now. */
	public static Inflatable of(LivingEntity mob) {
		if (mob instanceof Player player) {
			return of(ResolvableProfile.createResolved(player.getGameProfile()));
		}
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
		mob.saveWithoutId(out);
		return new Inflatable(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()), look(out.buildResult()), MEDIUM, true);
	}

	static CompoundTag look(CompoundTag all) {
		CompoundTag look = new CompoundTag();
		for (String key : all.keySet()) {
			if (LOOKS.contains(key)) {
				look.put(key, all.get(key).copy());
			}
		}
		if (all.getIntOr("Age", 0) < 0) { // the exact age would stop two of them stacking
			look.putInt("Age", BABY_AGE);
		}
		return look;
	}

	public float blocks() {
		return SIZES[size];
	}

	public Inflatable nextSize() {
		return new Inflatable(shape, look, (size + 1) % SIZES.length, glow);
	}

	public Inflatable withGlow(boolean on) {
		return new Inflatable(shape, look, size, on);
	}

	/** Half its width and its height in blocks, near enough for being shot at; only clients know the exact shape. */
	EntityDimensions room() {
		EntityDimensions life = shape.equals(SANTA) ? EntityDimensions.fixed(1.1F, 2.6F) : shape.equals(REINDEER) ? EntityDimensions.fixed(1.4F, 2.25F)
				: shape.equals(SLEIGH) ? EntityDimensions.fixed(2.4F, 2)
				: BuiltInRegistries.ENTITY_TYPE.getOptional(shape).map(t -> t.getDimensions()).orElse(EntityDimensions.fixed(1, 1));
		float scale = blocks() / Math.max(life.width(), life.height());
		return EntityDimensions.fixed(life.width() * scale, life.height() * scale); // not life.scale: some mobs' sizes refuse it
	}

	public boolean isMob() {
		return !shape.equals(SANTA) && !shape.equals(REINDEER) && !shape.equals(SLEIGH);
	}

	/** "Creeper", "Santa". */
	public Component shapeName() {
		Optional<String> player = player().flatMap(ResolvableProfile::name);
		if (player.isPresent()) {
			return Component.literal(player.get());
		}
		return isMob() ? BuiltInRegistries.ENTITY_TYPE.getOptional(shape).map(t -> t.getDescription()).orElse(Component.literal(shape.getPath()))
				: Component.translatable("inflatable." + shape.getNamespace() + "." + shape.getPath());
	}

	public Component sizeName() {
		return Component.translatable("inflatable.xmas.size." + Mth.clamp(size, 0, SIZES.length - 1));
	}
}
