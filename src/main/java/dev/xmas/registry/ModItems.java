// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.registry;

import dev.xmas.Xmas;
import dev.xmas.item.ChristmasTreeItem;
import dev.xmas.tree.ChristmasTree;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.CakeBlock;

/** The Christmas tree item and its data component. */
public final class ModItems {
	private ModItems() {}

	/** The whole tree a Christmas tree item carries (seed, height, max height, which shape positions). */
	public static final DataComponentType<ChristmasTree> CHRISTMAS_TREE_DATA = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("christmas_tree"),
			DataComponentType.<ChristmasTree>builder().persistent(ChristmasTree.CODEC)
					.networkSynchronized(ChristmasTree.STREAM_CODEC).cacheEncoding().build());

	/** Who a present or stocking is for (and who it's from, and whether it's been opened). */
	public static final DataComponentType<dev.xmas.gift.GiftLabel> GIFT_LABEL = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("gift_label"),
			DataComponentType.<dev.xmas.gift.GiftLabel>builder().persistent(dev.xmas.gift.GiftLabel.CODEC)
					.networkSynchronized(dev.xmas.gift.GiftLabel.STREAM_CODEC).cacheEncoding().build());

	/** What's written on a Christmas list. */
	public static final DataComponentType<dev.xmas.wish.ChristmasList> CHRISTMAS_LIST_DATA = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("christmas_list"),
			DataComponentType.<dev.xmas.wish.ChristmasList>builder().persistent(dev.xmas.wish.ChristmasList.CODEC)
					.networkSynchronized(dev.xmas.wish.ChristmasList.STREAM_CODEC).cacheEncoding().build());

	/** What an inflatable is the shape of; none on a blank one. */
	public static final DataComponentType<dev.xmas.inflatable.Inflatable> INFLATABLE_SHAPE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("inflatable"),
			DataComponentType.<dev.xmas.inflatable.Inflatable>builder().persistent(dev.xmas.inflatable.Inflatable.CODEC)
					.networkSynchronized(dev.xmas.inflatable.Inflatable.STREAM_CODEC).cacheEncoding().build());

	private static final ResourceKey<Item> CHRISTMAS_TREE_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("christmas_tree"));
	public static final Item CHRISTMAS_TREE = Registry.register(BuiltInRegistries.ITEM, CHRISTMAS_TREE_KEY,
			new ChristmasTreeItem(new Item.Properties().setId(CHRISTMAS_TREE_KEY).stacksTo(1)));

	/** The light items, one per kind (string kinds first). */
	private static final java.util.Map<dev.xmas.lights.LightKind, Item> LIGHT_ITEMS = new java.util.EnumMap<>(dev.xmas.lights.LightKind.class);
	public static final Item STRING_LIGHTS = light(dev.xmas.lights.LightKind.MULTI);
	public static final Item WARM_WHITE_STRING_LIGHTS = light(dev.xmas.lights.LightKind.WARM_WHITE);
	public static final Item ICICLE_LIGHTS = light(dev.xmas.lights.LightKind.ICICLE);
	public static final Item STAR_LIGHTS = light(dev.xmas.lights.LightKind.STAR);
	public static final Item POWER_CABLE = light(dev.xmas.lights.LightKind.CABLE);

	/** Garlands, then tinsel: each {@link dev.xmas.lights.LightKind#trim} kind (look one up with {@link #lightItem}). */
	static {
		for (boolean garland : new boolean[] {true, false}) {
			for (dev.xmas.lights.LightKind kind : dev.xmas.lights.LightKind.values()) {
				if (kind.trim() && kind.garland() == garland) {
					light(kind);
				}
			}
		}
	}

	private static Item light(dev.xmas.lights.LightKind kind) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(kind.itemName));
		Item item = Registry.register(BuiltInRegistries.ITEM, key,
				new dev.xmas.item.LightItem(kind, new Item.Properties().setId(key)));
		LIGHT_ITEMS.put(kind, item);
		ModBlocks.TAB_ITEMS.add(item);
		return item;
	}

	public static Item lightItem(dev.xmas.lights.LightKind kind) {
		return LIGHT_ITEMS.getOrDefault(kind, net.minecraft.world.item.Items.AIR);
	}

	/**
	 * Candy canes: sugar and a fruit (owner, 2026-12-07), edible like a cookie, and hooked straight over a branch when
	 * hung on a tree. The fruit picks the colour; the glow berry one lights up the tree where it hangs.
	 *
	 * <p>Eating one gives its power for a while (owner, 2026-12-23), at level 1. They can be eaten on a full stomach, and
	 * another of the same colour restarts the time.
	 */
	public static final java.util.List<Item> CANDY_CANES = new java.util.ArrayList<>();
	/** As a cookie, but can be eaten on a full stomach. */
	private static final FoodProperties CANE_FOOD = new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).alwaysEdible().build();
	public static final Item CANDY_CANE = candyCane("candy_cane", MobEffects.SPEED, 60);
	public static final Item GLOW_CANDY_CANE = candyCane("glow_candy_cane", MobEffects.NIGHT_VISION, 180);
	public static final Item CHORUS_CANDY_CANE = candyCane("chorus_candy_cane", MobEffects.SLOW_FALLING, 60);
	public static final Item WATERMELON_CANDY_CANE = candyCane("watermelon_candy_cane", MobEffects.REGENERATION, 10);
	public static final Item SOUR_APPLE_CANDY_CANE = candyCane("sour_apple_candy_cane", MobEffects.JUMP_BOOST, 60);

	private static Item candyCane(String name, Holder<MobEffect> power, int seconds) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		Item item = registerTab(Registry.register(BuiltInRegistries.ITEM, key,
				new Item(new Item.Properties().setId(key).food(CANE_FOOD, Consumables.defaultFood()
						.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(power, seconds * 20))).build()))));
		CANDY_CANES.add(item);
		return item;
	}

	/** The hats that bring a finished snowman to life, as a man or a woman. */
	public static final Item TOP_HAT = snowHat("top_hat", dev.xmas.snow.SnowPerson.Hat.TOP_HAT);
	public static final Item BONNET = snowHat("bonnet", dev.xmas.snow.SnowPerson.Hat.BONNET);

	private static Item snowHat(String name, dev.xmas.snow.SnowPerson.Hat hat) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key,
				new dev.xmas.snow.SnowHatItem(hat, new Item.Properties().setId(key).stacksTo(16))));
	}

	/**
	 * Worn for Christmas: as protective as leather, as warm, and they never wear out. The hat has no armour texture, so the
	 * game draws its item model on the head.
	 */
	public static final Item SANTA_HAT = wearable("santa_hat", EquipmentSlot.HEAD, 1);
	public static final java.util.List<Item> JUMPERS = java.util.stream.Stream.of("tree", "reindeer", "snowflake", "candy_cane",
			"snowman", "santa", "gingerbread", "holly", "star", "penguin", "pudding", "present")
			.map(design -> wearable(design + "_jumper", EquipmentSlot.CHEST, 3)).toList();

	/** What's left when a witch falls into her own oven. */
	public static final Item WITCH_HAT = wearable("witch_hat", EquipmentSlot.HEAD, 1);
	private static final ResourceKey<Item> WITCH_EGG_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("gingerbread_witch_spawn_egg"));
	public static final Item WITCH_EGG = registerTab(Registry.register(BuiltInRegistries.ITEM, WITCH_EGG_KEY,
			new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(WITCH_EGG_KEY).spawnEgg(ModEntities.GINGERBREAD_WITCH))));

	private static final ResourceKey<Item> ELF_EGG_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("elf_spawn_egg"));
	public static final Item ELF_EGG = registerTab(Registry.register(BuiltInRegistries.ITEM, ELF_EGG_KEY,
			new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(ELF_EGG_KEY).spawnEgg(ModEntities.ELF))));

	private static final ResourceKey<Item> GIANT_EGG_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("frost_giant_spawn_egg"));
	public static final Item GIANT_EGG = registerTab(Registry.register(BuiltInRegistries.ITEM, GIANT_EGG_KEY,
			new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(GIANT_EGG_KEY).spawnEgg(ModEntities.FROST_GIANT))));
	private static Item egg(String name, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name + "_spawn_egg"));
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key, new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(key).spawnEgg(type))));
	}

	public static final Item FREEZE_EGG = egg("freeze", ModEntities.FREEZE), WINTER_PIGLIN_EGG = egg("winter_piglin", ModEntities.WINTER_PIGLIN),
			WINTER_ZOMBIE_PIGLIN_EGG = egg("winter_zombie_piglin", ModEntities.WINTER_ZOMBIE_PIGLIN), ICE_SKELETON_EGG = egg("ice_skeleton", ModEntities.ICE_SKELETON),
			GINGERBREAD_MAN_EGG = egg("gingerbread_man", ModEntities.GINGERBREAD_MAN),
			PENGUIN_EGG = egg("penguin", ModEntities.PENGUIN), SEAL_EGG = egg("seal", ModEntities.SEAL), SEA_LION_EGG = egg("sea_lion", ModEntities.SEA_LION), WALRUS_EGG = egg("walrus", ModEntities.WALRUS),
			SNOW_LEOPARD_EGG = egg("snow_leopard", ModEntities.SNOW_LEOPARD), SNOW_TIGER_EGG = egg("snow_tiger", ModEntities.SNOW_TIGER), YETI_EGG = egg("yeti", ModEntities.YETI);

	private static Item frost(String name, java.util.function.Function<Item.Properties, Item> make) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key, make.apply(new Item.Properties().setId(key))));
	}

	/** What a Freeze leaves behind, and what's made of it: the blaze rod, blaze powder and fire charge of the cold (proposed). */
	private static final ResourceKey<Item> CRYSTAL_BOW_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("crystal_bow"));
	public static final Item CRYSTAL_BOW = registerTab(Registry.register(BuiltInRegistries.ITEM, CRYSTAL_BOW_KEY, new dev.xmas.frost.CrystalBow(new Item.Properties().setId(CRYSTAL_BOW_KEY)
			.durability(dev.xmas.frost.CrystalBow.DURABILITY).enchantable(dev.xmas.frost.CrystalBow.ENCHANTABLE).rarity(net.minecraft.world.item.Rarity.RARE))));
	public static final Item FREEZE_ROD = frost("freeze_rod", Item::new), FROST_POWDER = frost("frost_powder", Item::new), FROST_CHARGE = frost("frost_charge", dev.xmas.frost.FrostChargeItem::new);

	private static final ResourceKey<Item> REINDEER_EGG_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("reindeer_spawn_egg"));
	public static final Item REINDEER_EGG = registerTab(Registry.register(BuiltInRegistries.ITEM, REINDEER_EGG_KEY,
			new net.minecraft.world.item.SpawnEggItem(new Item.Properties().setId(REINDEER_EGG_KEY).spawnEgg(ModEntities.REINDEER))));

	private static final ResourceKey<Item> GINGERBREAD_MAP_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("gingerbread_map"));
	/** Leads to a witch's house, as vanilla's explorer maps do to theirs. Not in the creative tab: one from there would be blank. */
	public static final Item GINGERBREAD_MAP = Registry.register(BuiltInRegistries.ITEM, GINGERBREAD_MAP_KEY,
			new net.minecraft.world.item.MapItem(new Item.Properties().setId(GINGERBREAD_MAP_KEY)
					.component(DataComponents.MAP_DECORATIONS, net.minecraft.world.item.component.MapDecorations.EMPTY)));

	private static Item wearable(String name, EquipmentSlot slot, int armour) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		Equippable.Builder worn = Equippable.builder(slot).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER);
		if (slot != EquipmentSlot.HEAD) {
			worn.setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, Xmas.id(name)));
		}
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)
				.component(DataComponents.EQUIPPABLE, worn.build())
				.attributes(ItemAttributeModifiers.builder().add(Attributes.ARMOR,
						new AttributeModifier(Xmas.id("worn." + slot.getName()), armour, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.bySlot(slot)).build()))));
	}

	private static final ResourceKey<Item> MARSHMALLOW_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("marshmallow"));
	/** A quick sweet, and what goes in hot chocolate (owner, 2026-12-24). */
	public static final Item MARSHMALLOW = registerTab(Registry.register(BuiltInRegistries.ITEM, MARSHMALLOW_KEY,
			new Item(new Item.Properties().setId(MARSHMALLOW_KEY).food(CANE_FOOD, Consumables.defaultFood().consumeSeconds(0.8F).build()))));

	/** Gingerbread (owner, 2026-12-25): the dough is baked, then eaten, iced as men and women, or built with. */
	public static final Item GINGERBREAD_DOUGH = plain("gingerbread_dough", null);
	public static final Item GINGERBREAD = plain("gingerbread", new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build());
	public static final Item GINGERBREAD_MAN = plain("gingerbread_man", new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build());
	public static final Item GINGERBREAD_WOMAN = plain("gingerbread_woman", new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build());

	/** Christmas dinner (owner, 2026-12-29): what's cut from {@link ModBlocks#FEAST}, and pies to eat as they are. */
	public static final Item HAM_SLICE = plain("ham_slice", serving(8, 0.8F));
	public static final Item TURKEY_LEG = plain("turkey_leg", serving(8, 0.8F));
	public static final Item TURKEY_SLICE = plain("turkey_slice", serving(6, 0.6F));
	public static final Item CHOCOLATE_CAKE_SLICE = plain("chocolate_cake_slice", serving(3, 0.2F));
	public static final Item FRUIT_CAKE_SLICE = plain("fruit_cake_slice", serving(4, 0.4F));
	public static final Item PAVLOVA_SLICE = plain("pavlova_slice", serving(3, 0.1F));
	public static final Item FRUIT_MINCE_PIE = plain("fruit_mince_pie", serving(4, 0.3F));

	private static FoodProperties serving(int nutrition, float saturation) {
		return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
	}

	private static Item plain(String name, @org.jspecify.annotations.Nullable FoodProperties food) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(name));
		Item.Properties props = new Item.Properties().setId(key);
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key, new Item(food == null ? props : props.food(food))));
	}

	/** From the elves in the small villages (owner: earned, not crafted). */
	public static final Item NORTH_POLE_COMPASS = compass();

	private static Item compass() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id("north_pole_compass"));
		return registerTab(Registry.register(BuiltInRegistries.ITEM, key, new dev.xmas.item.NorthPoleCompassItem(new Item.Properties().setId(key).stacksTo(1))));
	}

	/** Icing in each dye colour, piped along the edges of blocks ({@link dev.xmas.lights.Icing}). */
	public static final java.util.Map<DyeColor, Item> ICING = icing();

	private static java.util.Map<DyeColor, Item> icing() {
		java.util.Map<DyeColor, Item> all = new java.util.EnumMap<>(DyeColor.class);
		for (DyeColor colour : DyeColor.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(colour.getName() + "_icing"));
			all.put(colour, registerTab(Registry.register(BuiltInRegistries.ITEM, key,
					new dev.xmas.item.IcingItem(colour, new Item.Properties().setId(key)))));
		}
		return all;
	}

	/** Every mug's id (owner, 2026-12-24): plain clay, the Christmas designs, and ceramic ones in each dye colour. */
	public static final java.util.List<String> MUG_NAMES = java.util.stream.Stream.concat(
			java.util.stream.Stream.of("mug", "santa_mug", "reindeer_mug", "snowman_mug", "tree_mug", "candy_cane_mug"),
			java.util.Arrays.stream(DyeColor.values()).map(c -> c.getName() + "_mug")).toList();
	/** The empty mugs, by id. */
	public static final java.util.Map<String, Item> MUGS = mugs(false);
	/** Hot chocolate in each mug, by the mug's id. */
	public static final java.util.Map<String, Item> HOT_CHOCOLATES = mugs(true);
	/** In the plain clay mug. */
	public static final Item HOT_CHOCOLATE = HOT_CHOCOLATES.get("mug");

	private static java.util.Map<String, Item> mugs(boolean full) {
		java.util.Map<String, Item> all = new java.util.LinkedHashMap<>();
		for (String mug : MUG_NAMES) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(full ? mug.replace("mug", "hot_chocolate") : mug));
			Item.Properties properties = new Item.Properties().setId(key).stacksTo(16);
			all.put(mug, registerTab(Registry.register(BuiltInRegistries.ITEM, key, full ? hotChocolate(properties, MUGS.get(mug)) : new dev.xmas.item.MugItem(properties))));
		}
		return java.util.Collections.unmodifiableMap(all);
	}

	/** Sugar in every dye colour, to press into patterned blocks (owner, 2026-12-30). */
	public static final java.util.Map<net.minecraft.world.item.DyeColor, Item> COLOURED_SUGAR = new java.util.EnumMap<>(net.minecraft.world.item.DyeColor.class);

	static {
		for (net.minecraft.world.item.DyeColor c : net.minecraft.world.item.DyeColor.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(c.getName() + "_sugar"));
			COLOURED_SUGAR.put(c, registerTab(Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)))));
		}
	}

	/** Rope, and rope in every dye colour for a maypole's ribbons (owner, 2027-01-01). */
	public static final Item ROPE = plain("rope", null);
	public static final java.util.Map<net.minecraft.world.item.DyeColor, Item> ROPES = new java.util.EnumMap<>(net.minecraft.world.item.DyeColor.class);

	static {
		for (net.minecraft.world.item.DyeColor c : net.minecraft.world.item.DyeColor.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(c.getName() + "_rope"));
			ROPES.put(c, registerTab(Registry.register(BuiltInRegistries.ITEM, key, new dev.xmas.item.RopeItem(c, new Item.Properties().setId(key)))));
		}
	}

	/** What can always go on a plate, for foods {@link #goesOnPlate} can't recognise. */
	public static final net.minecraft.tags.TagKey<Item> SANTA_TREATS = net.minecraft.tags.TagKey.create(Registries.ITEM, Xmas.id("santa_treats"));

	/**
	 * Anything eaten can go on a plate, from any mod, and nothing that's drunk (owner, 2026-12-29). How an item is used
	 * tells which it is; the tags shared between mods cover cakes, eaten once they're set down, and drinks that look like food.
	 */
	public static boolean goesOnPlate(ItemStack stack) {
		if (stack.is(SANTA_TREATS)) {
			return true;
		}
		Consumable use = stack.get(DataComponents.CONSUMABLE);
		if (stack.is(ConventionalItemTags.DRINKS) || use != null && use.animation() == ItemUseAnimation.DRINK) {
			return false;
		}
		return stack.has(DataComponents.FOOD) || use != null && use.animation() == ItemUseAnimation.EAT
				|| stack.is(ConventionalItemTags.EDIBLE_WHEN_PLACED_FOODS)
				|| stack.getItem() instanceof BlockItem placed && placed.getBlock() instanceof CakeBlock;
	}

	/** The mug a hot chocolate leaves when it's drunk; empty if {@code stack} isn't one. */
	public static ItemStack emptyMug(ItemStack stack) {
		return stack.getItem() instanceof dev.xmas.item.HotChocolateItem full ? new ItemStack(full.mug()) : ItemStack.EMPTY;
	}

	/** Drunk like honey, leaving the mug: filling, thaws you out, and gives a few extra hearts for two minutes. */
	private static Item hotChocolate(Item.Properties properties, Item mug) {
		return new dev.xmas.item.HotChocolateItem(mug, properties
				.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).alwaysEdible().build(), Consumables.defaultDrink()
						.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120 * 20))).build()));
	}

	/** Glass baubles, one per dye colour (owner, 2026-12-23): stained glass round a torch. They light up the tree where they hang. */
	public static final java.util.Map<DyeColor, Item> BAUBLES = baubles();

	private static java.util.Map<DyeColor, Item> baubles() {
		java.util.Map<DyeColor, Item> all = new java.util.EnumMap<>(DyeColor.class);
		for (DyeColor colour : DyeColor.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(colour.getName() + "_bauble"));
			all.put(colour, registerTab(Registry.register(BuiltInRegistries.ITEM, key,
					new dev.xmas.item.BaubleItem(new Item.Properties().setId(key)))));
		}
		return all;
	}

	/** A star's flecks, if it has any. */
	public static final DataComponentType<dev.xmas.star.Speckle> SPECKLE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Xmas.id("speckle"),
			DataComponentType.<dev.xmas.star.Speckle>builder().persistent(dev.xmas.star.Speckle.CODEC)
					.networkSynchronized(dev.xmas.star.Speckle.STREAM_CODEC).cacheEncoding().build());

	/** Stars for the top of the tree by material (owner, 2026-12-24): five of it round glowstone dust. */
	public static final java.util.Map<String, dev.xmas.star.StarItem> STARS = new java.util.LinkedHashMap<>();
	private static final int STAR_LIGHT = 12;

	static {
		star("iron", Items.IRON_INGOT, null);
		star("copper", Items.COPPER_INGOT, null);
		star("gold", Items.GOLD_INGOT, null);
		star("lapis", Items.LAPIS_LAZULI, null);
		star("redstone", Items.REDSTONE, null);
		star("quartz", Items.QUARTZ, null);
		star("amethyst", Items.AMETHYST_SHARD, null);
		star("prismarine", Items.PRISMARINE_SHARD, null);
		star("ice", Items.ICE, null);
		star("emerald", Items.EMERALD, dev.xmas.star.StarPower.EMERALD);
		star("diamond", Items.DIAMOND, dev.xmas.star.StarPower.DIAMOND);
		star("netherite", Items.NETHERITE_INGOT, dev.xmas.star.StarPower.NETHERITE);
		star("radiant", Items.GOLD_INGOT, Items.NETHER_STAR, 15, dev.xmas.star.StarPower.RADIANT);
		star("glass", Items.GLASS, null);
		for (DyeColor c : DyeColor.values()) {
			star(c.getName() + "_glass", vanilla(c.getName() + "_stained_glass"), null);
		}
		star("radiata", ModBlocks.RADIATA_PLANKS.asItem(), null);
		for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "pale_oak", "mangrove", "cherry",
				"bamboo", "poplar", "crimson", "warped"}) {
			star(wood, vanilla(wood + "_planks"), null);
		}
	}

	private static Item vanilla(String name) {
		return BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.withDefaultNamespace(name)).orElseThrow();
	}

	private static void star(String material, Item points, dev.xmas.star.@org.jspecify.annotations.Nullable StarPower power) {
		star(material, points, Items.GLOWSTONE_DUST, STAR_LIGHT, power);
	}

	private static void star(String material, Item points, Item centre, int light, dev.xmas.star.@org.jspecify.annotations.Nullable StarPower power) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Xmas.id(material + "_star"));
		Item.Properties props = new Item.Properties().setId(key);
		if (material.equals("netherite")) {
			props.fireResistant();
		}
		dev.xmas.star.StarItem star = new dev.xmas.star.StarItem(material, points, centre, light, power, props);
		STARS.put(material, star);
		registerTab(Registry.register(BuiltInRegistries.ITEM, key, star));
	}

	/** How brightly this lights up the tree where it hangs (0: not at all): a bauble as its torch, the glow berry cane less. */
	public static int treeLight(ItemStack stack) {
		if (stack.getItem() instanceof dev.xmas.star.StarItem star) {
			return star.light();
		}
		return BAUBLES.containsValue(stack.getItem()) ? 14 : stack.is(GLOW_CANDY_CANE) ? 10 : 0;
	}

	private static final ResourceKey<Item> CHRISTMAS_LIST_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("christmas_list"));
	public static final Item CHRISTMAS_LIST = registerTab(Registry.register(BuiltInRegistries.ITEM, CHRISTMAS_LIST_KEY,
			new dev.xmas.wish.ChristmasListItem(new Item.Properties().setId(CHRISTMAS_LIST_KEY).stacksTo(1))));

	private static final ResourceKey<Item> HOLLY_WREATH_KEY = ResourceKey.create(Registries.ITEM, Xmas.id("holly_wreath"));
	/** Hangs on doors and the sides of blocks ({@link dev.xmas.ornament.Wreath}). */
	public static final Item HOLLY_WREATH = registerTab(Registry.register(BuiltInRegistries.ITEM, HOLLY_WREATH_KEY,
			new dev.xmas.item.WreathItem(new Item.Properties().setId(HOLLY_WREATH_KEY))));

	private static Item registerTab(Item item) {
		ModBlocks.TAB_ITEMS.add(item);
		return item;
	}

	/** The creative tab's sample: a full 10-block tree. */
	public static ItemStack sampleTree() {
		ItemStack stack = new ItemStack(CHRISTMAS_TREE);
		stack.set(CHRISTMAS_TREE_DATA, ChristmasTree.full(2026L, 10, 10));
		return stack;
	}

	public static void init() {}
}
