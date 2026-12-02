# Lights and decorations: research (2026-12-02)

For DESIGN.md sections 3 and 4. The target is MC 26.3, Fabric API 0.166.2+26.3 and Mojang mappings.
Tags:
- **[javap]**: checked against the 26.3 jars in `~/.gradle/caches`.
- **[sp]**: already works in Sorting Pipes.
- **[mem]**: from memory or the web, not checked.
- **[unconfirmed]**: still needs checking in a test build.

## Recommended approach (summary)

1. **One light block, `xmas:lights`, placed in the air cell next to the host.**
   - Each cell can carry lights on any of its 12 edges, plus hanging pieces.
   - The edge list, the kind and colours of each run, and the controller position all live in the **block entity**, not in the state.
   - The state holds only `LIT` (real light).
2. **Hanging icicles and stars fill one cell per block of drop.**
   - Every cell a strand passes through holds the same `xmas:lights` block.
   - Its block entity entry says "drape on side S: top / middle / bottom piece".
   - "Add more" means using the item on the bottom cell, which fills the next cell down.
   - The light spreads along the drop, and breaking a cell needs no special cases.
3. **Static parts go in the chunk mesh; animated bulbs go in a block entity renderer.**
   - Static parts are the wire, the clips and the unlit bulb sockets. They use the `CustomUnbakedBlockStateModel` + `emitQuads` + `getRenderData` pattern from `PipeNodeModel` [sp].
   - The bulbs are drawn full-bright each frame by a `BlockEntityRenderer`. Their colour is a pure function of (pattern id, strand seed, bulb index, `level.getGameTime() + partialTick`).
   - Nothing is sent per frame and no chunk is rebuilt. The chunk is re-meshed only when edges or colours change.
4. **The controller block owns the pattern and reads redstone.**
   - It flood-fills the connected light cells (capped) and writes its position into each light's block entity.
   - It switches their `LIT` state when the power changes.
   - Lights read the pattern from the controller's block entity on the client at render time, so a pattern change syncs one block entity.
5. **Tree ornaments use a `decorated_needles` block.**
   - Placing an ornament on a radiata needle block swaps it for this block, which looks the same but has a block entity.
   - The block entity holds up to N ornaments as (face, slot, kind, colour).
   - Ornaments are static, so they go in the chunk mesh with quad tint. Only glowing ones would need a renderer.
   - Removing the last ornament swaps the block back to plain needles.
6. **Baubles and stars are dyed with vanilla's `minecraft:crafting_dye` recipe** and `DataComponents.DYED_COLOR`, with a `minecraft:dye` item tint [javap/jar data].

## State count table

| Block | Properties | States |
|---|---|---|
| `xmas:lights` (string, icicle and star kinds all in the block entity) | `lit` (2) × `waterlogged` (2, optional) | **2–4** |
| `xmas:light_controller` | `powered` (2) × `facing` (4–6, only if the model is directional) | **2–12** (2 if the facing is drawn at render time) |
| `xmas:decorated_needles` | none (always persistent), or `waterlogged` (2) | **1–2** |
| `xmas:tree_top_star` | `lit` (2) | 2 |
| *Rejected:* 12 edge booleans in state | 2^12 × lit | 8192 |
| *Rejected:* kind enum (3) + 12 edges | — | huge |
| For comparison: vanilla leaves | distance 7 × persistent 2 × waterlogged 2 [javap] | 28 |

Separate blocks per kind (`string_lights`, `icicle_lights`, `star_lights`) at 2 states each would also be fine. They would cost 6 states in total. But a single block lets one cell hold a gutter run *and* the top of an icicle drop. That is the common case at a roof edge.

## 1. Edge-mounted and hanging lights

**Geometry.**
- A gutter edge, such as the top-north edge of a roof block, touches 4 cells. The light lives in one **air** cell beside the host. The item's click position picks the cell and the edge, as with a slab or button.
- Seen from inside that cell, the lights lie on one of its own 12 edges. Index the edges 0–11 in the block entity (`edgeMask` int).
- A cell can hold a gutter run on two edges, such as a roof corner, with no extra blocks.

**Why not attach to the host?**
- Vanilla blocks can't carry a block entity, and a mixin on every block is fragile.
- Lights also need their own light emission and their own break or drop behaviour.

**Why not entities?**
- Fairy Lights by pau101 uses fastener connections with a catenary and slack [mem]. That suits sagging strings between points, which DESIGN.md defers.
- Entities and catenaries are heavier and their data is harder to keep consistent.
- Cell blocks match the "no sagging, along an edge" decision.

**Edge validity.**
- Each edge entry needs a solid host on one of the two faces that meet at that edge. Check this in `canSurvive` / `updateShape`.
- When a host disappears, drop just that edge's lights, and remove the block once `edgeMask == 0`.

**Shape.**
- The outline shape can be built from block entity data. `getShape` receives a `BlockGetter` and position, so the block can read its own block entity.
- Cache one `VoxelShape` per mask.
- Collision is empty and the block is `replaceable()` = false.
- **[unconfirmed]:** whether reading the block entity in `getShape` causes issues on worker threads in 26.3. The safe route is to compute the shape from render data, as Sorting Pipes does with `getBlockEntityRenderData`.

**Hanging strands.**
- **From a lower edge into open space:** the cells below the edge carry `drape(side, piece)`.
- **From an upper edge down across a face:** the air cells in front of the face carry `drape(face, piece)`.
- In both cases each cell stores `piece ∈ {top, middle, bottom}` and a length variant for mixed icicle lengths, all in the block entity.
- "Adding more" uses the item on a strand's bottom cell. That cell's piece becomes middle and the next cell gets the bottom piece. A cap of 8, for example, stops runaway columns.
- Alternative rejected: render a drop of N blocks from a single anchor block entity.
  - The bulbs would draw outside the block's own cell, which needs `shouldRenderOffScreen()` [javap: the method exists] and breaks culling.
  - Only the anchor cell would emit light.
  - Nothing would occupy the space, so players could place blocks through the icicles.

**Other mods [mem].**
- Supplementaries rope is a column block with connection states, and those states are fairly large.
- Create's lamps and fixtures are plain blockstate-driven lights.
- Fairy Lights uses fastener entities or block entities with a connection list that the block entity renderer draws.
- None of these does gutter-edge cells. This design is novel, which is good.

## 2. Animated patterns: 26.3 block entity renderer API [javap]

```
BlockEntityRenderer<T extends BlockEntity, S extends BlockEntityRenderState>
  S createRenderState();
  default void extractRenderState(T be, S state, float partialTick, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling);
  void submit(S state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera);
  default boolean shouldRenderOffScreen(); default int getViewDistance(); default boolean shouldRender(T, Vec3);
BlockEntityRenderState: public BlockPos blockPos; BlockEntityType<?> blockEntityType; int lightCoords; CrumblingOverlay breakProgress;
  static extractBase(BlockEntity, BlockEntityRenderState, CrumblingOverlay)
SubmitNodeCollector extends OrderedSubmitNodeCollector: order(int)
  submitCustomGeometry(PoseStack, RenderType, SubmitNodeCollector.CustomGeometryRenderer)   // render(PoseStack.Pose, VertexConsumer)
  submitModelPart(...), submitBlockModel(PoseStack, RenderType, List<BlockStateModelPart>, int[] tints, int, int, int), submitItem(...)
Registration: net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(type, ctx -> renderer)
  (vanilla BlockEntityRenderers.register is private; Fabric module fabric-rendering-v1 27.3.1 is in 0.166.2)
Full-bright light: net.minecraft.util.LightCoordsUtil.FULL_BRIGHT = 15728880 (replaces LightTexture.FULL_BRIGHT)
Render types (net.minecraft.client.renderer.rendertype.RenderTypes): eyes(Identifier), entityTranslucentEmissive(Identifier),
  entityCutout(Identifier), beaconBeam(Identifier, boolean)
```

**Flow.**
- `extractRenderState` copies a small per-cell bulb array from the block entity into the state: precomputed positions (local floats), base colours and indices. It also copies the pattern id, seed and `startTick` from the controller block entity, which is client-side and synced. The time value is `level.getGameTime() + partialTick`.
- `submit` makes one `submitCustomGeometry` call with one emissive render type. It writes a small camera-facing quad or a 6-face cube per bulb, with a computed ARGB and `FULL_BRIGHT`.
- **[unconfirmed]:** which render type looks best. Candidates are `eyes` (additive glow), or `entityTranslucentEmissive` / `entityCutout` with full-bright light. Prototype both.

**Patterns.**
- Each pattern is a pure function: `colour = f(pattern, seed, bulbIndexAlongStrand, t)`. `t` is game time minus the controller's `startTick`.
- Game time is synced to every client, so players see roughly the same phase.
- The strand index comes from the controller's flood-fill order, stored per cell as `firstBulbIndex`, so chase runs along the strand.
- The patterns:
  - **Steady:** base colours.
  - **Twinkle:** hash(seed, i, t/4) picks a few dim bulbs.
  - **Rainbow:** HSV hue = (i·k + t·s) mod 1.
  - **Fade:** sin(t·ω) brightness.
  - **Chase:** (i + t/2) mod 3 == 0.

**Performance (hundreds of bulbs).**
- Use one block entity per cell with a few bulbs each, so a hundred cells means a few hundred quads. That is trivial.
- Keep the per-frame cost low:
  - Allocate nothing per frame.
  - Reuse the render state, which is created once per renderer use.
  - Use precomputed bulb offsets.
  - Use one render type per renderer, so draws batch.
  - Use cheap integer hashes instead of `Random`.
- Lower `getViewDistance()` to about 64 blocks. **[unconfirmed]:** the vanilla default value.
- When the lights are off, skip the renderer entirely (return early or submit nothing). The chunk mesh already shows dark bulbs.
- Never call `sendBlockUpdated` for animation. Re-mesh only when edges or colours change, as in the Sorting Pipes `loadAdditional` → `sendBlockUpdated` pattern [sp].

## 3. Real light

- `BlockBehaviour.Properties.lightLevel(ToIntFunction<BlockState>)` exists [javap]. `BlockStateBase.getLightEmission()` takes **no arguments** [javap], so light can depend on the block state only.
- Light emission from block entity data is **not possible** in vanilla or Fabric. NeoForge has a level-aware `getLightEmission`, but Fabric does not [mem].
- Use `lit` → 15 (or 12), unlit → 0. That gives 2 states per light block.
- Vanilla `LightBlock` has `LEVEL` 0–15 [javap]. It is not needed here.
- `emissiveRendering(Predicate<BlockState>)` exists [javap] and makes the mesh draw full-bright when `lit`, which is useful for the chunk-mesh sockets.
- A strand toggles at most `cap` blocks at once, only on redstone edges, so light recalculation cost is bounded.
- Optionally rate-limit fast redstone clocks: ignore toggles more often than every 4 ticks per controller.

## 4. Wiring: controller and strand

**Strand.**
- A strand is the light cells connected through their 26 neighbours. Simpler alternative: face plus edge neighbours (18).
- Any `xmas:lights` cell within that neighbourhood joins. This is cheap and forgiving, and gutters that turn corners just work.

**Controller.**
- The controller is a block placed touching a strand cell (face neighbour).
- Its block entity holds `pattern`, `seed`, `startTick` and an optional colour scheme.
- The state is `powered` only, which mirrors `hasNeighborSignal`, as `RedstoneLampBlock` does with `LIT` [javap: `RedstoneLampBlock.LIT`].

**Discovery: flood fill, server only.**
- Fill when a controller is placed, when a light cell is placed or broken next to a strand, or on a manual wrench click.
- It is a breadth-first search from the controller over light cells, with a `cap` of 256 cells (configurable) and a visited `LongOpenHashSet`.
- Each cell gets `controllerPos` and `firstBulbIndex` in its block entity, plus `setChanged` and one sync.
- When a cell breaks, re-flood from the `controllerPos` it held. Cells that are now unreachable get their `controllerPos` cleared and go unlit.
- If a fill reaches a cell that already belongs to another live controller, stop there and show "two controllers" particles. That is better than silently merging.

**Power.**
- When `powered` changes, the controller walks its cached member list and sets `lit` on each cell. It stores the members in its block entity, or re-floods.
- Lights with no controller: decide whether they light when directly powered (`steady`), or stay off. Proposed: they read a direct redstone signal with the steady pattern, so a controller is optional.

**Client.**
- A light's renderer reads the controller block entity through `level.getBlockEntity(controllerPos)`. If it is missing or unloaded, the light falls back to steady.
- A pattern change therefore syncs only the controller block entity.

## 5. Tree decorations and dyeing

**Placement.**
- The potted tree is made of the mod's own radiata needles, so a variant block is available. Clicking needles with an ornament swaps the block for `decorated_needles`.
- `decorated_needles` keeps the same model and tint. It has no `DISTANCE`, because it is always persistent, which suits a potted tree.
- Its block entity holds `List<Ornament(face, slot 0..3, kind, argb)>`. Four slots per face gives up to 24 per block, but cap it at about 4 for looks.
- The hit vector picks the face and slot. For DESIGN §2 "next free spot", walk the tree's needle blocks in a stable order.
- Rejected: separate ornament blocks in the air next to the leaves.
  - They block space.
  - They float outside the leaf volume.
  - They double the block count.

**Rendering.**
- Ornaments go in the chunk mesh through a `CustomUnbakedBlockStateModel` (needle part + ornament parts), using render data as `PipeNodeModel` does [sp].
- Colour comes from the per-quad colour in the emitter. **[unconfirmed]:** the exact `QuadEmitter` colour/tint method names in fabric-renderer-api-v1 for 26.3.
- No renderer is needed, so a hundred ornaments cost nothing per frame. Glowing stars use `emissiveRendering`, or a renderer only if they animate.

**Dyeing [javap + vanilla data in the jar].**
- `DataComponents.DYED_COLOR : DataComponentType<DyedItemColor>`. There is also `DataComponents.DYE : DyeColor`, which is on dye items [unconfirmed: what it is used for].
- The recipe class is `net.minecraft.world.item.crafting.DyeRecipe`, with JSON type `minecraft:crafting_dye`. Vanilla's `data/minecraft/recipe/leather_helmet_dyed.json`:
  `{"type":"minecraft:crafting_dye","dye":"#minecraft:dyes","group":"dyed_armor","result":{"id":"minecraft:leather_helmet"},"target":"minecraft:leather_helmet"}`
  Copy it for `xmas:bauble` and `xmas:star` with `target`/`result` = the mod's item.
- Item model tint, from vanilla `items/leather_helmet.json`: `"tints":[{"type":"minecraft:dye","default":-6265536}]` (class `net.minecraft.client.color.item.Dye`).
- The tag `#minecraft:cauldron_can_remove_dye` exists. Add baubles to it so a cauldron washes the colour off [unconfirmed: whether a tag entry alone is enough].
- When an ornament is placed, copy its `DYED_COLOR` rgb into the ornament's `argb` in the block entity. Breaking or removing it drops an item with that component.

## 6. Existing mods: learn from them, don't copy them

- **Fairy Lights (pau101) and its ports:** Fabric/NeoForge "Fairy Lights" (Modrinth OuLVx5LM), and NeoForge 1.21.1 "Fairy Lighting".
  - Fastener-to-fastener catenary strings up to 32 blocks, with slack set by string or stick.
  - Mixed bulb types on one string, and on/off by right-click.
  - Lesson: mixing colours by crafting is nice. Avoid duplicating sagging strings for now.
- **DecorationX: Christmas** (Modrinth BC84wYkA / 7COzXwtc, also on CurseForge).
  - Twinkle lights in 6 colours, icicle lights, Moravian stars, light-up reindeer, window candles, lamp posts.
  - An advent-calendar structure.
  - The licence forbids reusing its assets or code.
  - **[unconfirmed]:** a search summary claimed 26.3 support. If true, it is the closest overlap, so differentiate with edge runs, controller patterns and the cut-tree mechanic.
- **Festive Frenzy** (Fabric, 1.20/1.21).
  - Fairy lights in 6 variants, and a star that "makes nearby blocks shine".
  - Throwable and explosive baubles, presents, gingerbread blocks.
  - Lesson: playful item uses are popular.
- **Seasonal Decorations** (Winter & Christmas; 1.21.10 per its listing), **Mama's MerryMaking**, **Winterly** (1.21 winter cosmetics).
  - These are mostly static decor blocks.
  - None has seen gutter-edge lights with redstone-controlled patterns [mem/web; not exhaustively checked].

Sources:
- https://modrinth.com/mod/fairy-lighting
- https://modrinth.com/project/OuLVx5LM
- https://modrinth.com/mod/BC84wYkA
- https://www.curseforge.com/minecraft/mc-mods/decorationx-christmas
- https://modrinth.com/mod/festive-frenzy
- https://modrinth.com/mod/seasonal-decorations
- https://www.curseforge.com/minecraft/mc-mods/fairy-lights
