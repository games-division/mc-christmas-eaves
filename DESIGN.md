# XMAS mod — design (draft)

Name: **Christmas Eaves** (owner, 2026-12-24; "XMAS mod" until then). On CurseForge: "Christmas Eaves: Lights, Trees & Santa". The mod id stays `xmas`, so worlds, items and commands are unaffected. A separate Fabric mod for Minecraft Java **26.3**, to be uploaded to Modrinth once the owner is happy with it. Licence: MPL-2.0.

Status key: **decided** = the owner's call; **proposed** = waiting for the owner; **open** = still to decide.

## 1. Principles (decided)

- **Everything is permanent:** trees, lights, decorations, presents and stockings can be crafted, placed and kept all year.
- **25 December is an easter egg** on the real calendar date:
  - Santa flies over at night.
  - Santa's gifts appear.
  - The odd decorated wild pine appears (§6).
  - Labelled presents become openable (§5).
- **Client and server mod**, like Sorting Pipes: every player installs it.
- **Minimal block states:** appearance (light pattern phase, colours) comes from block entity data and is drawn at render time. See the block-state rule in the Sorting Pipes design.
- **Original assets only** (owner, 2026-12-02): **never reuse anyone's assets**. Textures, models, sounds and music are all made for this mod (by hand, or generated and then edited). Nothing is copied from other mods, resource packs or games, and no copyrighted songs are used. Pointing at vanilla Minecraft's own textures from a model (for example a vanilla parent model) is allowed, because those files come from the player's game and aren't redistributed. Vanilla files are never copied into the mod.

## 2. Radiata pine and the Christmas tree (decided)

- **Radiata pine:** a new tree type in the wild. It has logs, needles (leaves), saplings, planks and the usual wood set (**open:** how much of the set).
- **Growing in stages** (owner, 2026-12-02): a radiata grows over time **from a few blocks high up to 10–20 blocks high**, rather than popping out full-size from a sapling as vanilla trees do. Wild ones generate at a mix of sizes.
- **The XMAS enchantment** (owner, 2026-12-02): a new **axe enchantment, "XMAS"**. Chopping a radiata with an XMAS axe **takes the whole tree** as a **Christmas tree** item instead of breaking it into logs. Without the enchantment, an axe chops a radiata like any tree.
  - **How to get it** (owner, 2026-12-02): from the **enchanting table** or by **trading with a librarian villager** (enchanted books). Not from loot chests. It **works on radiata pines only** (owner, 2026-12-02).
- **The Christmas tree is as big as the one cut down** (owner, 2026-12-02): the item remembers the tree's size and shape. A 4-block sapling-grown tree gives a small table-top tree; a 15-block wild one gives a grand tree.
- **Potting it:** placed on or in a **pot**, the tree is rebuilt at full size as a **potted Christmas tree**, ready for lights and decorations.
  - **Superseded (owner, 2026-12-07): the potted tree is a scaled-down fir built for hanging things on**, not normal tree blocks. A **classic fir cone**: a straight trunk with tiers of drooping branches getting smaller towards the top. **One item places it** (the Christmas tree item from an XMAS axe, used on a tree pot), its size following the chopped tree, scaled down. **Every branch tip is a hook.** It **replaces** the full-size potted tree; planted (ground) and wild radiatas stay normal trees. See §9 Potted fir status (0.8.0).
  - **Always small** (owner, 2026-12-23): the Christmas tree must fit in the corner of a room, only 3-4 blocks high. The item makes the small tree **wherever it's used**, not only on a pot: 3 blocks high on any solid floor, 4 with a pot under it, however big the tree chopped. This replaces the size following the chopped tree. Planting it full-size again is now **sneak + use on soil** (**proposed**). See §9 Small tree status (0.8.2).
  - **Too tall is refused** (owner, 2026-12-02): if the tree doesn't fit (a ceiling or blocks in the way), placing it is refused with a message.
  - **Ground or pot** (owner, 2026-12-02): **planted in the ground**, the tree **keeps growing**. **Put in a pot**, it's **frozen** at its size.
  - **Open:** what the pot is (a new large pot block, or a vanilla decorated pot or flower pot).
- **Open:** how decorations attach to the tree. Right-click with a decoration puts it on the next free spot on the tree, or the player clicks a chosen spot.

## 3. Lights (decided)

### Kinds

- **Multi-coloured string lights.**
- **Glowing icicle lights:** hang down in different lengths.
- **Hanging star lights.**

### Placing

- Lights **run along the edge of a block**, the way lights are fixed along a roof gutter. There's no sagging between points (for now).
- **Hanging kinds** (icicles, stars) hang **down one or more blocks**:
  - either from the **lower edge** of a block down into open space,
  - or from the **upper edge** down across the face of the blocks below.
  - **Adding more** to a hanging light makes it hang further down, so players can build an icicle effect of mixed lengths.

- **Lights extend from themselves** (owner, 2026-12-02): using a light item on an existing light continues the run from it, along the same edge into the next space, or further down for hanging kinds. Players don't need a host block for every space.
- **Round the block** (owner, 2026-12-03): lights go round **all sides of the same block**. A run carried past the end of its block turns the corner onto the block's next edge; hanging strips can go on all four sides of a space, e.g. along both the front and back edges under an arch's lintel.
- **Any kinds mix** (owner, 2026-12-03): any light item used on any lights carries them on; a strip can change kind part way down.
- **Walk-through** (owner, 2026-12-02): lights have **no collision**. Players and mobs pass through them, like vines or string, but they can still be clicked and broken.

### Power and patterns

- Lights need **redstone power**: powered = on, unpowered = off.
- **Light controller** (a block, built in phase 3): placed touching the lights, it picks their **pattern**:
  - steady
  - twinkle
  - rainbow
  - fade in/out
  - chase
  - **open:** more patterns
- **Lighting:** when on, lights give **real light**, like a lamp (on/off only, so placed lights can stand in for torches). The patterns are visual only and don't change the light level each tick, which would cause lag.
- **Icicle drip** (owner, 2026-12-03): lit icicles show a drip, a bright pulse running down each icicle drop from the top of its strip to the drop's end, each drop on its own random timing. See §9 Lights update (0.6.2).
- **Wiring** (built in phase 3): through connected light strings (any touching cell, up to 256). See §9 Phase 3 status.
- **Longer power lines** (owner, 2026-12-03): a controller's link also carries through **XMAS power cable** (runs along block edges like string lights, no bulbs) and **redstone dust**. See §9 Power lines (0.6.3).

## 4. Decorations (decided)

- **Tree decorations:**
  - coloured **baubles** that light up (owner, 2026-12-23): four stained glass round a torch (` G ` / `GTG` / ` G `) make 4, and the glass sets the colour
  - **miniature mobs**
  - **reindeer** and **Santa** ornaments
  - several kinds of **stars** (dyeable), including a tree-top star
- **Larger decorations:** a **giant candy cane** and a **reindeer ornament** (a large one, for gardens and roofs).
- **Present decorations:** decorative presents to place under a tree.
- **Candy canes** (owner, 2026-12-07): crafted from **sugar and sweet berries**, **edible** (like a cookie), and when hung on a tree the crook **hooks straight over the branch** (no thread).
  - **Powers** (owner, 2026-12-23): eating one gives a power for a while. Red **Speed** 1 min, orange **Night Vision** 3 min, purple **Slow Falling** 1 min, pink **Regeneration** 10 s, green **Jump Boost** 1 min.
  - **Other colours from other fruits** (owner, 2026-12-07; vanilla fruits only): glow berries make an **orange** and white cane that **gives off light**; chorus fruit **purple** and white; melon slices (watermelon) **pink** and white; apples **green** and white (sour apple). Oranges aren't in vanilla.
- **Hung items** (owner, 2026-12-07): any item or block can be hung on a tree, the way items go in an item frame, but **hanging from a branch** rather than flat on a side.
  - **Any radiata needles**: potted, planted and wild trees.
  - **Fixed hooks**: one on each side of a needle block and one underneath. Right-clicking a face uses that face's hook (the top face: the side nearest the click). A hook needs open space to hang into, and takes one item.
  - **Gentle sway**: each item swings slightly on its thread, on its own timing.
  - See §9 Hung items status (0.7.0).
- **Snowmen (owner, 2026-12-24):** friendly, and guard the base, village or town like a golem. They peek in through windows and wave at players and villagers. Built from snow blocks, coal, a carrot and sticks; a boy's or a girl's hat brings them to life. Built in 0.19.0 (see below).

## 5. Presents made by players (decided)

- Players craft presents in **different sizes and colours** and put **any items** inside. The creative tab lists every size, and the stocking, in all 16 dye colours (0.6.2).
- A present can be **labelled** for another player with a **name tag renamed to their name** (built in phase 5, **proposed**). **Only that player can open it.**
- **Locked until Christmas** (owner wants this lock): a labelled present can't be opened until 25 December.
- **Opening** works like a crate: the owner opens it and takes items out, and **can keep the present as a container** afterwards (it stays theirs alone, **proposed**).
- **Decorations:** an unlabelled, empty present is the decorative present (§4); there's no separate block.
- **Security:**
  - Hoppers and Sorting Pipes extractors can't pull from labelled presents.
  - Breaking one doesn't spill its contents to someone else; it drops whole.
  - Only the named player can open it.

## 6. Santa's visit (decided)

- **On the real date of 25 December, every in-game night**, Santa and his sleigh may be seen flying across the sky. It's rare enough to be a sighting, not a certainty.
  - **Scares mobs** (owner, 2026-12-23): hostile mobs run from him while he's overhead.
- **Santa's gifts:**
  - **Every player seen on the server in the 7 days before Christmas** gets a gift generated on the 25th.
  - Gifts **persist**: a player who's offline claims theirs when they next log in.
  - A gift holds a **rare in-game item**, with the occasional **lump of coal**.
  - Gifts appear under **potted Christmas trees**, and under the occasional **wild radiata pine**, which is decorated with presents underneath as an easter egg.
  - **Which tree** (built in Santa's phase, **proposed**): the nearest potted Christmas tree within 48 blocks of the player while they're online on or after the 25th (checked on login and every 30 s). With no tree near after 2 minutes online, the gift goes into their inventory (dropped at their feet if full) with "Santa left you a present!". See §9 Santa's gifts status.
  - **How long gifts wait** (**proposed**): for ever, one Santa gift per player per year.
- **Stockings:**
  - Hung up and **named with a label** (a renamed name tag, as for presents; built in phase 5).
  - Filled on the 25th with items and the occasional coal.
  - **The same 7-day rule as gifts** (built in Santa's phase, **proposed**): once per player per year.
- **Testing:** an op command fakes the date (`/xmas date 12-25`, `/xmas date real`; built in phase 5), so everything can be tested before the 25th.
- **Time zone:** the server's clock decides the date (AEDT on The Farm).

## 7. Ideas not yet decided (proposed)

- Leave **cookies and milk** out on Christmas Eve, and Santa swaps them for a small gift.
- Wreaths, garlands, tinsel and mistletoe; Christmas jumpers.
- Snow in warm biomes during December (a seasonal toggle).
- Gingerbread as food.

## 8. Build order (proposed)

There's no rush: everything is to be built before Christmas 2026. This is just a sensible order, with each step building on the one before.

1. Radiata pine, Christmas tree item and potted tree.
2. String lights along block edges, with redstone on/off and real light.
3. The light controller and its patterns.
4. Baubles and stars (dyeable), placed on the tree.
5. Player presents (sizes, colours, labels, locked until the 25th) and stockings.
6. Santa's gifts (the 7-day player record, claiming on login) and the date test command.
7. Hanging icicle and star lights; candy canes; the giant candy cane and reindeer ornament; the other ornaments.
8. Santa's sleigh fly-over; snowmen that come alive; decorated wild pines.


## 9. How it's built (from the research, 2026-12-02)

The detailed findings are in `research/lights-and-decorations.md` and `research/trees-santa-gifts.md`.

- **Radiata pine:**
  - One repeatable shape function, `shape(seed, height)`, only ever adds blocks as the height grows. Worldgen, saplings, growth and rebuilding a potted tree all use it.
  - A custom worldgen `Feature`, because 26.3's trunk and foliage placers need access wideners. Added to taiga-type biomes through a biome tag.
  - **Growth:** the bottom log is a `radiata_root_log` with a block entity (seed, height, max height). It random-ticks and adds one layer at a time. There are no growth states. Wild trees get heights from 4 to 20.
- **XMAS axe:**
  - `data/xmas/enchantment/xmas.json` on axes, tagged for the **enchanting table** and **villager trades** only (not loot, per the owner).
  - Breaking a radiata's logs with it flood-fills the tree, but only if the fill reaches the root log, so log builds are safe. The tree is stored in an `xmas:christmas_tree` item component (seed, height, shape).
- **Potted or planted tree:**
  - Placing the item rebuilds the tree with the same shape. If anything is in the way, placing is refused with a message.
  - In the ground it keeps growing; in a pot it's frozen.
- **Lights:**
  - One `xmas:lights` block in the open space next to a host block or another light. It has **no collision**.
  - Its block entity stores which of the 12 edges carry lights, the kind, and the hanging piece (top, middle or bottom).
  - Block states: `lit` (plus `waterlogged`), 2–4 in total. `lit` gives real light.
  - The wire and sockets are drawn in the chunk mesh, as in Sorting Pipes. Lit bulbs are drawn full-bright each frame by a block entity renderer, with colour computed on the client from pattern, seed, bulb and game time, so there's no network traffic per frame.
- **Controller:**
  - A block with a `powered` state (2 states). It fills outward through touching lights, capped at 256, and links them.
  - Redstone switches `lit` on the linked lights, and the pattern is read from the controller on the client.
- **Tree ornaments:** clicking a needle block swaps it for `decorated_needles`, which stores up to about 4 ornaments, drawn in the chunk mesh. Dyeable ornaments use `minecraft:dyed_color` and the vanilla `crafting_dye` recipe.
- **Santa:**
  - **Fly-over:** not a server entity, because it would vanish outside view distance. On the night of 25 December the server tells each client, and the client draws the sleigh along a path near its player, with an original sleigh-bell sound.
  - **Gifts:**
    - Server-wide saved data (`SavedDataType`) holds last-seen dates, gifts per year and pending gifts.
    - On join, gifts go under a potted tree near the player, or into the inventory.
    - `/xmas date|santa|gifts` lets ops test.
- **Presents:**
  - A block entity that isn't a vanilla `Container`, so hoppers and pipes can't reach it.
  - It drops whole like a shulker box (`minecraft:container` component) and resists pistons and explosions.

### Phase 1 status (2026-12-02, version 0.2.0)

**Built:** the radiata wood set, staged growth and wild trees.

- **Blocks and their state counts** (all match vanilla's equivalents):
  - `radiata_log`, `radiata_wood`, `stripped_radiata_log`, `stripped_radiata_wood`: 3 each (`axis`).
  - `radiata_root_log`: **1** (growth data is in its block entity: seed, height, max height, frozen).
  - `radiata_planks`: 1. `potted_radiata_sapling`: 1. `radiata_pressure_plate`: 2. `radiata_sapling`: 2 (vanilla `stage`).
  - `radiata_needles`: 28 (vanilla `LeavesBlock`: distance 7 × persistent 2 × waterlogged 2).
  - `radiata_slab`: 6. `radiata_button`: 24. `radiata_fence`: 32. `radiata_fence_gate`: 32. `radiata_door`: 64. `radiata_trapdoor`: 64. `radiata_stairs`: 80.
- **Also:** tags (logs, logs_that_burn, planks, leaves, saplings, wooden_*, `c:stripped_*`, `#xmas:radiata_logs`), recipes, loot tables, axe stripping, flammability, lang, the "XMAS" creative tab.
- **Assets:** original 16×16 textures drawn by `tools/build_textures.py`; all JSON written by `tools/build_data.py`. Models use vanilla parent models only.
- **Shape:** `RadiataShape.shape(seed, height)`, heights 4–20. A JUnit test checks that growth only adds blocks (the only change is the needle leader turning into log as the trunk extends).
- **Growth:** the root log random-ticks, with a 1 in 8 chance per tick of one step: about 0.55 in-game days per step at the default `random_tick_speed` 3, so a sapling-grown tree takes roughly 3–9 days to reach its 10–20 max. It needs light 9 at the top, an intact upright trunk and room on the axis. New blocks only go into air or replaceable blocks.
- **Wild trees:** the `xmas:radiata_pine` feature sets the root's block entity during generation (confirmed working in 26.3). A root without data initialises itself from its trunk on its first tick.

**Skipped for now:** signs, hanging signs, boats, chest boats, shelf.

**Proposed** (defaults chosen while building; the owner may change them):
- The root log has no item. Breaking it drops a radiata log, and an axe can't strip it, so a living tree isn't killed by accident.
- Bone meal works on saplings only, not on growing trees.
- **Density:**
  - Common biomes (taiga, old-growth pine taiga, windswept forest, grove): one attempt every 2 chunks.
  - Sparse biomes (snowy taiga, forest, windswept hills, meadow): one attempt every 12 chunks.
  - Attempts fail under other trees' canopies, so the real count is lower (2 trees in a 5×5-chunk taiga test area).
- **Crown look:** because growth only adds blocks, low branches stay. Tall trees get a long, fairly even crown over small tufts near the ground, not a bare trunk under a rounded top. This is a first pass to tune by eye.
- **Dev server:** RCON is on port 25597, not 25599, because the Sorting Pipes dev server already uses 25599 as its game port.

### Phase 2 status (2026-12-02, version 0.3.0)

**Built:** the XMAS enchantment, taking a whole tree, the Christmas tree item, the tree pot, and two extra wood blocks.

- **New blocks and their state counts:**
  - `tree_pot`: **1** (no block entity).
  - `stripped_radiata_wood_slab`: 6 (vanilla slab). `stripped_radiata_wood_stairs`: 80 (vanilla stairs). Both show the stripped wood's pale bark side on every face, for table-top builds.
- **XMAS enchantment** (`data/xmas/enchantment/xmas.json`): axes (`#minecraft:axes`), max level 1, no effects (the code checks `#xmas:takes_whole_tree`).
  - Added to `#minecraft:in_enchanting_table` and `#minecraft:tradeable` only. Not `#non_treasure`, which in 26.3 also feeds `on_random_loot`, `on_traded_equipment` and `on_mob_spawn_equipment`.
  - Checked on the dev server: in the table and tradeable tags, not in the loot or equipment tags. 400 rolls of vanilla `enchant_randomly` over `#tradeable` (what librarian book trades use) gave 13 XMAS books; over `#on_random_loot`, none.
- **Taking a tree:** breaking a `radiata_log` or the root log with an XMAS axe searches the connected radiata logs and needles (logs first; at most 400 blocks and 24 blocks out) for a root whose shape has a log at that spot.
  - If there's no such root (a log build, or a log the player added), it breaks normally.
  - If there is, it removes exactly that tree's blocks that are still there, with no drops (water stays). The axe takes 1 damage, and the player gets a `xmas:christmas_tree` item (dropped if the inventory is full).
- **The item** (`xmas:christmas_tree` component): `seed`, `height`, `max_height`, `shape_version` and `present`, a bitset over `shape(seed, height)` marking which positions were really there. The tooltip reads "Height: N blocks". It stacks to 1.
  - Hooks are left in `TreeCapture.read` and `TreePlacing.place` for decorations, which will be a new optional field.
  - The icon is an original decorated tree (star, baubles, lights, red pot) and is now the XMAS creative tab icon. The tab also has a sample 10-block tree.
- **Placing:**
  - **Ground** (anywhere a sapling survives): a growing root, keeping its stored max height (or rolling 10–20 if unknown), never below the current height.
  - **On a `tree_pot`:** the root sits on top of the pot and is frozen.
  - Every present position must be air or replaceable and inside the world height. Otherwise nothing is placed and the player sees "Not enough room for this tree".
  - Needles are normal non-persistent leaves. The root log is in `#minecraft:logs`, which 26.3's `prevents_nearby_leaf_decay` uses. Checked: a potted tree kept all its needles through heavy random ticking, and didn't grow.
- **Pot and tree:** they aren't linked. Breaking the pot leaves the tree standing, still frozen. Taking a potted tree with the XMAS axe gives the same item back and leaves the pot.

**Proposed** (defaults chosen while building):
- XMAS weight 2, cost 15–65, anvil cost 4. At table level 30 it was on about 29% of iron-axe results and about 3% of books. Lower the weight to 1 if that's too common.
- The tree pot recipe: brick, space, brick / terracotta, dirt, terracotta / space, terracotta, space. Strength 1.0, pickaxe-mineable, decorated-pot sounds.
- Only logs start a capture. Breaking needles with an XMAS axe is a normal break.

**Not yet tested with a player** (RCON can't break or click as a player):
- the break event itself: durability, the item going to the inventory, the client seeing the blocks vanish
- the tooltip, the item and pot models, and the creative tab icon
- the enchanting table and librarian screens in use

### Phase 3 status (2026-12-02, version 0.4.0)

**Built:** lights (string, icicle and star kinds) and the light controller with its five patterns.

- **New blocks and their state counts:**
  - `lights`: **2** (`lit`). No waterlogging. No item of its own: the light items place it.
  - `light_controller`: **2** (`powered`). Its pattern and seed are in its block entity.
- **Items:** `string_lights` (multicoloured), `warm_white_string_lights`, `icicle_lights`, `star_lights`, `light_controller`. Each tooltip has "Hold Shift for controls".
- **Lights block entity:** a 4-bit kind for each of the 12 edges, an optional hanging piece (face, kind, piece, attachment; from 0.6.2 one per side face, see Lights update), the controller's position and the cell's first bulb index along the strand.
  - Pieces are single, top, middle and bottom. Attachment is "from a lower edge" or "from an upper edge".
  - The edge encoding and pattern colour functions are pure Java with JUnit tests (`dev.xmas.lights`).
- **Placing:**
  - **String lights** on a block face go along that face's edge nearest the click, in the space in front of the face.
  - **Hanging lights** used under a block, or low on its side, hang into the space below the block. Used on top of a block, or high on its side, they hang down across the face.
  - Using a light item **on lights** carries the run on. String lights go into the next space along the same edge, toward the end nearest the click, skipping cells that already have that edge. Hanging lights add one cell below the strand's bottom; the kind must match, up to 16 cells (from 0.6.2 any kind, and runs turn corners: see Lights update).
  - No collision; the outline is a thin bar per edge and a thin slab for a hanging piece.
- **Holding on:**
  - An edge holds if a real block (not air, not replaceable, not lights) is on either face beside it, or the run carries on in the next cell along the edge.
  - A hanging top piece holds by its host. Lower pieces hold by the cell above.
  - When a part loses its hold, it drops its item. Broken middle icicles drop everything below, and the piece above becomes the new bottom.
  - Breaking a cell gives back one item per edge and per hanging piece.
- **Controller:**
  - It fills outward through touching lights (all 26 neighbours), capped at 256 cells. It links each cell in fill order, giving the bulb index for chase.
  - A cell that another live controller drives isn't taken. Smoke shows there and players within 16 blocks see "Those lights already have a controller".
  - Re-linking runs on the next tick, batched, after a controller or light is placed, changed or removed. That includes removal by `/setblock` or `/fill`, which skip block entity side effects. When a controller goes, its lights go dark, and another controller touching them takes them over.
  - Redstone into it switches `lit` on its lights only (no shape updates). Right-click moves to the next pattern and sneak + right-click moves back, with the name in the action bar.
- **Light:** lit cells give light **14** (checked: 14 in the cell, 12 two blocks away, 0 when unpowered).
- **Rendering:**
  - The wire and dark bulb sockets are drawn in the chunk mesh by a `fabric:type` model (`LightsModel`, raw `QuadEmitter` boxes on one tinted texture).
  - Lit bulbs are drawn by a block entity renderer (`LightsRenderer`): one `submitCustomGeometry` call per cell, `RenderTypes.entityTranslucentEmissive` with full-bright light, view distance 96.
  - Colour comes from (pattern, controller seed, first bulb + bulb index, game time), so nothing is sent per frame and nothing is re-meshed.
  - `entityTranslucentEmissive` was chosen by reading 26.3's render types (`eyes` is additive and washes out in daylight), not by looking at it in game.
- **Checked on the dev server** (RCON, with a temporary command calling the item's placing code, since removed):
  - placing on faces and extending both ways
  - icicle top/middle/bottom pieces, mixed kinds refused, upper-edge stars
  - controller linking, power on and off, the 256 cap, the second controller refused, handover when the first is removed
  - unsupported lights dropping their items
  - 0 errors in the log

**Proposed** (defaults chosen while building):
- Lights without a controller stay off; the controller is the "plug".
- Patterns: twinkle dims about 1 bulb in 6 for 8 ticks; rainbow takes 6 s per turn; fade breathes every 3 s; chase steps every 4 ticks, lighting 1 bulb in 3.
- Recipes (shapeless, 4 lights each): string + glowstone dust + glass pane, plus:
  - red + lime + blue dye (multicoloured)
  - white + yellow dye (warm white)
  - white + light blue dye (icicle)
  - two gold nuggets (star)
  - Controller: redstone, comparator, redstone / 3 radiata planks.
- Strand cap 256 cells; drop length cap 16 cells; light level 14.

**Not yet tested with a player:**
- everything drawn on the client: the wire and socket mesh, lit bulbs, the patterns' look and smoothness, whether the bulb render type looks right, item icons, the controller model, and the tooltips
- clicking with a real player: hit positions, outlines, sneak-click, the action-bar message, conflict particles
- performance with hundreds of lit bulbs

### Lights update (2026-12-03, version 0.6.2)

From the owner's in-game testing of icicle lights.

- **Icicle wire** is dark grey (`0x3C4046`, was near-white `0xD8E2EA`), so it doesn't stand out when the lights fade to black. The bulbs are unchanged.
- **A hanging strip on each side of a cell.** A cell holds a strip on each of its 4 side faces, each with its own kind, piece and attachment, packed 8 bits a face in the block entity (`drapes`). Still 2 block states.
  - Cells saved by 0.6.1 and earlier (one `drape_face`/`drape_kind`/`piece`/`attach`) load as that one strip (checked).
  - Each strip holds or drops on its own; breaking a cell gives one item per edge and per strip piece.
  - Icicle and star lengths now also depend on the face (so front and back strips differ). North-facing strips keep their old lengths; others get new random ones.
  - The outline has a slab per strip. A strip's top wire counts as that top edge being taken, so string lights don't go on top of it.
- **Placing, revised:**
  - Under a block, near each of its 4 edges: a strip on each side of the space below.
  - **String run round corners:** using string lights on lights carries the run on toward the end nearest the click. If the next space straight on has no block beside that edge, the run turns round its own block's corner and follows the block's next edge, keeping to the same side:
    - a run along a block's bottom or top keeps to the bottom or top (under a block it turns in the same space; in front of a face it goes round the outside corner into the space beside the next face)
    - an upright run turns onto the top or bottom edge of the face it's on
    - a longer wall still runs straight; places that already have lights are skipped, so a block can be wrapped all round (the fifth use on a wrapped block fails)
  - **Using a light item on lights** acts on the edge or strip nearest the click, any kinds:
    - string on an edge: carry the run on (above)
    - string on a strip: carry a run on along the strip's top edge
    - hanging on an edge: from a top edge, hang a strip down that side of the same space (held by the block above, or beside); from a bottom edge against a block, hang into the space below that block
    - hanging on a strip: in the **top half of the strip's top cell, nearer another side than the strip's own**, add a strip on that side (round the corner); anywhere else, hang the nearest strip one cell lower
  - The "same kind" rule is gone: a strip's cells may differ in kind and still count as one strip (length cap 16, support, pieces).
- **Icicle drip** (client only, `Drip` and `LightsRenderer`, no server ticks or block updates):
  - **Reworked in 0.6.4** (owner, 2026-12-03: "a single bright light that runs down with the trail fading behind it … each light in the column goes full brightness then fades out, in a running sequence down"). The head moves **1 px a tick** (a bulb every 0.16 s, a block in 0.8 s). Each bulb jumps to **full** as the head reaches it, then fades (squared curve) over the next **16 px** of travel, about 4 bulbs, leaving a trail.
  - Between drips the bulbs sit at **10%**. The drip takes the pattern's colour and overall level (steady, rainbow, fade); **chase and twinkle don't apply to icicle bulbs**, because switching single bulbs breaks the trail.
  - Each drop has its own pause of **30–100 ticks** (1.5–5 s, from a hash of the strip top's position, the face and the drop), its own phase, and every drip starts a further random 0..pause late, so the gaps between drips vary and neighbours don't move in step.
  - Across cells: each cell finds its strip's top and bottom by walking up and down (at most 16 each way) and caches it for 10 ticks. In a mixed strip only icicle cells show the drip; the pulse runs on through other kinds unseen.
- **Checked on the dev server** (RCON, a temporary command calling the item's placing code, since removed):
  - old-format cells (lower and upper attached, top/bottom pieces) load and hold
  - under a lintel: front and back strips, a third refused, each extended on its own, a star added below an icicle strip
  - breaking the middle cell: the strip below on that side dropped (icicle + star), the other side untouched, the cell above back to single; breaking the lintel gave 2 icicle items
  - a floating block wrapped all round: 4 strips under it (3 icicle, 1 star), and string lights round all 4 bottom edges (fifth refused); strips added round the corner from a top half click
  - in front of a north face: the run went round all 4 outside corners; an upright run turned onto the top edge
  - a 3-block wall: straight twice, then round the end
  - a controller linked all the corner cells (26-neighbour fill), 0 errors in the log
- **Not yet tested with a player:** the drip's look and timing, the new wire colour, how two or four strips in one cell look, clicking real hit positions for the round-the-corner rules.

### Power lines (2026-12-03, version 0.6.3)

- **XMAS power cable** (`power_cable`): a light kind (`CABLE`, id 5) with no bulbs. It places, extends, turns corners, mixes into runs, holds and drops exactly like string lights. Dark green wire (`0x24402C`), a little thicker than light wire. Original coil icon from `tools/build_textures.py`. Shift tooltip.
  - A cell with no bulbs (only cable) is never set `lit`, so it gives no light. Still 2 block states.
  - Cable cells add no bulbs, so chase order skips them.
- **Redstone dust** carries the link. The controller's fill also runs along `minecraft:redstone_wire`: from dust to the dust beside it along x or z, at the same level or a step up or down, and to light cells touching it (any of 26 neighbours). Lights and cable touching the dust join the strand. Dust only carries the link: on and off still come from the controller's own redstone input.
  - Placing or removing dust (not power changes) re-links the controllers whose strands touch that dust line, next tick, batched. Hooked with a mixin on `RedstoneWireBlock` (`onPlace`, `affectNeighborsAfterRemoval`), the mod's first. Placing lights next to dust also looks along the dust for a controller.
- **Caps:** 256 light cells (cable cells count, they're members) plus up to 1024 dust, counted separately.
- **Checked on the dev server** (RCON, a temporary placing command, since removed):
  - controller, then 20 cable cells along the top of a floor, then string lights: the lights lit (14), the cable cells unlit (0 light at the controller end)
  - breaking the 11th cable cell dropped 1 cable item; the far cable and lights left the strand and went dark; replacing it re-linked them
  - controller, 11 dust, a step up, 5 more dust, then string lights: linked and lit; removing a dust in the lower run, and later one on the upper run, unlinked them; putting the dust back re-linked them
  - 0 errors in the log
- **Proposed:** recipe shapeless string + redstone dust + copper ingot → 8 cable (early game, copper for the wire). Dust cap 1024.
- **Not yet tested with a player:** the cable's look and icon, the tooltip, the recipe in the book, big dust builds (each dust placed or removed walks the connected dust, up to 1024).

### Presents phase status (2026-12-02, version 0.5.0)

**Built:** player presents in three sizes, stockings, name-tag labels, the Christmas lock and `/xmas date`.

- **New blocks and their state counts:**
  - `small_present`, `medium_present`, `large_present`: **1 each** (9, 18 and 27 slots; boxes 8, 10 and 14 px wide). No facing: the box is square and the bow symmetric.
  - `stocking`: **4** (`facing`, away from the wall). 9 slots.
  - All four share one block entity type, `xmas:gift`: items, colour, label. Colour is drawn by a block tint read from the block entity.
- **Item data:** `minecraft:container`, `minecraft:dyed_color` and `xmas:gift_label` (to name/UUID, from name/UUID, unlock day, opened). Items stack to 1, never list their contents in the tooltip, and can't go in bundles, shulker boxes or other presents.
- **Colours:** wrapping (and stocking) colour is `minecraft:dyed_color`, set with the vanilla `crafting_dye` recipe, which keeps the items and label. Default red. The ribbon is always gold.
- **Labelling:** use a name tag renamed in an anvil to the player's name on the placed present or stocking (like naming a mob; the tag is used up). The UUID comes from the online player, or from the server's profile cache off the main thread, or from the recipient the first time they open it.
- **Opening:**
  - Unlabelled: anyone opens it (a vanilla chest screen, 1–3 rows).
  - Labelled: only the recipient, and only while it isn't locked (0.27.0: the four weeks before Christmas, or until its own date). Others see "This present is for X — no peeking!", the recipient before the day "Not until Christmas!" (action bar).
  - Opened once: it's the recipient's container from then on.
  - Looking at a labelled present shows "To: X / From: Y" under the crosshair; the item tooltip shows the same. Stockings show "X's stocking".
- **The date:** `XmasDate.today()` is the one function every lock asks (server clock and time zone). `/xmas date <MM-DD|real>` (gamemaster level) pretends it's that day this year, kept in memory.
- **Security:**
  - The block entity isn't a `Container` or `WorldlyContainer` and isn't registered with Fabric's `ItemStorage.SIDED`. Only a menu opened after the checks sees the items.
  - Clients get the colour and label, never the items.
  - Breaking drops it whole (loot `copy_components`; creative breaking drops it too, as for a shulker box). Contents never spill.
  - Blast resistance 3,600,000; in `#minecraft:wither_immune` and `#minecraft:dragon_immune`; pistons can't move it (`IMMOVEABLE`).
- **Santa hooks:** `Gifts.makePresent(size, colour, label, items)`, `GiftBlockEntity.insert(stack)`, and `StockingFiller` (no-op until Santa's phase). A label with an empty "from" reads "From: Santa".
- **Checked on the dev server** (RCON, with a temporary fake-player command, since removed):
  - Hoppers under and beside filled presents: nothing pulled, nothing pushed in.
  - `setblock … destroy`, `loot spawn … mine` and an owner's survival break: one whole present with its items, colour and label.
  - Non-owner break: no progress, block stays. Two primed TNT beside a filled present: it survived with its items. A piston didn't move one.
  - Labels: unnamed tag refused, giver relabels, others refused, giver takes the label off and gets the tag back.
  - Lock: recipient refused on 12-02, opened after `/xmas date 12-25`, then the giver was refused.
  - Stockings: naming, owner-only opening and breaking, staying up after the wall was removed.
  - The menu refuses presents and shulker boxes in its slots. Placing a present item restores its items and label.
  - `/xmas` is op-only: a data pack function using it failed to load at function permission level 1 while a level-0 command loaded.
  - JUnit: the date lock and label rules (`GiftLogicTest`). 0 errors in the log.

**Proposed** (defaults chosen while building):
- Name tags label (not anvil-renamed paper): it's what vanilla players already use to name things.
- The unlock day is the next 25 December on or after labelling. A present labelled on 26 December waits a year. (Changed in 0.27.0, see below.)
- After opening, the present stays the recipient's alone. To share it, they sneak + right-click with empty hands to take the label off, and then anyone can use it. They can also relabel it to regift it.
- Breaking: unlabelled, anyone; labelled and unopened, the giver or the recipient; opened (or a named stocking), the owner only. Ops can break any; it still drops whole.
- Stockings need a wall to hang on but stay if the wall goes, so breaking the wall can't be used to carry someone's stocking away. No Christmas lock on stockings: the owner can open theirs any time.
- Recipes:
  - Small: paper, string, paper / paper, gold nugget, paper.
  - Medium: the same with a row of 3 paper below.
  - Large: paper, string, paper / paper, chest, paper / paper, gold nugget, paper.
  - Stocking: white wool above 3 wool, in a sock shape.

**Not yet tested with a player:**
- everything drawn on the client: the models, colours (block tint and item tint), the HUD "To / From" text, tooltips and item icons
- real clicks: the chest screen, shift-clicking items, action-bar messages, creative breaking, the name tag being used up in survival
- placing a stocking against each wall direction, and the dye recipes in a crafting table
- a known gap: a recipient's hacked client could read a labelled present's items while it's in their own inventory (the item carries `minecraft:container`)

### Santa's gifts status (2026-12-02, version 0.6.0)

**Built:** the seen-player record, Santa's gifts and their delivery, stocking filling, and `/xmas santa`. No new blocks or block states (stockings gained a server-side ticker only).

- **Saved data:** `xmas:santa` (`world/data/xmas/santa.dat`, 26.3 `SavedDataType` through `server.getDataStorage()`):
  - each player's last-seen day and name
  - per Christmas: who was seen in the window, who has had a gift generated, who claimed it, whose stocking was filled
  - unclaimed gifts (the wrapped present item, with its year)
- **Seen:** on join and every 30 s while online. A day from 18 to 25 December counts for that year's Christmas.
- **Generated:** every 30 s (and on each join) in the season, each player due gets one gift from `data/xmas/loot_table/santa_gift.json`. It's wrapped in a small present in a random colour (the default red or any of the 16 dye colours, from 0.6.2; was red, green, blue, gold, purple or white), labelled To: the player, From: Santa (blank "from"), and unlocked from 25 December, so it opens straight away. The pure rules (`SantaRules`, `SantaLedger`) have JUnit tests: the window and season across the new year, and once per year.
- **Delivered:** on join and every 30 s, to online players with gifts waiting:
  - Santa looks for the nearest **potted** tree (a frozen root log on a `tree_pot`) within 48 blocks, through the block entities of loaded chunks nearby.
  - The present goes on free ground round the pot (air or replaceable, no fluid, a sturdy block below), nearest ring first (up to 3 out, at the same level or one up or down).
  - Otherwise, after 2 minutes online, it goes into the inventory (dropped at their feet if full). Either way a chat message tells them.
  - A gift is only marked claimed once it's placed or handed over.
- **Stockings:** a named stocking checks every 10 s. In the season, if its name (UUID, or the name last seen) is a player seen in the window and no stocking of theirs has been filled this year, it gets 2–3 treats from `data/xmas/loot_table/stocking.json`, plus a 1 in 10 chance of coal. Items that don't fit are left out.
- **Commands** (gamemaster level):
  - `/xmas santa status`: this Christmas's seen players, gifts wrapped, waiting and claimed, and stockings filled.
  - `/xmas santa presents [players]` (owner, 2026-12-23; 0.12.0): leaves just the three presents, now, using nothing up.
  - `/xmas santa test [players]` (0.10.0): a pretend visit on any date, as often as wanted, that uses nothing up (see below).
  - `/xmas santa run`: wrap this year's gifts now, whatever the date, and deliver to online players near trees.
  - `/xmas santa reset`: forget this year's gifts (unclaimed ones included) and stockings. Who was seen stays.
- **Checked on the dev server** (RCON, with a temporary fake-player command, since removed):
  - Seen on 12-17 (not counted), 12-20 and 12-25 (counted): 3 gifts wrapped.
  - A fake player 3 and 42 blocks from a potted tree: presents placed round the pot with the right label and contents.
  - 140 blocks away: nothing at 2399 ticks online, into the inventory at 2400.
  - `run` again, and on 12-26 with a newly seen player: 0 new gifts.
  - Stockings: one of two named "Alice"/"alice" filled; "Carol" (seen on the 17th) not.
  - After a restart, 3 waiting gifts were still there and were delivered with their items, including with the date back to real (12-02).
  - 200 rolls of `santa_gift`: 20 coal (10%), the rest spread over the list. 0 errors in the log.

**Proposed** (defaults chosen while building):
- The window is 18–25 December (the 7 days before, plus the day). Gifts are generated and stockings filled any time from 25 December to 6 January, so a server that's down on the day still delivers. Unclaimed gifts wait for ever, one per player per year.
- The tree is the nearest potted tree within 48 blocks of the player, not one they placed. With none after 2 minutes online, the gift goes to the inventory. Wild radiatas don't get gifts yet (decorated wild pines are phase 8).
- **Santa's gift list, up to 0.11.0; replaced by the three presents of 0.12.0 below** (owner, 2026-12-03: "rarer, things like netherite armour, smithing templates, shulker box"). One item; weights out of 100:
  - coal 9
  - netherite helmet, chestplate, leggings, boots: 4 each (16)
  - netherite sword, pickaxe, axe, shovel: 3 each (12)
  - netherite upgrade template 8, netherite ingot 4
  - rare armour trims, 1 each (14): silence, ward, eye, vex, spire, rib, snout, tide, wayfinder, host, raiser, shaper, flow, bolt
  - shulker box, 1 each of the plain one and all 16 colours (17)
  - diamonds (5–10) 4, enchanted golden apple 4, totem of undying 3
  - elytra 2, heart of the sea 2, trident 2
  - sniffer egg, Pigstep and Otherside discs: 1 each
  - Netherite armour and tools come enchanted as from an enchanting table at levels 20–30, from `#xmas:santa_enchantments`: the vanilla table set written out, so no curses, no Mending and no XMAS enchantment. Checked: 162 rolls gave 38 enchanted items, none with those.
- **Stocking list** (2–3 rolls): cookies, sweet berries, glow berries, pumpkin pie, honey bottle, apples, gold nuggets, firework rockets, snowballs, a candle, an emerald. Plus coal, 1 in 10.
- One filled stocking per player per year, however many they hang. This stops farming by hanging many, or by breaking and rehanging.
- Up to 0.11.0 Santa's present was a small one. Only the recipient (or an op) can break one.

**Not yet tested with a player:**
- a real login: the join hook, chat messages, the sound and snowflakes, the 2-minute timer from a real login
- opening a Santa present and a filled stocking in game, and how the presents look round a real potted tree
- worlds with many block entities near the player (the tree search walks the loaded chunks within 48 blocks every 30 s, only for players with a gift waiting)

### Hung items and candy canes status (2026-12-07, version 0.7.0)

**Built:** hanging any item on radiata needles, and the candy cane.

- **Hung item** (`xmas:hung_item`): an entity, like an item frame (Minecraft's `BlockAttachedEntity`, the base of fence lead knots). It stores the needle block, the hook (north, south, east, west or down) and one item. No block states and no block entity: the needles stay ordinary needles.
- **Hooks:** a side hook sits at 10/16 of the face's height, a little out from the face; the bottom hook at the centre underneath. The item hangs into the next block space, which must have no collision. Every 5 seconds (vanilla's check for hanging things) an item whose needles have gone, or whose space has been filled, drops.
- **Hanging:** right-click needles holding any item hangs one of it (`#xmas:ornament_hosts`, the radiata needles). **Sneak + right-click** does what the item normally does, so blocks can still be placed against a tree. The XMAS lights and power cable keep their own use on needles. A taken hook or no room says so on the action bar.
- **Taking it down:** hit it, like an item frame (creative: no drop).
- **Drawing:** the item is drawn as in an item frame (fixed view) at 0.42 scale, under a short gold thread, facing out from the tree (under the block: turned to a random eighth). Sway: two slow swings of about 5 and 4 degrees on the item's own phase, worked out on the client. A candy cane has no thread and hangs by its crook.
- **Candy canes** (0.7.1): `candy_cane` (sweet berries, red), `glow_candy_cane` (glow berries, orange), `chorus_candy_cane` (purple), `watermelon_candy_cane` (melon slice, pink), `sour_apple_candy_cane` (apple, green). a shaped recipe in the cane's shape makes 4 (owner, 2026-12-07): `SF` / `FS` / `S` (S sugar, F the fruit); food as a cookie (2 hunger). Original 16x16 icons: a round crook, white and coloured diagonal stripes.
- **Glow berry cane's light** (proposed): items can't give off light by themselves, so hung on a tree it puts an invisible `minecraft:light` block (level 10) in the space it hangs in, and removes it when taken down (unless another glowing cane shares the space). The 5-second check puts it back if it goes. On the tree it's also drawn full-bright. In the hand or on the ground it doesn't glow.
- **Proposed** (defaults chosen while building): when an XMAS axe takes a whole tree, its hung items drop within 5 seconds (they aren't carried with the tree).
- **Tested** on the dev server: items hang at the right points, drop when their space is blocked or the needles go, and survive a restart. Not tested yet: how they look and sway in game, and hanging by right-click (both need a player).

### Potted fir status (2026-12-07, version 0.8.0)

**Built:** the scaled-down potted Christmas tree, and hanging items on its branch tips.

- **Size:** `1 + round(chopped height / 4)` blocks, from 2 to 6 (a 4-block sapling tree makes 2; a 20-block wild one 6) (**proposed**).
- **Shape** (`FirTree`, deterministic from the tree's seed and size, so server and client agree without sending it): tiers every 0.4 blocks from 0.3 up; the bottom tier reaches `0.45 + 0.2 x size` blocks (0.85 to 1.65), shrinking to about 0.2 at the top; 4 to 12 branches per tier, alternate tiers turned half a step, each drooping by `0.1 + 0.08 x length`. A thin needle leader at the top. 37 hooks on a 2-block tree, 91 on a 4-block one, 148 on a 6-block one.
- **Blocks:** a column on the tree pot: `christmas_tree` (the base, with a block entity holding the Christmas tree item's data) and `christmas_tree_part` above it. Both invisible (the base's renderer draws the whole tree); the outline is a narrow column for aiming and breaking, collision just the trunk. The column must be free to place it; branches may reach over neighbouring blocks.
- **Breaking** any part breaks the whole tree, which drops as the same Christmas tree item (its data copied from the block entity). The pot stays. Hung items drop within 5 seconds.
- **Drawing:** a block entity renderer: a bark trunk, and each branch as three tapering needle boughs (radiata needle and log textures). Static, drawn up to 96 blocks away.
- **Hanging:** right-click with any item while aiming at a branch tip (within 0.3 blocks of your look, within reach; it works in the open air as well as on the tree) hangs one there. The nearest free tip along your look wins, and a tip in front of a block you click beats the block. Hung items on the fir are smaller than on needles (0.3 scale, a 0.07 thread), because the tiers are close together. They face out from the trunk.
- **Santa** leaves gifts under the potted fir as he did under the full-size potted tree (older full-size potted trees still count).
- **Tested** on the dev server: hooks at the right places, items survive a restart, breaking the tree gives back the same item and drops the hung items, the pot stays. Not tested yet (needs a player): how the tree looks, placing it with the item, and aiming at tips.
- **Open:** a tree-top star hook (stars come with phase 4's ornaments).


### Release test (2026-12-22, version 0.8.1)

0.8.0 was tested with a real client joined to a separate dev server, by real clicks, alone and then alongside The Farm's Sorting Pipes, Mob Breeder, Lures and Polymer.

- **Fixed in 0.8.1:**
  - Aiming at the potted fir could hang an item on the back of the tree, out of sight. Tips whose branch points away from the player are now skipped, unless the player is above the tree.
  - On a server that doesn't check accounts (offline, LAN), a label for an absent player was changed to a lower-case name with a made-up id, which would have locked the real player out. The lookup is now only done when the server checks accounts.
- **Works:**
  - planting a tree, and refusing without room; chopping with the XMAS axe (1 durability, no stray drops); a log build breaks normally
  - the fir: placing, looks, breaking it (same tree back, hung items drop, pot stays)
  - hanging on the fir and on needles, taking down, the glow cane; eating a candy cane
  - string, icicle and star lights, the controller link, power on and off, all five patterns both ways
  - presents: storing, labels, the Christmas lock, refusing others, taking the label off, breaking with contents, dyeing with contents
  - stockings: hanging, naming, filling; Santa's gift under the fir, on login, and into the inventory with no tree; saved over a restart
  - about 960 lit bulbs in view: about 197 fps against 290 without; server 1.2 ms a tick
- **Not tested:** two real players at once, the enchanting table and librarian screens, wild trees up close, the sway and drip in motion, sounds.

### Small tree status (2026-12-23, version 0.8.2)

- **Why:** used on soil, the item regrew the full-size pine; only a tree pot gave the small one, and that could be 6 blocks high.
- **Placing:** on any block with a solid top, or a tree pot, the item makes the fir (`FirTree.BLOCKS` = 3). Sneaking where a sapling could grow plants the full-size, growing tree as before.
- **Size:** 3 blocks high, within a 3 x 3 space (branches reach about 1.2 blocks), so it needs one block between it and each wall to keep every branch clear.
- The item still remembers the tree it was cut from ("Cut from a 16-block pine"), and breaking the small tree gives the same item back.
- **Santa** also leaves gifts beside a small tree with no pot.
- **Tested** with a real client: in the corner of a room, on grass, in a pot, sneak-planting, hanging items, breaking it (tree and hung items drop), Santa's gift.

### Thicker small tree (2026-12-23, version 0.8.3)

- **Owner:** the small tree was too sparse; Christmas trees are usually seen as thicker (shown photos of full, cone-shaped trees). Only the small tree changed; the full-size pines are untouched.
- **Look** (`ChristmasTreeMesh`): a dark leafy core so nothing shows through, tiers of boughs with side twigs every 0.19 blocks, and the hook branches reaching slightly further. The cone has fuller sides and narrows to a point. No bare trunk shows.
- **Colour:** its own lighter needle texture, `textures/entity/fir_needles.png`, made from the pine's by `tools/fir_needles.py`. Boughs go from dark inside to bright at the tips.
- **Hooks:** same six tiers, 0.4 blocks apart, but the branches reach a little further in the middle, so hooks moved slightly from 0.8.2. Hung items sit 0.08 blocks out from the tip so the needles don't cover them.
- **Cost:** the shape is worked out once per tree and kept; about 0.3 ms a frame per tree in view (28 trees: about 82 fps against 260).
- **Tested** with a real client: in a room, on grass, in a pot, ten hung items all in view, breaking it.

### Candy cane powers (2026-12-23, version 0.9.0)

- **Eating:** all five powers are level 1. Canes can be eaten on a full stomach (a cookie can't) and still fill 2 hunger. Another cane of the same colour restarts the time and doesn't make it stronger; different colours run together. Regeneration heals 2 hearts over its 10 seconds.
- **Tooltip:** the power and its time are always shown, in blue as on a potion.
- **Tested** on the dev server with a simulated player: eating each cane when full and when hungry, eating a second one part-way through, the power running out, all five at once. `CandyCaneTest` checks the powers and times.
- **Not tested:** eating one and reading the tooltip in a real client.

### Glowing baubles and the Santa test command (2026-12-23, version 0.10.0)

- **Baubles:** 16 items, `<colour>_bauble`, one per stained glass colour (plain glass makes none). A flat icon in the inventory, a small round ball with a gold cap when hung, held or dropped. Hung on the small tree or on needles, each is drawn full-bright and lights its space like a torch (level 14; the glow berry cane stays at 10). In the hand or on the ground a bauble gives no light.
- **Shared light:** where glowing items share a space the brightest wins, and taking one down turns the light down to the next.
- **Lowest hooks:** anything hung on the small tree now hangs from at least 0.36 blocks up. The lowest branches droop to the floor, and items there went through it.
- **`/xmas santa test [players]`** (ops): straight away, on any date, leaves the three presents under the nearest tree in range (in the inventory at once if there's no tree or no room), openable at once, and fills the player's named stockings within 48 blocks. Nothing goes in the ledger, so their real gift and stocking still come at Christmas. `run` is different: it uses up the year's real gift.
- **Tested** with a real client: crafting, hanging by hand on the small tree and on needles, 40 baubles on one tree at night, taking one down (light goes), a restart; test visits with a tree, with none, repeated, someone else's stocking left alone, opening the present, the ledger untouched.
- **Not tested:** two real players at once.

### Santa's fly-over (2026-12-23, version 0.11.0)

- **When:** on 25 December, each in-game night has a 1 in 3 chance (**proposed**) of one fly-over, at a random time between 13000 and 22000. While an op pretends it's the 25th (`/xmas date 12-25`) he comes every night, 10 seconds after dark. `/xmas santa fly` sends him at once on any date; `/xmas santa test` does too, with the present and stockings.
- **Look** (`SleighModel`): Santa waving from a red and gold sleigh with a sack of presents, eight reindeer in pairs and Rudolph in front with a glowing nose, and a trail of gold and white stars. Boxes in code, one grey texture (`felt.png`) tinted.
- **How:** the server sends each Overworld player one small packet (`xmas:santa_flight`, a seed). Each client draws him for 24 seconds on a straight line past its own player, 22 blocks up (14 above any hill) and 30 to one side. Everyone sees the same direction at the same time. No entity, nothing saved.
- **Bells:** `santa.sleigh_bells`, made by `tools/build_sounds.py`, from the direction of the sleigh; full volume within 35 blocks, silent by 135.
- **Mobs:** while he's over, hostile mobs within 48 blocks of a player forget their targets and run from the nearest player; slimes, ghasts and phantoms are pushed away. Then they go back to normal. Not bosses (`c:bosses`), animals or villagers. A slime that touches you still hurts, and a creeper lit with flint and steel still goes off.
- **Tested** with a real client: the flight and its look, the bells streaming, `test` and `fly`, a pretend Christmas night; zombie, husk, skeleton, creeper, spider, witch, pillager, enderman, slime, magma cube, ghast and phantom all fled, while the cow and villager stayed; a zombie attacked again afterwards. `SantaNightTest` checks the nightly chance.
- **Not tested:** two real players at once; how the bells sound to a person.

### 0.12.0: three presents, the Christmas list, baubles anywhere (owner, 2026-12-23)

**Decided by the owner:**
- **Baubles hang like lanterns**, under other blocks as well as on trees and needles.
- **Three presents each from Santa**: a large, a medium and a small, so the presents are more varied and more show under the tree, even in single player.
  - Large: a high-level item with several high-level enchantments (level 3 or 4).
  - Medium: something unusual, such as a totem of undying or an armour trim.
  - Small: something like a few potions or a diamond block.
- **Christmas list**: one game item per line. A line that names an item is black, one that doesn't is red. Santa picks one thing from it at random.
- **`/xmas santa presents`**: a command that just leaves the presents, for testing.

**Proposed** (defaults chosen while building):
- Only baubles hang under other blocks, wherever a lantern could (stone, fences, glass, chains). Other items still need a tree or needles.
- Large (`santa_large`): diamond (about half) and netherite (1 in 3) armour, tools, swords and spears; also bows, crossbows, tridents, maces and fishing rods. Enchantments that stop below level 3 (Silk Touch, Flame, Punch...) are at their highest. No Mending or curses.
- Medium (`santa_medium`): totem, rare trims, netherite upgrade, shulker boxes, enchanted golden apple, netherite ingot, elytra, heart of the sea, sniffer egg, rare discs, wither skeleton skull.
- Small (`santa_small`): 2-3 potions; blocks of diamond, emerald or gold; golden apples; ender pearls; bottles o' enchanting; golden carrots; coal 8 in 100 (only the small present can be coal).
- The wish is **extra**: one of the item, in the large present with the gear. An enchanted book comes with enchantments on it.
- Recipe: paper + red dye. Ten lines. Only its author can change it. (Closing it sent it to Santa in 0.12.0; since 0.13.0 it has to be posted.)
- Capitals, spaces, "armour" and "grey" don't matter, and item ids work. For a name several items share ("Music Disc") Santa picks any of them; "music disc cat" asks for one.
- **Orange** lines name something Santa can't bring: `#xmas:not_from_santa` (bedrock, command blocks, spawners, plain potions...) and all spawn eggs.

### 0.13.0: North Pole letterbox, holly wreath, fuller sapling (owner, 2026-12-23)

**Decided by the owner:**
- **A North Pole letterbox**, used to post a Christmas list to Santa.
- **A holly wreath that hangs on doors** and stays on the door as it opens and closes.
- **The sapling's icon was too wiry**: redrawn as a solid, three-tiered little pine (icon, planted and potted alike).

**Proposed:**
- Posting is what sends a list: right-click the box with it. Writing it isn't enough. The paper goes in the box; the newest list posted counts, even if the paper was posted by someone else for them.
- A list with nothing on it that Santa can bring isn't taken. An empty hand tells you whether he has your list.
- Recipe: 5 iron ingots, a snowball and red dye. Needs a pickaxe to break quickly, drops itself.
- The wreath is an entity tied to the door's lower half and one side of it (front or back, so a door can have two), drawn from the door's state each frame. Any door, iron ones included. Right-clicking it works the door; hitting it takes it down; it drops when the door goes.
- Wreath recipe: 4 leaves (any), 3 sweet berries, 1 red dye.

### 0.13.1: wreaths on any block (owner, 2026-12-23)

- **Decided by the owner:** a wreath can hang on any block, not only doors (which stay as they were).
- **Proposed:** on the four sides, on the block's actual surface (so it sits right on fences, walls and slabs). Not on things you can walk through (flowers, torches). It drops when the block goes or a solid block covers it. A block that does something when clicked still does; sneak to hang a wreath on it.

### 0.13.2: mod icon (owner, 2026-12-24)

- **Decided by the owner:** the icon is a lit, snowy Christmas tree with a star and three presents, Santa's sleigh crossing the moon behind. Nothing else changed.
- Drawn by `tools/draw_icon.py` (original art). `art/icon.png` is the 1024 px master; the mod ships the 512 px one, `assets/xmas/icon.png`.

### 0.14.0: stars for the top of the tree (owner, 2026-12-24)

**Decided by the owner:**
- Stars go on top of the tree. **One recipe layout** for all (` M ` / `MGM` / `M M`, glowstone dust in the middle, makes 1): iron, copper, gold, diamond, emerald, lapis lazuli, amethyst, redstone, quartz, netherite, prismarine, ice, glass (and the 16 stained ones), and every wood including radiata. The **radiant star** is gold round a Nether star, with **slowly turning rays of light**.
- **Speckled stars:** an iron, gold or copper nugget, redstone, lapis, emerald, diamond or amethyst in the empty bottom square. Any star, any speckle (except its own material).
- The expensive stars have some kind of power.

**Proposed (the powers):** from the top of a tree only, for every player within 16 blocks, as a beacon does.
- Diamond: Resistance. Emerald: Hero of the Village (cheaper trades). Netherite: Fire Resistance. Radiant: Regeneration, and every 2 s it strikes the nearest 3 hostile mobs it can see within 12 blocks (4 damage). Named mobs, and endermen and the like that aren't after anyone, are left alone.
- Level 1, not enchantments: no choices to make, and the material tells you what it does (the tooltip says so too).

**How it's built:**
- A star on top is a `HungItem` on the special hook `FirTree.TOP`, so it's saved, dropped and lit like other ornaments. Right-click anywhere on a tree with a star: it goes on top while that's free; after that, on the branch aimed at.
- Its middle is at 2.7 blocks, inside the tree's 3, so it fits under a 3-block ceiling. Its light goes over the tree, or beside the top block under a ceiling. The tree is drawn cut off at 2.5 when it has a star.
- 44 star items; the speckle is a component (`xmas:speckle`) drawn as a second model, and all speckled crafting is one recipe (`SpeckledStarRecipe`), so it isn't in the recipe book.
- `TreeStar` draws the halo, glints, embers and rays. The `eyes` render type is used for light: the dragon's rays write depth and cut holes in clouds.

### 0.15.0: hot chocolate and marshmallows (owner, 2026-12-24)

**Decided by the owner:** hot chocolate, and marshmallows that are part of its recipe.

**Proposed:**
- Marshmallow: 2 sugar and 1 bone meal (for the gelatine) make 3, in any arrangement. A quick sweet that can be eaten when full.
- Hot chocolate: `MMM` / `CLC` / `BBB` (marshmallows, cocoa beans either side of a milk bucket, glass bottles) makes 3; the bucket comes back.
- Drinking it fills 6 hunger, gives Absorption I (2 extra hearts) for 2 minutes, thaws the drinker (`HotChocolateItem`) and leaves the bottle. Stacks to 16, like honey.

### 0.16.0: mugs (owner, 2026-12-24)

**Decided by the owner:**
- Hot chocolate goes in a mug, with XMAS themed mugs to go with it (Santa, reindeer, snowman, Christmas tree, candy cane: "I love the designs").
- Ceramic mugs in **every dye colour**, white inside and coloured outside, made of **clay and dye**.

**Proposed:**
- `CDC` / `CCC` (5 clay balls, 1 dye) makes 3; without the dye, 3 plain clay mugs. The designs are painted on a plain mug: Santa red and white dye, reindeer brown and red dye, snowman a snowball and a carrot, tree blue and green dye, candy cane a candy cane.
- Mugs replace the glass bottles of 0.15.0: three of a kind in the batch recipe, or one mug with 1 marshmallow, 1 cocoa beans and a milk bucket, so different mugs can be filled.
- You keep the mug. The effects are those of 0.15.0. Items only: a mug can't be set down on a table.
- Each mug and each full mug is its own item (`ModItems.MUGS`, `HOT_CHOCOLATES`); `xmas:hot_chocolate` is the plain clay one.

### 0.16.1: lights are clear when they're off (owner, 2026-12-24)

- **Owner:** lights shouldn't go black when they're off; they should be clear.
- An unlit bulb is clear glass with a hint of its colour (`LightsModel.glass`, translucent, in the chunk mesh). While lit, the mesh has only the wire and `LightsRenderer` draws the bulb, blending from that glass to the full colour (`LightsModel.lit`); drawn in both places, the glass washed the colour out.
- A pattern's dimmed bulbs (`Pattern.scale`) keep their colour and lose alpha, so twinkle, fade, chase and the icicle drip go clear, not dark.
- Icicle wire is pale (`0xB8C4CE`; dark grey since 0.6.2 to hide against black bulbs), and icicles glow a little more between drips (0.35, was 0.1), so lit ones don't look switched off.

### 0.17.0: treats left out for Santa (owner, 2026-12-24)

- **Owner:** leave out a mug of hot chocolate, and plates of cookies and carrots, for Santa and his reindeer.
- **Setting down (proposed):** any mug stands on a block: right-click an empty one, sneak + right-click a full one (right-click still drinks). Empty hand picks it up. A new **plate** (three clay balls in a row make two) holds four cookies or carrots (`xmas:santa_treats`); empty hand takes one back.
- **Santa (proposed):** when he puts presents under a tree, everything left out within 8 blocks of it is finished: the hot chocolate leaves its empty mug, the plate only crumbs, and the player gets a thank-you line for him and one for the reindeer. No reward. `/xmas santa presents` and `test` do it too. Presents that go to the inventory (no tree) don't.
- **How:** two blocks with one state each (`set_down_mug`, which has no item, and `plate`) sharing `TreatsBlockEntity`. `TreatsRenderer` builds the mug from its own icon's pixels, so a new mug needs no extra art.
- Hot chocolate gives its mug back in `HotChocolateItem.finishUsingItem`, not with `use_remainder`: the game applies that component when an item is set down too, which gave a free mug.

### 0.17.1: patterns you can see, taller marshmallows, a wider search for treats (owner, 2026-12-24)

- **Owner:** marshmallows in a set-down mug were too low to see; the clear bulbs of 0.16.1 were so white that chase and fade barely showed. The pale wire can stay, the bulbs can't be that colour.
- An unlit or dimmed bulb (`LightsModel.glass`) is now a deeper shade of its own colour, nearly solid: icicles ice blue, warm white amber. This replaces the clear glass of 0.16.1. Still never black.
- Icicles follow every pattern: chase and twinkle light whole icicles (they were ignored before), and fade uses the full range. The drip runs only under steady and rainbow, and rests at 0.6 (was 0.35), so steady looks on.
- Marshmallows stand about 1.5 pixels above the rim.
- Santa looks for treats within **16** blocks of the tree (was 8): the owner's own bench, inside the house by the tree, was 9 away.

### 0.17.2: Santa looks two chunks out (owner, 2026-12-24)

- **Owner:** Santa looks for treats within a radius of 2 chunks: 32 blocks from the foot of the tree he leaves presents under (was 16), in loaded chunks. The plate's tooltip says so.

### 0.18.0: the town light switch-on (owner, 2026-12-24)

- **Owner:** build the light switch-on: controllers across the server that all light up together at a set date and time.
- **Town Light Switch (proposed):** a candy-striped post with a big red button (stone button, two red dye, a light controller, three iron ingots). Its screen sets the day and time, switches on now, cancels, or switches off. There's one set of town lights per server, however many switches are placed, and anyone who can use the block can use it.
- **Joining:** right-click a controller with glowstone dust (kept) to join or leave, at any distance and in any dimension. A joined controller is on while the town is, or while it has a redstone signal. Breaking it takes it off the list.
- **The ceremony:** chat messages an hour, ten minutes and one minute before; a ten-second countdown on every player's screen; then the light spreads out from the switch at 2 blocks a tick (all on within 5 seconds) with a bell and fireworks over the switch. "Switch on now" has the same countdown, and replaces any time that was set.
- If the server was off at the time, the lights come on quietly when it starts (more than a minute late: no ceremony).
- **Always the server's real clock**, never `/xmas date`, so pretending it's Christmas doesn't set it off. Ops: `/xmas lights on|off|cancel|status`.
- **How:** `TownLightsData` (saved with the world) holds the joined controllers, on/off and the time. Controllers check it every tick, so ones in unloaded chunks catch up when they load. No new block states.
- First build with the name Christmas Eaves in game.

### 0.18.1: fireworks clear the roofs (2026-12-24)

- The switch-on's rockets start above whatever stands there (`MOTION_BLOCKING` height), not beside the switch. Under an eave they went off at once, and a firework hurts anyone within 5 blocks. None in dimensions with a ceiling.

### 0.19.0: snow people (2026-12-24)

Owner: see the snowmen entry above. The rest was my choice, for the owner to confirm or change:

- **Building:** two snow blocks stacked, air above and no other snow block beside them (so snow walls are safe). Coal (or charcoal), a carrot and two sticks go on in any order. That makes the `snowman` block (2 states: half; parts and facing in the block entity). Without a hat it stays as an ornament; breaking it gives everything back.
- **Hats:** Snowman's Top Hat (` W ` / ` R ` / `WWW`: black wool, red dye) and Snow Woman's Bonnet (` F ` / `WWW`: pink wool, poppy). A hat named on an anvil names the snow person. Sneak + empty hand takes the hat off, and it's a still snowman again.
- **Alive all day,** not only at night, as the window peeking and waving only make sense then.
- **Guarding:** 60 health, 8 damage plus Slowness II for 3 seconds, within 32 blocks of where it was built. Attacks hostile mobs but not creepers, as iron golems do. Never attacks players, villagers or golems, even if hit. A snowball heals 5. It doesn't melt or despawn; it drops its hat, parts and some snowballs.
- **Waving:** at a player or villager it can see within 8 blocks, once a minute each.
- **Peeking (`PeekInWindowGoal`):** every 20 to 60 seconds it picks someone under a roof within 24 blocks. A window is glass one block above its feet, with open sky outside (or eaves up to three deep), a roof inside, and a clear view of the person. It walks up, looks in for 6 seconds and waves. Higher windows can't be reached.
- The still block and the living one share a model, `SnowPersonModel`.

### 0.19.1: rounder snow people (2026-12-24)

- Owner: bodies "a little more rounded like the baubles", to tell them from vanilla snow golems. Each of the three snowballs is now the baubles' ten overlapping boxes, scaled; the scarf is rounder and the hats sit down over the head. Size, hitbox and behaviour unchanged.

### 0.20.0: inflatables (2026-12-24)

Owner: lawn ornaments of vanilla mobs and some Christmas ones (Santa, reindeer, sleigh, creeper, zombie, witch, dolphin, ghast, blaze, piglin, pig, sheep); if it's easy, any mob, inflatable, in a few sizes for mini scenes, glowing or a bit bouncy. "The issue there is how to get the right recipe for each." My answers, for the owner to confirm or change:

- **One recipe for every mob:** a Blank Inflatable (`WWW` / `WSW` / `WGW`: 7 white wool, slimeball, glowstone dust; makes 2). Use it on a mob within 24 blocks and it takes that shape. The mob isn't touched. Only what can't be pointed at has its own recipe, from a blank one: Santa (red and white wool), reindeer (brown wool, carrot), sleigh (red wool, chest).
- **Copied:** type, variant, colour, baby, villager job and so on (`Inflatable.LOOKS`), not armour or held items. Not the ender dragon (`#xmas:not_inflatable`).
- **Sizes:** 0.5, 1, 2 and 4 blocks along the longest side as drawn (`Measure`; hitboxes are no guide). Empty hand changes it, sneak + empty hand switches the glow (light 10). Kept when broken.
- **One block each** whatever the size, so big ones can overlap other things. 2 states: lit; shape, size and facing in the block entity.
- **Bounce:** the block's bounce restitution is 0.8, and landing doesn't hurt. Landing or hitting it sets it wobbling.
- Drawn by the mob's own renderer from a client-only copy, 15% wider than life. A mob that can't be drawn shows as nothing and logs a warning.
- **Not built, suggested:** Santa hats on any inflatable; elf, gingerbread man, penguin, nutcracker and snow globe shapes; deflating without redstone power, or joining the town light switch-on.

### 0.21.0: mini scenes, players, popping (2026-12-24)

Owner: inflatables should overlap on the same block so mini scenes are more dynamic; inflatables of other players; "they should pop when shot with an arrow". My choices, for the owner to confirm or change:

- **Up to 12 on a block** (`Placed`: shape, x/z in pixels, one of 16 directions). Mini and small ones stand exactly where clicked; medium and large in the middle, unless they're joining others. Clicking the side of one puts the next beside it. Resizing, glow and breaking act on the one looked at; the block's light is on if any glows.
- **Size in hand:** using one in the air changes its size.
- **No loot table:** each drops as itself from `getDrops`. Breaking one of several puts the rest back after the break event, so claim protection still decides.
- **Players:** a vanilla mannequin with their profile. Copied from a player in sight (the skin they have then), or by name from a blank renamed on an anvil (their current skin). Anyone can be copied, without being asked. Unknown names look like Steve.
- **Popping:** any arrow or trident, including at the parts of a big one outside its block (by its hitbox shape, scaled). Leaves a blank inflatable, so the shape is lost but not the materials. Obeys the `projectiles_can_break_blocks` rule and whether the shooter may build there.
- Fixed from 0.20.0: using the last blank at a distance lost it. Old inflatables load as they were.

### 0.22.0: giant candy canes, decorated wild pines, inflatables that react (2026-12-24)

Owner: "do the last two" (the two pieces of this design not yet built), and inflatables should bounce and wobble when a player walks into them or hits them with anything but an arrow or trident. My choices, for the owner to confirm or change:

- **Inflatables:** they rock away from whoever walked into them, punched them or threw something at them, then settle. This includes the parts of big ones outside their block. Standing against one doesn't keep setting it off; walking through a big one does. Fixed: large Santas, reindeer and sleighs could only be shot in their lower part.
- **Giant candy cane:** 3 blocks, one per flavour, 4 candy canes in the shape of a cane. The crook points right for whoever places it and takes no block. Glow berry gives light 12. 12 states (part, facing). The model is generated in `tools/build_data.py`: eight-sided, with stripes that carry on round the bend.
- **Decorated wild pines** (`WildPines`, §6): 25 December to 6 January, 1 pine in 25 of those 9 to 14 blocks high, never two within 128 blocks. Decorated while nobody is within 40 blocks. "Wild" means its chunk has had players near it for under 30 minutes in all, so planted trees at home are left alone. Existing pines count, not only newly explored land.
  - A gold star, baubles and candy canes, and three unlabelled presents: one filled like Santa's small present, two like a stocking.
  - It stays decorated and stops growing. `/xmas pine` (ops) decorates the nearest one on any date.
- **Stars on full-size pines:** needed for the above, so players can do it too (the top face of needles; hook `UP`).
- **Small mob, reindeer and Santa ornaments** (§4): covered by hanging an inflatable on the tree.
- With this, everything decided in §1 to §6 is built.

### 0.22.1: a tab for the inflatables (2026-12-24)

Owner: a creative tab of their own with all the inflatables, so the Christmas tab isn't so full. It has the blank one, Santa, the reindeer, the sleigh and the snowman, then every mob by name. It fills itself from the mobs that have spawn eggs (plus the illusioner), so other mods' mobs appear too. Also: the power cable has its name and hints back, lost from the language file in 0.7.0.

### 0.23.0: garlands and tinsel (2026-12-24)

- **Pine garland** (needles and holly berries) and **gold, silver and red tinsel** run along block edges with the same placing rules as string lights: swags along top edges, straight along the floor and upright, and round corners.
- They're a layer of their own in the light cell (`trims`, 4 bits an edge, beside the lights' `edges`), so one edge can have garland and string lights: the wire is hidden and the bulbs follow the swag. Using either on the other puts it on that same edge first. Still 2 block states.
- A cell with only garland or tinsel isn't part of a controller's strand: it doesn't carry the link or count towards the 256.
- Tinsel's glints are an animated texture (8 frames), so nothing is ticked or sent.
- **On the small Christmas tree** they wind round in a spiral (`TreeRope`). A tree takes any two kinds; a third replaces the older one, which is given back. Sneak + right-click with an empty hand takes the last one off, and they drop when the tree is broken.
- **Proposed recipes:** 3 radiata needles over string, sweet berries, string gives 6 garlands; string and 3 gold nuggets gives 4 gold tinsel; string and 3 iron nuggets gives 4 silver; the same with red dye gives 4 red.

### 0.23.1: tilting stockings (2026-12-24)

Owner: hung stockings can be turned in steps, so players can line them up. Sneak + right-click the sock with empty hands turns it 15 degrees about the loop it hangs by, up to 45 degrees either way (`StockingTilt`). The angle is block entity data (still 4 block states), and the chunk mesh turns the ordinary model (`StockingModel`). Only those who may open the stocking can turn it. Taking the name off, the same click before, is now on the white cuff. The angle isn't kept when the stocking is taken down.

### 0.23.2: full stockings (2026-12-25)

Owner: stockings should look full once Santa has filled them. A stocking with anything in it is plumper, with a parcel, a teddy and a candy cane out of the top (`stocking_full` model), and goes flat when it's emptied. It's the same few toys whatever is inside: clients are only told that it isn't empty. No new block states.

### 0.23.3: labelling in an anvil (2026-12-25)

Owner tried a stocking and a name tag together in an anvil, so that now works: type the player's username (or use a tag that already has it) and the stocking or present comes out labelled, for one tag and one level. The same rules as labelling a placed one; anything that isn't a player's name, or a gift that's someone else's, gives no result. Labelled for someone offline, the server looks up who they are when it's placed. A renamed tag on a placed one still works.

### 0.24.0: Santa hats and Christmas jumpers (2026-12-25)

Owner asked for hats and jumpers; the details are proposed.
- **Santa Hat:** ` W ` / `RRR` / `WWW` (white and red wool). No armour texture: the item definition shows a 3D model in the `head` display context and a flat icon everywhere else, so it needs no client code and fits players, armour stands and zombies.
- **Jumpers:** Christmas Tree (red wool, radiata sapling), Reindeer (white, carrot), Snowflake (blue, snowball), Candy Cane (green, candy cane): eight wool round the motif in the neck. Drawn as armour is: a grey knit layer, tinted, and the pattern over it. Babies get the plain knit.
- All can be dyed any colour, and washed in a cauldron. As protective as leather (1 and 3) and as warm in powder snow; they don't wear out.

### 0.25.0: gingerbread, icing and eight more jumpers (2026-12-25)

Owner asked for gingerbread men and women, a small gingerbread house, "big" gingerbread to build a full-size house from (walls, blocks, slabs, stairs for roof tiles, door, trapdoor, window with gingerbread edges), coloured icing edges placed like the power cables, and about eight more jumpers. The details below are proposed.
- **Baking:** three wheat, sugar, cocoa beans and an egg make 4 Gingerbread Dough; baked (furnace, smoker or campfire) it's Gingerbread, which you can eat or build with.
- **Gingerbread Man / Woman:** gingerbread and white / pink icing make two. They can go on Santa's plate, or hang on a tree like any item.
- **Small Gingerbread House:** an ornament, 4 states (facing), with lit windows (light 7).
- **Building blocks:** block, stairs, slab, wall; roof tiles as a block, stairs and slab; door, trapdoor, and a window (a glass pane in a gingerbread frame). They break by hand, quicker with an axe, and don't burn.
- **Icing:** an item in each dye colour (sugar and an egg make 8 white; 8 white round a dye make 8 of that colour). Used on a block near an edge, it's piped along that edge. It shares the space of the lights cell (no new block states), so lights and garland can go over it.
  - It's kept by *block face and side* (24 places a cell, 5 bits each), not by cell edge as lights are, because it **follows the block's real shape**: up and down the steps on the gable end of a stair roof, along the lip of each stair, along a slab's real top.
  - Used on icing of its own colour it carries on from the end nearest the click: straight, up or down a flight of stairs, round a corner. Only level lines along a wall climb stairs; upright ones and ones on top of a block don't. Used on another colour it's piped over it and the old icing comes back.
  - Not on doors, trapdoors and gates, which move.
- **Jumpers:** Snowman (light blue wool, snow block), Santa (grey, red dye), Gingerbread (purple, gingerbread man), Holly (light grey, sweet berries), Star (black, glowstone dust), Penguin (cyan, feather), Pudding (orange, cocoa beans), Present (lime, gold nugget).

### 0.25.1: dead bush arms, and claims (2026-12-25)

- GriefPrevention's claim-checking tool is a stick by default, and it takes every main-hand click with one, so snowmen couldn't be given arms. Owner agreed that a **dead bush** also makes an arm. It comes back as a stick, as charcoal comes back as coal. Sticks in the off hand work too.
- We don't take the click before the claims mod: that would let anyone add arms to snowmen in other people's claims.
- **Claims are asked about (`Claims.mayBuild`).** GriefPrevention only stops clicks with items it knows build things, so a stranger could start a snowman, hang wreaths and string lights in someone's claim. Everything of ours that builds or decorates now asks first, as if the player were breaking a block there. Covers lights, garland, icing, ornaments, wreaths, snowmen, Christmas trees and mugs.
- Left open to visitors on purpose (for the owner to confirm): putting treats on a plate or taking them, changing a light controller's pattern, joining it to the town, and the town light switch.

### 0.25.2: icing side by side (2026-12-25)

- Owner: icing showed a black back from some angles, and two colours either side of a join ran through each other. The back now takes at least its own cell's light (it took it from inside the block). Where the next block along is iced too, both lines stop at the join, so two colours make a neat double line.

### 0.26.0: the witch's house (2026-12-25)

Owner: gingerbread houses in the wild with a witch, a chest of Christmas things and a burning oven, for Hansel and Gretel. Chosen from the extras: the children (random, not guaranteed), a witch of our own, the oven trick, nibbling the house, and a secret cellar. Gingerbread guards: not for now. The owner liked the idea of a map; the details below are proposed.
- **Where:** snowy plains and snowy taiga, about as rare as igloos, on fairly level dry ground, 16 to 24 chunks from a village and out of sight of it (0.26.4). As with every structure, only in land nobody has been to yet. `/locate structure xmas:witch_house` finds one.
- **Three houses**, picked at random, turned any way, with icing in one of six colour schemes: the owner's own house from Farm Dev, a tall narrow cottage with a crooked chimney, and a round tower with a hall. Drawn by `tools/build_houses.py`. A trail of gingerbread crumbs leads to the door.
- **Gingerbread Witch:** stays at home and never despawns (except on Peaceful); isn't part of raids. Throws icing, which hurts a little and slows you.
- **The oven:** put gingerbread dough in and it bakes, and a witch nearby can't help coming to look in. Hit her while she's bent over it and in she goes: her special loot, with the Witch's Hat.
- **Hansel and Gretel:** two houses in five have them, in a candy cane cage in the cellar. Break the bars and talk to them for a reward. They're ordinary villager children from then on.
- **Nibbling:** sneak + right-click gingerbread blocks or roof tiles with an empty hand when hungry. Four bites and it's gone. A Gingerbread Witch within 24 blocks hears, and comes for you. Needs building rights in claims.
- **The cellar:** a trapdoor under the rug, with a better chest.
- **Gingerbread Map:** an explorer map to a witch's house, with its own marker. In igloo and snowy village house chests, in some cellars (to another house), and sold by journeyman cartographers from snowy and taiga villages.
- **Frosting** (owner, same day: "needs more frosting on the outside"): `frost()` in build_houses.py pipes every outside corner, the bottom edge, drips under the eaves and lines across the roofs, wherever nothing's piped already.
- **Snow through the roof:** what stops snow and rain is the tag `blocks_motion_no_leaves`, so our solid blocks are on it now (gingerbread leaked before). The cage bars count as knocking on them: the children call out.
- New blocks: Witch's Oven (8 states), Candy Cane Bars, Gingerbread Crumbs, Gumdrops (4 colours), and nibbled gingerbread (3 states, no item).

### 0.26.1: breadcrumbs, a chimney, and the oven in survival (2026-12-25)

- **Clear of villages:** the owner found a house on top of a village house. The structure set now has an exclusion zone of 6 chunks round villages (as pillager outposts have), with spacing 30 instead of 32 to stay as rare.
- **A trail from the village** (owner: "leave a trail of breadcrumbs from the nearest village (if it's within a certain range) to the witch's house"): if there's a village up to about 11 chunks away, the house's door faces it and crumbs wind from its streets to the door (`VillageTrailPiece`). A structure can't build more than 8 chunks out, which is what sets the range. Where the village is gets worked out as the game does it, so it doesn't matter which is generated first. Crumbs can lie on village paths.
- **Chimney (easter egg, owner):** walls of any kind stacked on a witch's oven are its chimney, and the top one smokes, unless something solid is on top of it. It passes through a roof or floor one block thick if there's more wall on the other side (0.26.2, owner). The oven has an empty block entity so that the smoke is steady and seen from far away. Not mentioned in the README or hints. Since 0.32.0 it can be brick for as far as you like (`#xmas:chimney_bricks`), but only a wall lets the smoke out at the top.
- **Oven in survival:** whoever put the dough in stood where the witch wanted to be, and she got stuck behind them. She now elbows them aside, and goes right up to the oven.

### 0.26.3: always a village (2026-12-25)

- Owner: the trail was hard to find; "keep the witch's house as rare as it is, but make sure it's always got a trail to a village", at "a reasonable distance". Only one house in seven had a village near enough before.
- **Placed from the village** (`NearVillagePlacement`, `xmas:near_village`): 7 to 9 chunks (about 110 to 150 blocks) from the middle of a village, on the villages' own grid so `/locate` and Gingerbread Maps still find them. If another village is nearer the trail goes there; never more than 160 blocks.
- **As rare:** each village has six places to try (six structure sets), for level, dry ground and a trail that's no more than a sixth water. The first good one gets the house, so one house at most per village. Counted over 6000 × 6000 chunks: 807 houses before, about 750 now.
- **Easier to see:** a crumb on every other block or better, and no gaps in the 24 blocks nearest the village.

### 0.26.4: a hike to the house (2026-12-25)

- Owner: at 7 to 9 chunks the house was "much too close. It shouldn't be within sight of the village"; "the player still has a hike to the house … The crumbs are the clue they need to find." Chosen from options: the long hike, and up to two houses per village.
- **Distance:** 16 to 24 chunks (about 255 to 385 blocks) from the middle of its village, and at least 16 from any other.
- **Out of sight:** the lie of the land has to hide the house, up to its eaves, from the middle and the near edge of its village (`Villages.canSee`). Trees don't count, and a roof may peep over.
- **The trail is a structure of its own** (`xmas:witch_trail`, `TrailPlacement`), as one structure can't build further than 8 chunks out: two sections, starting a quarter and three quarters of the way along. Crumbs are thick by the village, then thin out. Water on the way is a sixth of it at most, and never more than 24 blocks wide.
- **How common:** the owner had to go 4,000 blocks for one and expected more than one in a snowy area. Up to two houses per village now, at least 30° apart as seen from it. Each village has 96 places to try (96 structure sets, so that `/locate` and maps can find them), spread evenly round it. In the same 48,000 × 48,000 blocks: 188 houses in 0.26.3, 309 now; about one per 570 × 570 blocks of snowy land. Snowy plains and taiga are only 4% of the world, so the way there can still be long. Groves and snowy slopes would add only 5%: too steep.
- Which places get a house is worked out once per village and remembered (`WitchHouseStructure.houses`).

### 0.27.0: presents after Christmas, and birthdays (2026-12-26)

- Owner: a present couldn't be opened the day after Christmas. One labelled on or after 26 December waited for the next Christmas, a year away. "Presents to be locked down leading up to XMAS for, maybe 4 weeks, and not be locked the rest of the time."
- **The lock:** a labelled present is shut from 27 November to 24 December and can be opened the rest of the year. It's locked for one Christmas only: the first after it was labelled. After that it never locks again, opened or not. Worked out from the label's Christmas day, so ones already labelled are freed too (`XmasDate.isLocked`).
- **Dates** (owner: "give a present to anyone at any time and add a date to it … birthdays"): written after the name, in the anvil or on the name tag: `Alex 14 March`, `Alex March 14th`, `Alex 14/3` (day first) or `Alex 2027-03-14` (`AddressedTo`). Without a year it's the next one to come, today included; 29 February is the 28th in other years. A day that's gone, or isn't one, gives no result. A dated present is locked until its day in any season, and the Christmas lock doesn't apply to it.
- The date shows as "Opens 14 March 2027" on the item and under the crosshair, always in words, so 4/3 can't be misread.
- Not for stockings: their owner can open them any time.
- `/xmas date` also takes `YYYY-MM-DD`, to try out dates in another year.

### 0.27.1: the same version as the server (2026-12-28)

- A player on 0.26.4 joined a 0.27.0 server, and was thrown out with a decoder error whenever a labelled present came into view: 0.27.0 sends one more byte for each. Owner agreed to a check when joining.
- **The versions must match exactly** (`VersionCheck`). The message names the server's version and the player's. A hand-kept "network version" would let server-only fixes through without everyone updating, but forgetting to raise it once brings the bug back.
- 0.27.0 and before don't say which version they are, so they're told they have "an older version, or none".
- Fabric API has a module for this (`fabric-mod-protocol-api-v1`), but not in 0.166.2, which we build against and the server runs.

### 0.28.0: any food on the plate (2026-12-29)

- **Owner:** only cookies and carrots could go on the plate; allow any food item.
- **Owner:** other mods' edible items too, but not drinkable ones.
- `ModItems.goesOnPlate` asks how the item is used, so it needs no list of mods. On: a `food` component or the eating animation; the shared tag `c:foods/edible_when_placed`, or an item that places a kind of cake (cake is only eaten once it's set down). Off: the drinking animation or the shared tag `c:drinks`, so honey bottles and hot chocolate stay off. Stews are eaten, so they go on.
- The `xmas:santa_treats` tag always lets an item on: a data pack can add one that isn't recognised (e.g. a pie block from a mod that doesn't tag it).
- **Santa (proposed):** he eats all of it, and leaves the bowl from a stew on the plate, as he leaves the mug. Plain carrots are still the reindeer's. His thanks say "the food", not "the cookies".

### 0.29.0: Christmas dinner (2026-12-29)

- **Owner:** add ham, turkey, chocolate cake, fruit cake, pavlova and fruit mince pies. How they work, their recipes and numbers are proposed.
- **Set down and shared:** all but the pies are blocks eaten where they stand, as the game's cake is (`FeastBlock`), only when hungry. Uncut, one drops when broken; once cut it's lost. A comparator reads two per serving left. They need something under their middle, and don't take candles.

| Food | Servings | Hunger each | Recipe |
|---|---|---|---|
| Christmas Ham | 4 | 8 | honey bottle, 3 cooked porkchops, bone |
| Roast Turkey | 4 | 7 | sweet berries, 3 cooked chicken, bread |
| Chocolate Cake | 7 | 3 | 2 cocoa beans, milk, 2 sugar, egg, 3 wheat |
| Fruit Cake | 7 | 4 | 2 sweet berries, apple, 2 sugar, egg, 3 wheat |
| Pavlova | 7 | 3 | sweet berries, milk, glow berries, 3 sugar, 3 eggs |
| Fruit Mince Pie | eaten from the hand | 4 | 2 wheat, sugar, apple, sweet berries: makes 4 |

- **States:** 7 for each cake (`bites`), 16 for each roast (`facing`, and `carved` for the four stages). Plain models, no block entity or renderer.
- **Turkey is made of chicken:** the game has no turkeys, and a new animal for one dinner would be too much.
- They're in the shared tags `c:foods/edible_when_placed` and `c:foods/pie`, which is also how our plate knows the blocks are food.

### 0.30.0: a slice in the hand (2026-12-29)

- **Owner:** right-clicking the food took a serving and left nothing in the hand (it was eaten on the spot, as the game's cake is). "You end up with a slice, or piece (turkey leg, turkey slice) when you right click on the main item, and you can then eat the slice."
- A right-click cuts a piece, hungry or not: into an empty hand, onto a stack of the same in it, or else into the inventory (dropped if that's full). Pieces stack to 64, and go on Santa's plate.
- **Pieces (numbers proposed):** ham 4 slices (8 hunger each); turkey 2 legs (8), then 2 slices (6); chocolate cake 7 (3); fruit cake 7 (4); pavlova 7 (3).
- The whole foods are no longer in `c:foods/edible_when_placed`, as they aren't eaten where they stand. They're in `xmas:santa_treats`, so they still go on the plate. The meats are in `c:foods/cooked_meat`.
- Anyone can take a piece, as with treats on a plate, even in someone else's claim.

### 0.30.1: recipes you can look up (2026-12-29)

- **Owner:** searching the recipe book found none of our recipes. The book only shows recipes a player has unlocked, and nothing unlocked ours.
- Every recipe now has an unlock (`data/xmas/advancement/recipes/`, written by `recipe()` in `tools/build_data.py`): having **any one** of its ingredients shows it. Dyeing unlocks by the thing to dye, not the dye. A player who already holds the ingredients gets them the next time they join.
- Speckled stars stay out of the book: they're one recipe worked out in code.
- **Owner:** every recipe is in the description, with pictures that go through the colours, woods and flavours in one animation. They're taken in the game by `the-farm/tools/recipe-shots` (`run-xmas.sh`, then `gifs.py`) and kept in `docs/recipes/`.

### 0.30.2: food pushes icing aside (2026-12-29)

- **Owner:** a turkey wouldn't go on a table next to an iced flower pot. Icing on a block's side is kept in the space beside that block, so a space that looked empty was taken.
- Christmas dinner (ham, turkey, the cakes, pavlova) can now be set down in a space that holds **only icing**. The icing pops off above the food, one item a line (none in creative, as when it's broken).
- Lights, power cable, garland and tinsel still block the space, with or without icing. So does icing for any other block.

### 0.31.0: tinsel in every colour, more berries (2026-12-29)

- **Owner:** tinsel only came in gold, silver and red. "Cover all colours and add some extra colour options for the berry tinsel."
- **Tinsel** in all 16 dye colours, with gold and silver: 18. Same recipe as red was: string, 3 iron nuggets and the dye make 4.
- **Pine garland berries (colours proposed):** glow berry (orange), white, gold, blue, purple and pink, besides the red ones. Glow berries take the place of the sweet berries; the others add a dye (gold: a gold nugget) under them. 6 a craft, as before. None of them gives off light.
- **One saved format (owner):** 25 kinds don't fit in the old 4 bits, so all garland and tinsel is now saved the same new way, 8 bits each (`Garlands`), with a format number (`garland_format`, now 2). Old garland and tinsel, in cells and on small trees, is converted as it loads, and saved in the new format when its chunk next saves. Still 2 block states.
- There's no way back: 0.30.2 and older don't read format 2, so going back means restoring a backup.

### 0.32.0-alpha.1: the North Pole, basic world (2026-12-30)

A world of its own, reached through a brick fireplace lit with a row of enchanted Yule logs. The owner's decisions, what's built and what's still to come are in [FROSTHEIM.md](FROSTHEIM.md). Not for release yet.

### 0.32.0-alpha.2: scenery at the North Pole (2026-12-30)

- **Owner:** the land looked bare. The tundra, ice fields and ice mountains now have ponds, dwarf spruces, ice ridges and arches, snow dunes, crags and frozen waterfalls. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.3: snow at the North Pole (2026-12-30)

- **Owner:** snowfall should be very common there. The North Pole now has its own weather, snowing about four fifths of the time. This also stops the Overworld's weather running twice as fast, as it did in alpha.1 and alpha.2. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.4: Frostheim (2026-12-30)

- **Owner:** the world at the other end of the fireplace is called Frostheim. New `/frostheim` commands go with it; `/xmas` keeps the Christmas ones. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.5: the aurora (2026-12-30)

- **Owner:** northern lights at night in Frostheim, showing through the snow; pointing to the village comes later. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.6: candy cane aurora (2026-12-30)

- **Owner:** over Christmas the aurora sometimes turns candy cane striped. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.7: a softer candy cane aurora (2026-12-30)

- **Owner:** alpha.6 looked too much like strips. The tops fade out more, red blends into white, there's green in places, and the dark gaps of the ordinary aurora are back.

### 0.32.0-alpha.8: thinner scenery (2026-12-30)

- **Owner:** ice arches and small ponds came up too often, and the tundra had odd gravel rings. Arches and ponds are much rarer, and the rings are gone. Details are in [FROSTHEIM.md](FROSTHEIM.md).

### 0.32.0-alpha.34: the crystal bow redrawn (2027-01-02)
- Owner: it needed refining, the icons at least. Slim limbs in the shape of a vanilla bow, one shard on each, a dark grip and a thin string.
- **Owner:** a frozen creeper can still explode: ice shards in all directions, and a slightly smaller crater, as the ice holds some of it in.

### 0.32.0-alpha.33: the crystal bow (2027-01-02)
- **Owner:** ice skeletons now and then carry a crystal bow. A rare drop, not craftable, mended only with another in the anvil, more enchantable than other bows (like gold), more durable than netherite, and what it shoots may freeze in ice. Numbers are proposed, in [FROSTHEIM.md](FROSTHEIM.md).
- Anyone frozen is now seen inside blocks of ice, drawn and not placed.

### 0.32.0-alpha.32: snow leopards, snow tigers and the yeti (2027-01-02)
- **Owner:** the white leopard, the snow tiger, and the yeti in a cave with a hoard. What's proposed is in [FROSTHEIM.md](FROSTHEIM.md).
- The caves are a structure (`xmas:yeti_cave`), made last so that springs and crags don't end up inside them.
- New: three spawn eggs and `/frostheim village yeti`.

### 0.32.0-alpha.31: animals of the frozen sea (2027-01-02)
- **Owner:** penguins, seals, sea lions and walruses. All built, with young of their own; details and what's proposed are in [FROSTHEIM.md](FROSTHEIM.md).
- New: four spawn eggs.

### 0.32.0-alpha.30: frozen castles, the cold ones and gingerbread men (2027-01-02)
- **Owner:** the Freeze, winter piglins, winter zombie piglins, ice skeletons, frozen castles and hostile gingerbread men. All built; details and what's proposed are in [FROSTHEIM.md](FROSTHEIM.md).
- New: five spawn eggs, the freeze rod, frost powder and frost charge, and `/frostheim village castle`.

### 0.32.0-alpha.29: Frost Giants (2027-01-01)
- **Owner:** Frost Giants, and villages for them in the ice forests. Gruff until provoked: they ignore you until you steal or hit one. Built; details and what's proposed are in [FROSTHEIM.md](FROSTHEIM.md).
- `/frostheim village giants` goes to the nearest village. New: a Frost Giant spawn egg.
- Not checked: several players at once, and giants chasing over rough ground.

### 0.32.0-alpha.28: finding Santa's village, and getting home (2027-01-01)
- **Owner:** Santa's village is protected; there are clues to find it (lights, elf villages, a compass); and two ways home (the inn's fireplace, down the chimney). All built; details and what's proposed are in [FROSTHEIM.md](FROSTHEIM.md).
- `/frostheim village elves` goes to the nearest small elf village.
- Checked in the game: breaking, building, looting, TNT, fire and lava in Santa's village; both ways home; the compass and the lights from a small village 480 blocks away. Not checked: pistons, several players at once, land claims.

### 0.32.0-alpha.27: trading for emeralds, and a lighter village (2027-01-01)
- **Owner:** trade with the elves, shopkeepers above all, and with Santa and Mrs Claus, in emeralds; no new currency. **Built** with the game's own trading screen and trade files: 22 shops, the market stalls, Santa and Mrs Claus each have their own stock, five levels of it (361 trades, `tools/village_trades.py`). Right-click to trade, sneak and right-click for a chat.
  - **Proposed:** what each sells and for how much; they stock up every half day, as villagers do; a shop's level belongs to the shop, in that village, and is shared by all players. One customer at a time. Nobody trades while the village is angry.
  - Tested: nothing can be bought in one shop and sold for more in another.
- **Owner:** the game was chugging; find out why, and perhaps thin out the mobs. Measured with the elves, ropes and decorations taken away one at a time: the elves and ropes hardly changed the frame rate. Most of the work was garlands (40% of all the village's pieces) and snow on stairs (13%).
  - Garlands take 38% fewer pieces, snow on stairs 63% fewer, and what's in view is down by a fifth. Steady lights aren't looked at every frame. Chimneys more than 32 blocks away smoke less.
  - 197 villagers, from 274: 45 visitors, from 110, and 28 shoppers, from 40. They're there within 72 blocks of a player, from 112, as an elf can't be seen past about 50. Half as many were drawn in the square.
- **Owner:** the maypole's ropes should be ordinary ropes, tinted. They're drawn just as the game draws a lead, in the dye's colour.

### 0.32.0-alpha.26: Santa's lists, a maypole, and more for the elves to do (2027-01-01)
- **Owner:** a Naughty and Nice List in Santa's office that players can add names to. Elves attack anyone on the Naughty List and give presents to anyone on the Nice List. If Santa catches a player changing them, he chases them away and their name goes on the Naughty List. Names can come off after a time.
  - **Built** as one block with both lists on it (4 states: facing), two of them in the office. It can't be broken in survival or used outside the village. Click a name to cross it off. Each village keeps its own lists.
  - **Proposed:** Naughty lasts 3 days and Nice 7; 50 names on each list; a present at most every half day (10 minutes); only elves attack over the Naughty List, not Santa or Mrs Claus.
  - **Proposed:** Santa catches you if he's within 16 blocks, can see you and is facing you, or is within 4 blocks. What you were writing isn't written. He gives up when you leave the village, die, or 2 minutes pass. Players in creative aren't caught or attacked.
- **Owner:** a maypole in the square with elves dancing round it, and coloured rope (rope and dye) for its ribbons. **Built:** maypole blocks stack to any height (2 states: top or not), and the top one keeps up to 8 ribbons. Eight elves dance in and out past each other, on and off all day, to Here We Go Round the Mulberry Bush.
  - **Proposed recipes:** three string make a rope; red dye, any log and white dye make three maypole blocks.
- **Owner:** elves sometimes feed Santa's reindeer wheat, and reindeer can breed. Three grooms go round the nine stalls. **Proposed:** wheat breeds tame reindeer at full health, as well as the golden carrots and apples horses take. Santa's nine don't breed.
- **Owner:** elves sometimes go skating. About one visitor in seven goes in the afternoon, and one shopper in five in the evening, as well as the apprentices.
- **Fixed:** the apprentices no longer glide through the streets on their way to the ice.

### 0.32.0-alpha.25: finding reindeer (2026-12-31)
- **Owner:** "How easy should it be to find wild herds of Reindeer in the Tundra? I can't see any in the forest I've found." Counted in 6,400 chunks of new land: one herd to 81 chunks of tundra, 73 of pine forest, 57 of ice fields, so the tundra was no better than anywhere else.
- **Proposed, and built:** the tundra is reindeer country, with a herd about every 100 blocks (one to 36 chunks); the pine forest has as many herds, but about half the size (one to 35); the ice fields have few (one to 107). Same land, counted again.
- Herds come with new land; land already explored only gets the odd few.

### 0.32.0-alpha.24: flowers for Rudolph (2026-12-31)
- **Owner:** "we should be able to feed rudolf flowers as well so his nose can turn more colours." **Built:** he eats every flower, each about its own colour. Seven looks come only from flowers: sky blue (blue orchid), magenta (allium, lilac, flowering azalea), cyan (pitcher plant), lime (mangrove propagule), silver (azure bluet, oxeye daisy, closed eyeblossom), black (wither rose) and ember, which flickers like a fire (torchflower, open eyeblossom). Flowers from other mods get a colour from their name.

### 0.32.0-alpha.23: reindeer, and Rudolph's nose (2026-12-31)
- **Owner:** "I want players to be able to feed Rudolph different foods which will cause his nose to change colour for a while." **Built:** right-click him with any food (not drinks), from any mod. Twelve looks, each with an item tag `xmas:rudolph_nose/<colour>`: red, orange, yellow, gold (it glitters), green, blue, purple, pink, white, brown, candy (red and white by turns) and rainbow. Food in no tag gets a colour from its name, always the same one and never red. An apple or anything else in the red tag puts it back.
- **Proposed:** it lasts five minutes from the last thing he ate; the list of foods is ours (`NOSES` in `tools/build_data.py`). Food is used up; a stew leaves its bowl.
- **Owner:** "Make the reindeer on the larger side." They're a little bigger than a horse.
- **Santa's nine** stand in their named stalls, put there and taken away like the villagers (`Stable`), so none can be lost, ridden or led off. Killed, they're back at dawn. They're away with the sleigh when Santa is. **Proposed:** hurting one turns the village on you, as hurting an elf does.
- **Wild herds** in the tundra, the pine forest and, fewer, the ice fields; four coats; calves without antlers. Tamed, saddled, ridden and bred as horses are (`Reindeer` extends the game's horse), and they eat berries, moss and lichen too. **Proposed:** 30% quicker over snow and ice; they don't sink into powder snow or freeze.
- Sounds are the camel's grunts for now.
- **Not yet:** the sleigh leaving from the ramp on Christmas Eve.

### 0.32.0-alpha.22: a wall round the skating pond (2026-12-31)

- **The skating pond has an edge and sits a block below the street (owner).** A low ice brick wall with candy cane posts, and five ways on to the ice, each three wide, down a step between two taller posts with lanterns: from the market, the west, the gates, the east and the North Pole. The skaters go in and out by them. Benches stand back from the wall.
- Village blocks changed, so it needs a new world.

### 0.32.0-alpha.21: a busy village with a middle (2026-12-31)

- **Three times the people (owner: "not very bustling").** 215 all year and 265 from 1 December to 6 January, up from 86. New: twelve stallholders, ten porters carrying presents between the workshop, the barn and the market, decorators, a band, 40 shoppers who live there, and visitors (60, or 110 at Christmas) who walk in at the gates in the morning and leave at dusk.
- **The village centre (owner: "rather bare"; `tools/village_square.py`):** the North Pole (a barber's pole), a tree 47 high with presents under it, a market of twelve chalets along both sides of the way to the workshop, a bandstand, a carousel people sit on (it doesn't turn), a snow globe, a fire with café tables, two wooden soldiers, and two snow forts for snowball fights.
- **A bench stood in the sleigh barn's doorway (owner):** street furniture now stays out of buildings, and off the barn's way out.
- Village blocks changed, so a village that's already there stays as it was: it needs a new world.

### 0.32.0-alpha.20: snowball fights (2026-12-31)

- **Throw a snowball at an elf (owner: "a starting point")** and they throw back, with every elf within 14 blocks who isn't asleep or minding a shop. They pelt each other as well as you. It goes on for 20 seconds after your last throw, then everyone goes back to what they were doing.
- **Santa** joins in if he's outside or you hit him, and never misses if you stand still. **Mrs Claus** throws one perfect shot and goes back to her baking.
- **No harm in it:** no damage and no grudge, and their snowballs don't break pots. Hurt someone in the middle of it and the village turns on you as before.
- **The apprentices** have one of their own every other afternoon, in place of skating.
- Right click with a snowball in hand always throws; it used to talk to whoever was close.

### 0.32.0-alpha.19: hurt one and you've hurt them all (2026-12-31)

- **Everyone can be hurt (owner: consistent with Minecraft).** Elves have 20 health; Santa and Mrs Claus 200, as the Ender Dragon has (owner). Replaces alpha.18's "can't be hurt".
- **The village turns on you (owner).** Hurt anyone and every elf's eyes glow red; all within 48 blocks come after you, opening doors as they go, with whatever they're holding. `Grudges` keeps it with the world, for each village and player. It ends when you die, or a day (20 minutes) after your last blow. They don't follow far beyond the walls.
- A snowball that does no harm doesn't count. In Creative and on Peaceful nobody fights back, as with other mobs.
- Anyone killed is back at the next dawn. They drop nothing.
- Elves from a spawn egg outside a village fight back too, with any others from eggs nearby.

### 0.32.0-alpha.18: Santa, Mrs Claus and the elves move in (2026-12-31)

- **86 people** in each village: Santa, Mrs Claus and 84 elves, each with a name, a bed, a job, somewhere to eat and somewhere to spend the evening. `tools/village_folk.py` works all of it out from the finished blocks, with every way they walk (`data/xmas/village_folk.nbt`), so nothing has to look for a path while you play: about 3 ms a tick with all 86 walking about.
- **Not saved with the world.** `Townsfolk` puts whoever belongs near a player where the time of day has them, and takes them away once nobody's within 144 blocks. None can be lost, doubled or stuck for good.
- **Their day:** up at dawn, work, lunch at noon, work (the apprentices go skating), carols by the pond at sunset, bed. A few work at night. They open doors and shut them again. One that makes no headway for five seconds is put at its next corner.
- **They can't be hurt** (they grumble), pushed out of chairs, leashed or put in boats. Right click for a word; they wave when you come near.
- **Santa's away** from 6 pm on 24 December until the 26th, by the computer's own date.
- Elf spawn egg: elves from it only wander, are saved as usual, and can be hit in Creative to be rid of them.
- **Not yet:** trades, reindeer, a busier December.

### 0.32.0-alpha.17: snow that stays, banisters, a real Guildhall roof and piers for the ramp (2026-12-31)

- **Owner:** snow on steps pops itself off bit by bit. **Fixed:** it was melting. Snow settled when the village was made, before there was any light, and then Christmas lights along the eaves counted as bright enough to melt it, dropping a snowball each time: every bare step in the owner's save was within three blocks of a light. Christmas lights are now cold; lanterns, torches and fires still melt it, it doesn't settle by them in the first place, and it leaves nothing behind.
- **Owner:** some stairs have railings and some don't, and the ones there don't look good. **Added:** the Candy Cane Banister (`xmas:candy_cane_banister`, 12 states: facing and side), a sloping rail that stands on the stairs themselves. Right-click either edge of a step; a second goes on the other edge. Eight from three candy canes and three candy cane bars. Every open side of every flight indoors has one (`village_finish.banisters`), 777 steps in all; bars are only for level floors now.
- **Owner:** one of the big buildings has a top that's just a facade. **Built out:** the Guildhall's three roofs are as steep and tall as their gables, with a furnished top floor under the middle one and stairs up to it from the archive.
- **Owner:** the ramp's pillars are too thin for its height. **Built up:** 14 piers three blocks square, with a stone foot, candy-striped corners, white bands with lights, arches under the deck and cross-braces between each pair. One odd post was taken out.
- **Owner's own changes taken in:** brackets on the factory's posts, a stand for a machine's lamp, tinsel and a new rug upstairs in Santa's house, and the Melting Mug's chimney.

### 0.32.0-alpha.16: three looks, snow on steps, a deeper hall and a mountain nobody can climb (2026-12-31)
- **Owner, after comparing three workshops:** keep all three and give each new world one at random; white wood for the white roof, and snow that settles on steps; ridges in another colour; the factory hall half as long again; the mountain bigger, rougher and not climbable from behind. New block: snow on stairs (no item). Details are in [FROSTHEIM.md](FROSTHEIM.md).
- **Fixed:** gaps at the corners of candy cane railings, holes where roofs meet, chinks in the glasshouses, and braces that hung in the air under the sleigh ramp.

### 0.32.0-alpha.15: factory hall, a square open to the workshop, arched doors (2026-12-31)
- **Owner, after building in it:** a barn-like factory hall behind the workshop, a grander office, stairs that don't end in a wall, the square opened up to the workshop, walls flared outwards, no crosses, no monsters, more variation. New blocks: Arched Door, Candy Cane Wall. Details are in [FROSTHEIM.md](FROSTHEIM.md).
- **Fixed:** the generator's empty mugs were invisible blocks, so every mug and plate it puts out now has something in it.

### 0.32.0-alpha.14: special buildings, upstairs rooms and street scenery (2026-12-30)
- **Owner, after walking round:** the upstairs rooms were empty, the flower boxes were only bushes, there was little scenery, and the special buildings all had the same steeple. **Redone:** five different special buildings of up to four floors, some three-floor shops and homes, furnished upper floors, proper flower boxes, and gardens, stalls, benches and signposts. Details are in [FROSTHEIM.md](FROSTHEIM.md).
- **Fixed:** some dormers rose above their own roof's ridge, which left a gap to the sky.

### 0.32.0-alpha.13: houses and shops (2026-12-30)
- **Owner:** "build houses and shops". All 22 shops, 140 homes and five big buildings, every one furnished and open to walk into. Details are in [FROSTHEIM.md](FROSTHEIM.md).
- **Owner:** "throw in some frosty blue roofs as well, and make the ice skating pond larger". Some roofs are ice brick, and the pond is about three times the size.
- **Frame rate:** the square ran at 15 frames a second at first, now 71 (the same view, on the owner's Mac). Christmas trees behind you, or under a roof more than 32 blocks off, aren't drawn; the shapes of 128 trees are kept rather than 32; and lights that are always lit are part of the chunk, not drawn each frame (dripping icicles still are). The first two help any world with many trees.

### 0.32.0-alpha.12: the owner's windows (2026-12-30)
- **Owner:** changed the workshop's windows and the barn's front in creative, "to give the windows more variation". The changes are in the mod (393 blocks), and are kept apart so more can be built round them.
- **Fixed:** round towers with a way straight out on to the wall had two blocks missing over the doorway (an arrow slit had been cut there). Nine of the thirteen had it.
- **Fixed:** the candy canes each side of the barn door were cut off short and hung in the air, and its sign was missing: clearing the way to the street had taken them.

### 0.32.0-alpha.11: Santa's workshop, the sleigh barn and the ramp (2026-12-30)

- **Owner:** build the workshop, the sleigh barn and its ramp; no houses yet. **Built** as rough versions for the owner to change in creative. The rooms and sizes are in [FROSTHEIM.md](FROSTHEIM.md).
- **Owner, on the first version:** too dark and sinister inside, too brick and industrial outside; use colourful trim, the mod's lights and icing, and perhaps red roof tiles. **Restyled** all of it; the pictures the owner shared were for ideas only.
- **Owner:** more variation in the walls and floors, like the ice wall. **Done** with blocks of nearly the same colour, in patches, and floors laid in boards of four woods.
- **Added:** Red Roof Tiles, with stairs and slabs (four red terracotta make four; stairs and slabs also at a stonecutter).
- **Changed:** the mountain is cut back round the barn, so it can be seen from the street.

### 0.32.0-alpha.10: a roomier village and more ice bricks (2026-12-30)

- **Owner, after walking round it:** some towers were cut off in front; some streets pinch to two wide; some plots are too small to build on, so scale it all out; the walls should run into the mountain; the ice bricks are too uniform; the canes dip where they meet.
- **Owner:** a block with the heads of Santa, Mrs Claus, an elf and a reindeer on its sides. **Built:** the Four-Sided Ice Carving (its front faces you when you place it, so turn round it to choose), and one block for each head, the same all round, because a block set in a wall only shows one side. All cut from ice bricks at a stonecutter. Shaded as if carved, with a different tint of ice for hats, faces, fur and cheeks (owner: finer colour variation).
- **Added:** Cracked, Snowy and Chiseled Ice Bricks and Polished Ice. All but the snowy ones can be cut from ice bricks at a stonecutter; snowy is ice bricks with a snowball on top, chiseled is two ice brick slabs, polished ice is four ice bricks.

### 0.32.0-alpha.9: grand doors, ice bricks, patterned sugar and the ground of Santa's village (2026-12-30)

- **Owner:** start on the village. The first part is its mountain, cliff streets, streets, ice wall and working gates; one fixed design, placed once in each world.
- **Owner:** coloured sugar (one dye for up to eight), and nine sugar pressed into a block that keeps their pattern, for candy cane stripes and, later, pulled-sugar lollies.
- **Owner:** a pair of tall doors at the village gates, 7 wide and 11 high each with stepped tops, that open together through redstone, so players can use them for themselves (new block: the grand door), and ice bricks for the village wall, in the style of stone bricks (blocks, stairs, slabs, walls). Details are in [FROSTHEIM.md](FROSTHEIM.md).
