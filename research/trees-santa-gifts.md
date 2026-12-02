# Research: radiata pine, Christmas tree capture, Santa, gifts, presents (MC 26.3)

Date: 2026-12-02. Scope: DESIGN.md §1, §2, §5, §6. Read-only research.

**How this was checked.** I ran `javap` and read data files in:
- `minecraft-common-deobf-26.3.jar`
- `minecraft-clientonly-deobf-26.3.jar`
- `fabric-api-0.166.2+26.3.jar` (its nested module jars)

Items marked **[confirmed]** were seen in those jars. Items marked **[unconfirmed]** are from memory, or are behaviour I did not trace through bytecode.

---

## 0. 26.3 changes that matter here (all [confirmed])

| Area | What changed in 26.3 |
|---|---|
| Worldgen features | `configured_feature` is gone. The data folder is `data/<ns>/worldgen/feature/*.json`, and the registry is `Registries.FEATURE` (`Registry<Feature>`). `Feature` is now an **interface**: `MapCodec codec()`, `boolean place(WorldGenLevel, ChunkGenerator, RandomSource, BlockPos)`. Feature types register their `MapCodec` in `Registries.FEATURE_TYPE`. `TreeFeature` is a record that implements `Feature`. `placed_feature` still uses `"feature": "<id>"`. |
| Tree JSON | `minecraft:tree` has a new `below_trunk_provider` field (for example `"minecraft:soil_beneath_tree"`). The other fields are as before: `trunk_provider`, `trunk_placer`, `foliage_provider`, `foliage_placer`, `minimum_size`, `decorators`, `ignore_vines`. `TrunkPlacer.MAX_HEIGHT = 80`. |
| Placer types | The `TrunkPlacerType` and `FoliagePlacerType` constructors and `register` are **private**. A custom placer needs a class tweaker (access widener) or an invoker mixin. Fabric does not widen them. |
| Saplings | `TreeGrower(String, WeightedList<ResourceKey<Feature>> ×3, ResourceKey<Feature>)` and `growTree(ServerLevel, ChunkGenerator, BlockPos, BlockState, RandomSource)`. `SaplingBlock` is a protected constructor and still has `STAGE`. |
| Stripping | Stripping is **data-driven**. Items carry the component `DataComponents.BLOCK_TRANSFORMER` (a `Holder<BlockTransformer>`). Vanilla data is in `data/minecraft/block_transformer/axe.json`, `hoe.json` and `shovel.json`, and uses `rule_based` block_state_providers with `copy_properties`. **There is no `StrippableBlockRegistry`.** Use Fabric's `BlockTransformerHelper.registerStripping(Block log, Block stripped)` (fabric-item-api-v1), or the `BlockTransformerEvents.MODIFY` event. Don't override `axe.json`: data packs replace the whole list. |
| New vanilla wood | **Poplar** has a full set (`Blocks.POPLAR_*`, `WoodType.POPLAR`, red, orange and yellow leaves, `POPLAR_SHELF`, `PoplarTrunkPlacer` and `PoplarFoliagePlacer`). It is the best template to copy for a complete 26.3 wood set. |
| Chunk statuses | `EMPTY, STRUCTURE_STARTS, STRUCTURE_REFERENCES, BIOMES, TERRAIN, FEATURES, INITIALIZE_LIGHT, LIGHT, SPAWN, FULL`. Trees still go in at `FEATURES`, in the step `GenerationStep.Decoration.VEGETAL_DECORATION`. |
| Saved data | `SavedDataType<T>(Identifier, Supplier<T>, Codec<T>, DataFixTypes)`. Storage is `SavedDataStorage` (`computeIfAbsent(type)`, `get`, `set`). **`MinecraftServer.getDataStorage()`** and `ServerLevel.getDataStorage()` both exist. Fabric's `SavedDataStorageMixin.handleNullDataFixType` makes a `null` DataFixTypes safe. |
| Enchantment check | `EnchantmentHelper.getItemEnchantmentLevel(Holder<Enchantment>, ItemInstance)` (note: `ItemInstance`, not `ItemStack`) and `EnchantmentHelper.hasTag(ItemStack, TagKey<Enchantment>)`. |
| Commands | Permissions use `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` (a `PermissionCheck`), not an int level. |
| Loot tables | Pools use `"condition"` (singular). Entries use `"modifier"`, which takes either an object or a list (vanilla `spruce_slab.json` uses a list). |

---

## 1. Radiata pine: wood set and worldgen

### Registration [confirmed APIs]

- **Blocks.** Use `BlockBehaviour.Properties.of()...setId(ResourceKey<Block>)`, which is mandatory as in 1.21.2+. Register each block in `BuiltInRegistries.BLOCK`, plus a matching `BlockItem` with `Item.Properties.setId(...)`. Mirror poplar's set: `radiata_log`, `radiata_wood`, `stripped_radiata_log`, `stripped_radiata_wood`, `radiata_planks`, `radiata_leaves` (needles), `radiata_sapling`, `potted_radiata_sapling`, and optionally stairs, slab, fence, gate, door, trapdoor, button, pressure plate, sign, hanging sign and shelf.
  - **Open** (DESIGN §2): how much of the set to build. **Minimum:** log, wood, the two stripped blocks, planks, leaves, sapling.
- **`WoodType` / `BlockSetType`.** Use `new BlockSetTypeBuilder()...register(id)`, then `new WoodTypeBuilder().register(Identifier, BlockSetType)` (fabric-object-builder-api). You only need these if you add signs, doors, fence gates, buttons or pressure plates. Signs also need the client `Sheets`/atlas wiring. **[unconfirmed for 26.3]**
- **Flammability.** `FlammableBlockRegistry.getDefaultInstance().add(block, burn, spread)`. Vanilla values are logs 5/5, planks 5/20, leaves 30/60.
- **Stripping.** `BlockTransformerHelper.registerStripping(RADIATA_LOG, STRIPPED_RADIATA_LOG)`, and the same for wood. **[unconfirmed]** that the `Block, Block` overload copies `axis`. Vanilla JSON uses `copy_properties` with an `axis` default. If it does not copy it, use the `BlockStateProvider` overload.
- **Tags.** Add the logs to `#minecraft:logs_that_burn`, `#minecraft:logs` and `#minecraft:mineable/axe`. Add a new `#xmas:radiata_logs` (both block and item tags, as vanilla does with `poplar_logs`). Add the leaves to `#minecraft:leaves` and `#minecraft:mineable/hoe`. Add the planks to `#minecraft:planks`, and the sapling to `#minecraft:saplings`. Convention tags are `c:stripped_logs` and `c:stripped_woods`.

### Worldgen

| Option | How | Verdict |
|---|---|---|
| A. Vanilla `minecraft:tree` JSON | `straight_trunk_placer` with `spruce_foliage_placer` or `pine_foliage_placer` | Zero code, but it **cannot** record growth data, and it cannot create our root block entity with a seed and height. |
| B. Custom trunk or foliage placer | Needs access-widened private `TrunkPlacerType` / `FoliagePlacerType` constructors | Extra friction, and it still can't attach a block entity. |
| **C. Custom `Feature` (recommended)** | `record RadiataTreeFeature(int minHeight, int maxHeight, ...) implements Feature`. Register its `MapCodec` in `Registries.FEATURE_TYPE`. JSON `data/xmas/worldgen/feature/radiata_pine.json` with `{"type":"xmas:radiata_pine", ...}`, plus `placed_feature/trees_radiata.json` (count, `in_square`, `surface_water_depth_filter`, `heightmap OCEAN_FLOOR`, `biome`, and a `would_survive` filter with the sapling) | It uses the **same shape function** as staged growth (§2), so wild, sapling-grown and rebuilt trees all look alike. |

**Biome injection.** Either of these works:
- Code: `BiomeModifications.addFeature(BiomeSelectors.tag(XMAS_HAS_RADIATA), GenerationStep.Decoration.VEGETAL_DECORATION, PLACED_KEY)`.
- Data: Fabric's new data-driven biome modifier. Its registry is `fabric:biome_modifier`, with type `fabric:add_features` and fields `biomes`, `features` and `step`.
  - The file path is probably `data/xmas/fabric/biome_modifier/radiata.json`. **[path unconfirmed; field names confirmed]**

**Biome fit.** *Pinus radiata* is a temperate coastal pine (Monterey, and NZ/AU plantations). Put the biomes in a tag, `#xmas:has_radiata_pine`:
- **Common** (a small share next to the existing trees, not a replacement): `taiga`, `old_growth_pine_taiga`, `windswept_forest`, `grove`.
- **Sparse** (count about 0 to 1, with a `rarity_filter`): `snowy_taiga`, `forest`, `windswept_hills`, `meadow`.
- **Avoid:** `cherry_grove`, `dappled_forest` (new in 26.x), `pale_garden` and jungles.

The tag lets server owners retune it without code.

---

## 2. Staged growth (a few blocks up to 10–20)

**How others do it** (from memory, **[unconfirmed]**):
- **Dynamic Trees** uses branch blocks with a `radius` block state (1–8 or more). Rooty soil random-ticks and sends a "growth signal" up the branch network. Leaves use hydration states. It is powerful, but it puts heavy data in states and needs a large codebase. That goes against the owner's minimal-states rule.
- Simpler "growing trees" mods regrow from a stored age: a stage counter on a root, regenerating the tree at the next size.

**Recommended: one root block entity + a deterministic, monotonic shape function.**

- **`shape(seed, height) -> Map<relPos, Kind{LOG, LEAVES}>`** is a pure function, used for worldgen, saplings, growth and verification. It must be **monotonic**: `shape(h) ⊆ shape(h+1)`, except that leaves at the old crown may become logs. With a cone of whorls that is easy: a new top segment, plus a slightly wider skirt added low down.
- **Root block.** `radiata_root_log` is a separate block with the same model as `radiata_log`, so it has no extra states (identity only). It is the bottom trunk block, and its `BlockEntity` stores `seed`, `height`, `maxHeight` (rolled 10–20 when planted) and `lastGrowTick`. The block uses `Properties.randomTicks()`.
- **`randomTick` on the root:**
  1. If `height < maxHeight`, enough game time has passed since `lastGrowTick`, there is light, and a random chance passes, grow one stage.
  2. Compute `shape(seed, h+1) \ shape(seed, h)`.
  3. Place each new block **only into air or replaceable blocks**, so player builds are never overwritten.
  4. Turn crown leaves into a log where the trunk extends.
  5. If the trunk column is broken (verify the log column from the root up to `h`), stop growing.
- A single random-ticking block per tree is cheap. There is no ticking block entity: use `randomTick`, not a `BlockEntityTicker`.
- **Pacing.** The vanilla default is `randomTickSpeed` 3, so each block is picked about once every 68 s on average. **[unconfirmed for 26.3 defaults]** For roughly one stage per 1–2 in-game days, use `minInterval` around 24000 ticks plus a 1/3 chance.
- **Leaves.** Use vanilla `LeavesBlock` with `DISTANCE`, `PERSISTENT` and `WATERLOGGED` **[confirmed]**. Those are vanilla's own states, and decay needs a log within 7 blocks, so keep the foliage radius ≤ 4 from the trunk. Grown leaves are `persistent=false`, as natural trees are.
- **Sapling.** Subclass `SaplingBlock` (it keeps `STAGE`). Override `advanceTree` to place the root block entity with height 3–4 (stage 0) instead of a full tree. You can still pass a `TreeGrower` (pointing at our feature) for vanilla code paths such as bone meal.
- **Bone meal** on the root: optionally +1 stage with a cooldown.
- **Wild trees at mixed sizes.** The feature rolls `height` from a weighted distribution (for example 4–8: 30%, 9–14: 45%, 15–20: 25%) and `maxHeight ≥ height`. It places `shape(seed, height)` and sets the root block entity data. **[unconfirmed]** that you can call `WorldGenLevel.getBlockEntity(pos)` right after `setBlock` during `FEATURES`. Vanilla does this for chests and spawners in features, so it is expected to work.
- **Why not "regrow the whole tree each stage".** That removes and replaces the full set each time, which fights player edits and decorations. A diff of a monotonic shape gives the same result with far fewer block updates.

---

## 3. Capturing the whole tree and rebuilding it

**Trigger.**
- Register `PlayerBlockBreakEvents.BEFORE` (`beforeBlockBreak(Level, Player, BlockPos, BlockState, BlockEntity)` **[confirmed]**).
- On the server, if the state is in `#xmas:radiata_logs` and `EnchantmentHelper.hasTag(mainHand, XMAS_TAG)`: run the capture and return `false` to cancel the normal break.

**Finding the tree.**
- Flood fill from the broken block over radiata logs and leaves:
  - logs: 26-connected
  - leaves: 6-connected, and only from a log or leaf
- Caps: 2048 blocks and a bounding box of 17×32×17 around the start.
- Accept the capture **only if the fill reaches a `radiata_root_log`**. That stops it eating a player's radiata-log house, and it gives the seed, height and origin.
- If no root is found, fall back to a normal break. That covers vanilla-shaped trees and player builds.

**Storage: compare.**

| Option | Size | Pros | Cons |
|---|---|---|---|
| `seed + height` (+ shape version) | about 12 bytes | Tiny; the potted tree could keep growing | Loses player edits and chopped branches. A future change to `shape()` silently changes stored trees, unless you version it. |
| **Packed shape** (relative positions plus kind) | Pack one block into an `int` or `short`: x 0–16 (5 bits), y 0–31 (5–6 bits), z (5 bits), kind (1–2 bits). 300–600 blocks is about 1–2.5 KB as a byte array. | Exact "as cut" shape, as DESIGN §2 asks; it's independent of the generator version | Bigger. Make it a fixed codec, not NBT spam. |

**Recommendation.** Store both in one custom data component, `xmas:christmas_tree`: `{seed, height, shapeVersion, packed: byte[]}`.
- Register it in `BuiltInRegistries.DATA_COMPONENT_TYPE` with `DataComponentType.builder().persistent(CODEC).networkSynchronized(STREAM_CODEC).cacheEncoding()` **[builder methods confirmed]**.
- Use `Codec.BYTE_BUFFER` (or an int array) and `ByteBufCodecs.BYTE_ARRAY`.
- The client only needs the height for the tooltip ("15-block tree"). Still, it is simpler to sync the whole component; 2 KB is fine.
- Distinct components stop items stacking, which is correct.

**Limits.** These are generous for this use **[unconfirmed exact numbers]**:
- Clientbound packets allow up to about 8 MB uncompressed. A whole inventory of trees is still small.
- The creative-mode `ServerboundSetCreativeModeSlotPacket` path re-serialises stacks. Keep components well under ~32 KB.
- The 2048-block cap bounds the worst case at about 8 KB.

**Rebuild on a pot.**
- Use a new `christmas_tree_pot` block with a block entity.
- On use with the item, check every target position in `pot + 1 + rel` is air or replaceable, and that the top is under the build height. Otherwise refuse with an action-bar message (DESIGN §2 open; this is recommended).
- Place logs and leaves with `PERSISTENT=true`, so they don't decay.
- The pot's block entity keeps the shape plus decoration slots, so decorations later live in the block entity, not in states.
- Breaking the pot or any tree block gives the item back, as the inverse of capture. The pot's block entity knows every position.

---

## 4. The XMAS enchantment

**Data file** `data/xmas/enchantment/xmas.json`. The field names are confirmed from the 26.3 vanilla files: `anvil_cost, description, effects, exclusive_set, max_cost, max_level, min_cost, primary_items, slots, supported_items, weight`.

```json
{
  "description": {"translate": "enchantment.xmas.xmas"},
  "supported_items": "#minecraft:axes",
  "weight": 2,
  "max_level": 1,
  "min_cost": {"base": 15, "per_level_above_first": 0},
  "max_cost": {"base": 65, "per_level_above_first": 0},
  "anvil_cost": 4,
  "slots": ["mainhand"],
  "effects": {}
}
```

- There is no vanilla `enchantable/axe` tag; `#minecraft:axes` exists **[confirmed]**.
- `effects: {}` is **[unconfirmed]** as valid. If the codec rejects it, omit the field: it is optional in 1.21.x.

**How players get it** (DESIGN §2 open). Vanilla chains its tags, so the choices are:
- Add `"xmas:xmas"` to `data/minecraft/tags/enchantment/non_treasure.json`. It then appears in the enchanting table (`in_enchanting_table` = `#non_treasure`), villager trades (`tradeable` includes `#non_treasure`) and random loot (`on_random_loot` includes `#non_treasure`). All of these are **[confirmed]**.
- To keep it out of the table: add it to `treasure`, `tradeable` and `on_random_loot` explicitly.

**The code check.** Make our own enchantment tag, `data/xmas/tags/enchantment/takes_whole_tree.json` with `["xmas:xmas"]`, and test `EnchantmentHelper.hasTag(stack, TAKES_WHOLE_TREE)`.
- Vanilla uses the same pattern for silk touch (`prevents_ice_melting`) and fire aspect (`smelts_loot`).
- It needs no `Holder` lookup, and data packs can re-point it.
- Alternative: look up the holder with `registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(KEY)`, then call `getItemEnchantmentLevel(holder, stack) > 0`.
- A custom effect component (`Registries.ENCHANTMENT_EFFECT_COMPONENT_TYPE`) is overkill here.

---

## 5. Santa's sleigh fly-over

**Facts [confirmed].**
- `ChunkMap.TrackedEntity.updatePlayer` uses `min(getPlayerViewDistance(player)*16, effective clientTrackingRange)`.
- It also requires `ChunkMap.isChunkTracked(player, entityChunk)`.
- A server entity must also be in a loaded, ticking chunk to move at all.

So a real server entity flying hundreds of blocks across the sky would hit unloaded chunks and vanish at the view distance. `EntityType.Builder.clientTrackingRange(int)` cannot exceed the view distance.

**Recommendation: client-only visual, server-triggered.**
- On the 25th (real date), at night (`level.isDarkOutside()` **[confirmed method exists]**), the server rolls a rare chance per night. It then sends a tiny custom payload to all players in the overworld: `{startGameTime, seed}`, registered with `PayloadTypeRegistry`. Sending it to everyone means players together see the same pass.
- Each client builds the path relative to its own position:
  - a straight line across the sky
  - about 100–150 blocks to one side of the player, so it stays inside the client render distance
  - y around `max(player.y + 80, 200)`
  - duration about 20–30 s
- **Rendering** (pick one; both client-only):
  - (a) A client-side entity added with `ClientLevel.addEntity(Entity)` **[confirmed]**, with an `EntityRenderer`, and with `shouldRenderAtSqrDistance` overridden to return true. It is removed when the path ends.
  - (b) Draw the model in `LevelRenderEvents` (fabric-rendering-v1; 26.3 has `CollectSubmits` and `AfterTranslucentFeatures` **[confirmed names, usage unconfirmed]**), with no entity at all.
  - (b) avoids entity-section and chunk issues. (a) reuses the normal entity model and renderer code.
  - **[unconfirmed]** whether client entities above the build height or outside loaded client chunks render. Keeping the path within render distance makes this moot.
- **Sound.** Register an original `xmas:entity.sleigh.bells` sound event (`sounds.json` plus an original .ogg). Play it as a client `AbstractTickableSoundInstance` **[class confirmed]** that follows the sleigh position each tick. Set attenuation so it is audible about 150 blocks away (sound-event range, or `Attenuation.NONE` with a volume falloff you script yourself). Add a faint "ho ho ho" near the closest point; it must be original audio.
- With no server entity there is nothing to save, despawn or exploit.

---

## 6. Santa's gifts

**Persistence.** Use `SavedData` in server-global storage, `server.getDataStorage().computeIfAbsent(TYPE)` **[confirmed]**, with `TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath("xmas","santa"), SantaData::new, SantaData.CODEC, null)`. A null datafix is handled by Fabric **[confirmed]**. Record shape:
- `Map<UUID, Long> lastSeenEpochDay`: update on JOIN, and once an hour from a server tick for online players.
- `Map<Integer year, Set<UUID>> generated`: guards against generating twice.
- `Map<UUID, List<ItemStackTemplate or ItemStack>> pending` (unclaimed).
- Call `setDirty()` on every change.

Fabric data attachments (`AttachmentRegistry.createPersistent` **[confirmed]**) work on online players, but **cannot be written to offline players**. Use SavedData for the pending queue.

**Date.**
- `LocalDate today = fakeDate != null ? fakeDate : LocalDate.now(zone)`.
- `zone` comes from config, defaulting to `ZoneId.systemDefault()`; on The Farm that is AEDT, from the server's own clock.
- Christmas is `today.getMonthValue()==12 && today.getDayOfMonth()==25`.
- "Seen in the 7 days before" means `lastSeen ∈ [Dec 18, Dec 24]`. Decide whether to include the 25th; probably yes.
- **Generation.** On the first server tick where `isChristmas` holds, and the year is not yet generated: for each qualifying UUID, roll a gift (a loot table `xmas:gameplay/santa_gift` with a coal chance) and add it to `pending`. A loot table lets owners retune it.

**Delivery.** On `ServerPlayConnectionEvents.JOIN` (`onPlayReady(handler, sender, server)` **[confirmed]**), and right after generation for online players:
1. Find a potted Christmas tree. Keep a SavedData index of pot positions, recording each pot on place and removing it on break. Prefer trees the player placed (store the placer UUID in the pot's block entity), else the nearest loaded pot within about 64 blocks.
2. Place a **Santa gift block** (a present block entity, owner = player, unlocked) on a free spot next to the pot.
3. Otherwise (no tree, or not loaded), `player.getInventory().add(stack)`, and drop the stack at their feet if the inventory is full.
4. Remove from `pending` only after a successful placement or insertion.

**Test command.** Register through `CommandRegistrationCallback` with `Commands.literal("xmas").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))`. Subcommands:
- `date <MM-DD>` / `date reset`: in-memory, or persisted in SavedData
- `santa now`: force a fly-over
- `gifts generate`
- `gifts pending <player>`

---

## 7. Owner-locked presents

**Block entity design.**
- `PresentBlockEntity extends BlockEntity`, and it **does not implement `Container` / `WorldlyContainer`**. It holds a `NonNullList<ItemStack>` plus `owner: UUID` (and an optional name for the tooltip), `lockedUntilXmas: boolean`, and colour and size (block entity data, per the minimal-states rule).
- Why not a `Container`:
  - Vanilla `HopperBlockEntity.getContainerAt(Level, BlockPos)` **[confirmed]** looks for `Container` block entities or `WorldlyContainerHolder` blocks, so hoppers and hopper minecarts find nothing.
  - Fabric's `ItemStorage.SIDED` registers two **fallback** providers **[confirmed]** that wrap vanilla `Container` / `WorldlyContainer` block entities. Without `Container`, there is nothing to wrap.
  - Don't register an `ItemStorage.SIDED` provider for the block. Sorting Pipes, which uses Fabric Transfer, then sees nothing.
  - This is stronger than `WorldlyContainer` with `getSlotsForFace` returning `new int[0]`, because that still exposes the `Container` to code that ignores sides.
- **Opening.** In `useWithoutItem`, check `player.getUUID().equals(owner)` (and, while locked, `isChristmas()`). Then open a `MenuProvider` with a `ChestMenu` over a temporary `SimpleContainer` view that writes back on close, or over a small `Container` inner object that **only the menu** holds. If the check fails, show an action-bar message.
  - Once opened on or after the 25th, set `lockedUntilXmas=false` and keep the owner. DESIGN says the owner keeps it as a crate afterwards.

**Labelling.** Pick one:
- Use a vanilla name tag on the placed present. Resolve the name to an online player or the user cache and store the UUID; the `ResolvableProfile` / `DataComponents.PROFILE` codec is available for the item side **[confirmed]**.
- Or rename the item in an anvil. On `setPlacedBy`, resolve `CUSTOM_NAME` to a player.
- Store `owner` before the present is closed. Only an unlabelled present, or its owner, can relabel it.

**Breaking keeps contents.** The loot table mirrors vanilla `shulker_box.json` **[confirmed syntax]**:

```json
{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"xmas:present",
 "modifier":{"type":"minecraft:copy_components","source":"block_entity",
   "include":["minecraft:custom_name","minecraft:container","xmas:present_label"]}}]}]}
```

- The block entity must implement `collectImplicitComponents(DataComponentMap.Builder)` to write `DataComponents.CONTAINER` (`ItemContainerContents.fromItems(list)`, `MAX_SIZE = 256` **[confirmed]**) and our `xmas:present_label` (owner UUID, locked flag, colour).
- It must also implement `applyImplicitComponents(DataComponentGetter)` to read them back, and `removeComponentsFromTag(ValueOutput)` **[all confirmed]**.
- Fabric's item-side `ItemStorage.ITEM` wrapper for `CONTAINER` is registered **only for shulker boxes and bundles** **[confirmed]**. So present items aren't exposed to item-transfer mods either.
- Only the owner should be able to break it, or anyone can break it and it drops whole. DESIGN says it "drops whole", so the second is fine. For owner-only breaking, return `0` from `getDestroyProgress` for non-owners (and also block it in `PlayerBlockBreakEvents.BEFORE` for creative).

**Explosions and pistons.**
- `Properties.pushReaction(PushReaction.BLOCK)` **[method confirmed]** stops piston duplication or loss. A block entity is normally immovable by pistons anyway.
- Use a high `explosionResistance(1200f)`. Or override `onExplosionHit(...)` **[signature confirmed]** to do nothing, so the block survives; alternatively let it drop through the loot table. Without a `survives_explosion` condition, the item always drops, with the container component, as shulkers do.

---

## Recommended approach

1. **Wood set.** Copy poplar's 26.3 set. Register stripping with `BlockTransformerHelper.registerStripping` and flammability with `FlammableBlockRegistry`. Add tags. Skip `WoodType` and signs until later.
2. **One shape function** `shape(seed, height)`, monotonic in height, used everywhere.
3. **Custom `Feature`**, a record with its `MapCodec` in `Registries.FEATURE_TYPE`, plus JSON in `worldgen/feature` and `worldgen/placed_feature`. Inject it with `BiomeModifications.addFeature` on `#xmas:has_radiata_pine` (taiga-type and windswept biomes, sparse in forest and meadow). Wild trees roll a height from 4 to 20.
4. **Growth:** a `radiata_root_log` block plus a block entity (`seed`, `height`, `maxHeight`, `lastGrowTick`), and random-tick growth by shape diff. Never overwrite non-replaceable blocks. There are no growth states anywhere.
5. **XMAS enchantment:** `data/xmas/enchantment/xmas.json` on `#minecraft:axes`, in `non_treasure` (or `treasure`) per the owner's choice. The code checks `EnchantmentHelper.hasTag(stack, #xmas:takes_whole_tree)` in `PlayerBlockBreakEvents.BEFORE`. A flood fill that must reach the root, with caps, goes into an `xmas:christmas_tree` component (`seed`, `height`, `version`, packed `byte[]`).
6. **Pot:** a pot block entity that rebuilds the exact shape with persistent leaves, refuses with a message if the space is obstructed, and owns decorations.
7. **Santa:** a server-side date and night roll, a broadcast payload, and a client-only sleigh path near each player, with original sleigh-bell audio. No server entity.
8. **Gifts:** a server-global `SavedData` (`lastSeen`, `generated[year]`, `pending`), generation on the first Christmas tick, delivery on JOIN under the player's or nearest potted tree, else to the inventory. Add the `/xmas date|santa|gifts` op command.
9. **Presents:** a non-`Container` block entity, opened only by the owner through a menu, with shulker-style `copy_components` drops, `PushReaction.BLOCK`, and explosion-safe.

**Still unconfirmed** (verify while building):
- The biome-modifier data path.
- Whether `registerStripping(Block, Block)` copies `axis`.
- That `effects: {}` is valid.
- Client entity rendering at long range or high y.
- Block-entity access inside a feature at `FEATURES`.
- Exact packet-size limits.
- The Dynamic Trees internals.
