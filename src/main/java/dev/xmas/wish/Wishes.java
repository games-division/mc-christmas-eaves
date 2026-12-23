// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.wish;

import dev.xmas.Xmas;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/** Which items a line on a Christmas list means, and which of them Santa can bring. */
public final class Wishes {
	private Wishes() {}

	/** Items nobody could get in survival, or that mean nothing without more detail (a plain potion). */
	public static final TagKey<Item> NOT_FROM_SANTA = TagKey.create(Registries.ITEM, Xmas.id("not_from_santa"));
	private static final TagKey<Enchantment> BOOK_ENCHANTMENTS = TagKey.create(Registries.ENCHANTMENT, Xmas.id("santa_enchantments"));

	/** Every item by its name in the current language, and by its id ("silence armor trim" and "music disc cat" work too). */
	public static Map<String, List<Identifier>> names() {
		Map<String, List<Identifier>> names = new HashMap<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (item == Items.AIR) {
				continue;
			}
			Identifier id = BuiltInRegistries.ITEM.getKey(item);
			String byId = WishText.tidy(id.getPath());
			for (String name : new HashSet<>(List.of(WishText.tidy(Component.translatable(item.getDescriptionId()).getString()), byId,
					byId.replace(" smithing template", "")))) {
				List<Identifier> same = names.computeIfAbsent(name, n -> new ArrayList<>());
				if (same.size() < ChristmasList.MAX_MATCHES) {
					same.add(id);
				}
			}
		}
		return names;
	}

	public static boolean canBring(Identifier id) {
		return BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != Items.AIR && !(i instanceof SpawnEggItem)
				&& !i.builtInRegistryHolder().is(NOT_FROM_SANTA)).isPresent();
	}

	/** One thing at random from a list: first a line, then one of the items it names. Empty if there's nothing he can bring. */
	public static Optional<ItemStack> pick(List<List<Identifier>> wishes, Level level, RandomSource random) {
		RegistryAccess registries = level.registryAccess();
		List<List<Identifier>> good = wishes.stream().map(line -> line.stream().filter(Wishes::canBring)
				.filter(id -> BuiltInRegistries.ITEM.getValue(id).isEnabled(level.enabledFeatures())).toList()).filter(l -> !l.isEmpty()).toList();
		if (good.isEmpty()) {
			return Optional.empty();
		}
		List<Identifier> line = good.get(random.nextInt(good.size()));
		Item item = BuiltInRegistries.ITEM.getValue(line.get(random.nextInt(line.size())));
		if (item == Items.ENCHANTED_BOOK) { // blank ones are no use
			return Optional.of(EnchantmentHelper.enchantItem(random, new ItemStack(Items.BOOK), 30, registries,
					registries.lookupOrThrow(Registries.ENCHANTMENT).get(BOOK_ENCHANTMENTS)));
		}
		return Optional.of(new ItemStack(item));
	}
}
