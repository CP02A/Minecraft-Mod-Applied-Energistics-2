# Fabric port: gap analysis (2026-11-21)

AE2 sources (unchanged NeoForge code) vs the shim copied from Mekanism (`shim/src/main/java/appeng/shim/neoforged/**`)
and its Fabric backends (`fabric/src/main/java/appeng/fabric/**`). Read `docs/fabric-port.md` first.
Paths below are relative to `src/{main,client}/java/appeng/`. Compile errors: `fabric/build/port-reports/` (regenerate
with `./gradlew :fabric:compileJava > fabric/build/port-reports/compile-errors.txt 2>&1` and
`python -I fabric/compile_error_summary.py fabric/build/port-reports/compile-errors.txt fabric/build/port-reports/compile-errors-summary.md`).
At commit b60916302: 295 errors (GuideME users compile against the NeoForge GuideME jar, compileOnly).

## 1. Missing shim types

FML / loader:
- `fml.loading.FMLLoader` — `util/Platform` (`getCurrentOrNull()` x2), `mixins/ConfigPlugin` (`getCurrent().getLoadingModList()`; mixin plugin, runs before mod construction → needs a Fabric-loader backed version)
- `fml.loading.moddiscovery.ModInfo` — `mixins/ConfigPlugin`
- `fml.util.thread.SidedThreadGroups` — `util/Platform` (SERVER group, 3 uses; Fabric server thread isn't in a special ThreadGroup → needs another check)
- `fml.DeferredWorkQueue` — `client/api/renderer/parts/RegisterPartRendererEvent` (also `super(container, workQueue)`; shim `ParallelDispatchEvent` only has `(ModContainer)`)
- `fml.ModWorkManager` + member `ModLoader.dispatchParallelEvent(...)` — `client/renderer/parts/PartRendererDispatcher`
- `neoforge.common.util.FakePlayerFactory` — `util/Platform:269`
- `neoforge.registries.GameData` (`getBlockStateIDMap()`) — `core/network/clientbound/BlockTransitionEffectPacket` (→ `Block.BLOCK_STATE_REGISTRY`)

Common:
- `transfer.EmptyResourceHandler` — `api/inventories/EmptyInternalInventory`, `api/upgrades/EmptyUpgradeInventory`, `parts/p2p/ResourceHandlerP2PTunnelPart`
- `transfer.energy.EmptyEnergyHandler` — `parts/p2p/FEP2PTunnelPart`
- `common.extensions.IMenuTypeExtension` — `menu/implementations/MenuTypeBuilder:191` (EVERY AE2 menu type)
- `event.entity.player.PlayerDestroyItemEvent` — `menu/implementations/QuartzKnifeMenu` (posted)
- `event.server.ServerAboutToStartEvent` — `core/AppEngBase`, `server/services/ChunkLoadingService` (fire from Fabric SERVER_STARTING)
- `event.RegisterGameTestsEvent` — `core/AppEngBase`
- `common.world.NeoForgeEnvironmentAttributes` — `init/worldgen/InitBiomes` (spatial storage dim: CUSTOM_WEATHER_EFFECTS/CLOUDS/SKYBOX)

Client:
- `client.model.quad.MutableQuad` — `client/render/CubeBuilder`, 6 `thirdparty/codechicken/lib/model/pipeline/transformers/*` (main source set), `client/render/cablebus/FacadeBuilder`
- `client.model.quad.QuadTransforms` — `client/model/P2PFrequencyPartModel`, `client/model/PlanePartModel`, `client/render/model/MeteoriteCompassModel`, `client/renderer/blockentity/MEChestRenderer`
- `client.model.quad.UVTransform` — `client/render/CubeBuilder`
- `client.network.event.RegisterClientPayloadHandlersEvent` — `client/AEClientboundPacketHandler` (CRITICAL: all clientbound handlers)
- `client.event.ExtractLevelRenderStateEvent` — `client/areaoverlay/AreaOverlayRenderer`
- `client.event.RegisterCustomEnvironmentEffectRendererEvent` — `client/AppEngClient`
- `client.Custom{Clouds,Skybox,WeatherEffect}Renderer` — `client/renderer/spatialstorage/SpatialStorage*Renderer`

Datagen-only (exclude datagen providers from Fabric like Mekanism; datagen stays NeoForge): `GatherDataEvent`, `ParticleDescriptionProvider`, `CustomBlockStateModelBuilder`, `UnbakedMutator`, `BlockTagCopyingItemTagProvider`, `DataMapProvider`, `NeoForgeDataMaps`, `RaidHeroGift`. Note main code depends on some `appeng.datagen` classes (e.g. `ConventionTags`) — keep those.

Existing types missing members:
| Shim type | Missing | AE2 site |
|---|---|---|
| `fml.ModLoader` | `dispatchParallelEvent` | `PartRendererDispatcher:34` |
| `fml.event.lifecycle.ParallelDispatchEvent` | ctor `(ModContainer, DeferredWorkQueue)` | `RegisterPartRendererEvent` |
| `network.PacketDistributor` | `sendToPlayersNear` | `core/AppEngBase:297`, `blockentity/crafting/MolecularAssemblerBlockEntity:465` |
| `common.CommonHooks` | `onLeftClickBlock` | `core/network/serverbound/PartLeftClickPacket:46` |
| `event.EventHooks` | `onExplosionDetonate` | `entity/TinyTNTPrimedEntity:201` |
| `common.extensions.IBlockExtension` | `getAppearance`, `isLadder`, `canEntityDestroy` (@Override) | `block/networking/CableBusBlock:148,351`, `block/spatial/MatrixFrameBlock:89` |
| `common.extensions.IBlockStateExtension` | `getAppearance` (calls) | `client/render/cablebus/FacadeBuilder:222`, `client/render/model/QuartzGlassModel:263,270` |
| `client.extensions.BlockStateModelExtension` | `createGeometryKey`, `particleMaterial(BlockAndTintGetter, BlockPos, BlockState)` | `client/model/PaintSplotchesModel:102`, `client/render/model/SingleSpinnableVariant:38`, `client/render/cablebus/CableBusModel:170` |
| `client.extensions.BlockStateModelPartExtension` (missing) | `ambientOcclusion()`; also `materialInfo().ambientOcclusion()` (vanilla MaterialInfo lacks it) | `FacadeBuilder:250,308-309` |
| `common.extensions.IItemExtension` | `getCraftingRemainder(ItemStack)` | `blockentity/misc/VibrationChamberBlockEntity:298` |

Other compile error groups: `PayloadRegistrar.playToClient` signature (16), `RegistryFriendlyByteBuf` ctor (4), `ClientboundPacket`→`Packet<?>` (2), NeoForge-patched vanilla APIs: `ItemStackTemplate`→`ItemStack` (4), `SavedDataType<>` inference (3), `CreativeModeTab.builder` (2), `add(TagEntry)` (2), `KeyConflictContext`→`Type` (2), `Identifier`→`String` (4).

## 2. Silent hooks (compile, but no-op on Fabric unless called)

Already hooked by the Mekanism-derived backends: `onItemUseFirst` (10 overrides), `doesSneakBypassUse`, `shouldCauseReequipAnimation`, `getModelData` + `requestModelDataUpdate`, `onChunkUnloaded`, `invalidateCapabilities`, level-aware `getCloneItemStack`, `onBlockExploded`, `onCaughtFire` (verify TinyTNT path), `writeClientSideData` for menus.

NOT hooked:
- `IMenuProviderExtension.shouldTriggerClientSideContainerClosingOnOpen` — `MenuTypeBuilder:161`
- `IBlockExtension.onNeighborChange(state, LevelReader, pos, neighbor)` — `CableBusBlock:331` (NeoForge calls from `Level#updateNeighbourForOutputSignal`)
- `IBlockExtension.getPistonPushReaction(BlockState)` — `BuddingCertusQuartzBlock`, `CertusQuartzClusterBlock` (POPPED)
- `IBlockExtension.isLadder` — `CableBusBlock` (missing in shim too; `LivingEntity#onClimbable`)
- `IBlockExtension.canEntityDestroy` — `MatrixFrameBlock` (dragon/wither; missing in shim)
- `getAppearance` (block + state) — facades (missing in shim; map onto Fabric `FabricBlock`/`FabricBlockState#getAppearance`, check injected-interface conflict)
- `IClientBlockExtensions.addHitEffects`/`addDestroyEffects` — `client/block/cablebus/CableBusBlockClientExtensions`
- `IBlockEntityRendererExtension.getRenderBoundingBox` — `SkyStoneChestRenderer:105`
- `IEntityWithComplexSpawn` — `entity/TinyTNTPrimedEntity`
- AE2's own `ae2.mixins.json` targets (AnvilMenu, ChunkMap, EnchantmentHelper, ItemEntity, MinecraftServer, StructureTemplate, TestCommand, TestInstanceBlockEntity + 6 client) — verify targets exist in unpatched vanilla (`defaultRequire` 1); `ConfigPlugin` needs FMLLoader/ModInfo.

## 3. Events not fired on Fabric

Server/common: `ModConfigEvent.Loading/Reloading` (`core/AEConfig:58,63` — config never syncs! fire from Forge Config API Port events), `RegisterGameTestsEvent`, `ServerAboutToStartEvent`.
Client: `RegisterClientPayloadHandlersEvent` (critical), `RegisterClientTooltipComponentFactoriesEvent`, `InitializeClientRegistriesEvent`, `RegisterClientCommandsEvent`, `RegisterRangeSelectItemModelPropertyEvent`, `RegisterCustomEnvironmentEffectRendererEvent`, `InputEvent.Key`, `ExtractLevelRenderStateEvent`, client `PlayerInteractEvent.LeftClickBlock` (`BlockAttackHook`), AE2's `RegisterPartRendererEvent` (needs `dispatchParallelEvent`).
Everything else AE2 listens to is fired (registries, capabilities, payloads, ticks, level/chunk, commands, reload listeners, client registration events...).

## 4. Resources

- Data map `data/neoforge/data_maps/villager_profession/raid_hero_gifts.json` — not registered/applied on Fabric.
- Biome attributes `neoforge:custom_weather_effects|custom_skybox|custom_clouds` in `data/ae2/worldgen/biome/*` — not registered.
- Model JSON `render_type` (45 uses in `assets/ae2/models`) — nothing to do: NeoForge 26.3 no longer reads it either (dead key; since 26.1 the chunk layer comes from the sprite's transparency, `ChunkSectionLayer.byTransparency`, on both loaders).
- `META-INF/services/appeng.api.integrations.igtooltip.TooltipProvider` points at an excluded integration class — ensure ServiceLoader tolerates it.
- `c:` tags: spot-check `glass_blocks/cheap`, `relocation_not_supported`, `budding_blocks`, `buds`, `clusters` vs Fabric conventional tags.
- Already handled: `neoforge:conditions` (`not`, `tag_empty`), `neoforge:difference` ingredient, `neoforge_data.light_emission` in models, access transformer → access widener, `ae2:*` custom blockstate/item models.

## 5. Work areas (one agent / worktree each)

| | Area | Owns |
|---|---|---|
| A | Build scope, FML, lifecycle, config, data/resources | `fabric/build.gradle` exclusions (datagen), shim `fml/**`, `FakePlayerFactory`, `GameData`, `ServerAboutToStartEvent`, `RegisterGameTestsEvent`, ModConfigEvent firing, `ConfigPlugin`/`Platform` support, raid hero gift data map, `c:` tags, service file, NeoForge-patched vanilla API diffs in common code (`ItemStackTemplate`, `SavedDataType`, `CreativeModeTab.builder`, `TagEntry`, `Identifier`) |
| B | Transfer & capabilities | shim `transfer/**` (`EmptyResourceHandler`, `EmptyEnergyHandler`), fabric `shim/transfer/**`; AE2 adapters, P2P, external storage vs Fabric Transfer API + Team Reborn Energy |
| C | Networking & menus | `RegisterClientPayloadHandlersEvent`, `PayloadRegistrar`, `RegistryFriendlyByteBuf`, `ClientboundPacket`, `PacketDistributor.sendToPlayersNear`, `IMenuTypeExtension`, `PlayerDestroyItemEvent`, `shouldTriggerClientSideContainerClosingOnOpen` |
| D | Client models & quads | shim `client/model/quad/**`, `BlockStateModelExtension` members, `BlockStateModelPartExtension`, `render_type` JSON, codechicken pipeline, CubeBuilder/FacadeBuilder render side |
| E | Common extension hooks | `IBlockExtension`/`IBlockStateExtension` (`getAppearance`, `isLadder`, `canEntityDestroy`), `CommonHooks.onLeftClickBlock`, `EventHooks.onExplosionDetonate`, `IItemExtension.getCraftingRemainder`, mixins for onNeighborChange, piston push reaction, ladder, entity destroy, complex spawn |
| F | Client events & spatial storage environment | missing client events + firing, `Custom*Renderer`, `NeoForgeEnvironmentAttributes`, `ExtractLevelRenderStateEvent`, `DeferredWorkQueue`/`ModWorkManager`/`dispatchParallelEvent`, `addHitEffects`/`addDestroyEffects`, `getRenderBoundingBox`, `InputEvent.Key`, client LeftClickBlock |

Overlap rules: E owns `IBlockExtension.java`/`IBlockStateExtension.java` (D only consumes `getAppearance`); C owns `RegisterClientPayloadHandlersEvent` (F only fires client registration events generally); A owns `fabric/build.gradle` exclusions.

## Transfer test matrix

How AE2 interoperates on Fabric (area B). AE2's code keeps using NeoForge's `Capabilities.{Item,Fluid,Energy}.{BLOCK,ITEM}`
with `ResourceHandler`/`EnergyHandler`/`ItemAccess`; `fabric/.../shim/transfer/CapabilityBridge` connects them to the
standard Fabric APIs (isolation rule 6):

- AE2 -> Fabric: every `ae2` block/item with a provider of the NeoForge capability is registered with `ItemStorage.SIDED`,
  `FluidStorage.SIDED`, `EnergyStorage.SIDED` (Team Reborn Energy) and `ItemStorage.ITEM`/`FluidStorage.ITEM`/`EnergyStorage.ITEM`
  (`ResourceHandlerStorage`, `EnergyHandlerStorage`, `ItemAccessContext`).
- Fabric -> AE2: blocks/items **without any** shim provider of the capability fall back to the Fabric lookups
  (`FabricStorageResourceHandler`, `StorageEnergyHandler`, `ContextItemAccess`). Vanilla chests, barrels, hoppers, furnaces,
  shulker boxes, composters, bundles and buckets use the shim's NeoForge providers (`CapabilityHooks`), not Fabric's
  `InventoryStorage`; everything else vanilla (cauldrons, potions...) and every other mod goes through Fabric.
- Units: items 1:1; fluids 1 mB = 81 droplets (`FluidConstants.BUCKET / 1000`). AE2 only moves whole mB: Fabric amounts are
  floored, a partial-mB remainder in a Fabric tank is invisible to AE2, and containers with fixed non-mB amounts (glass
  bottles, 27000 droplets) can be neither filled nor drained by AE2. Energy 1 FE = 1 E (Team Reborn); AE2's `PowerUnit.FE`
  ratio applies on top; amounts are saturated to `int` per operation.
- Transactions: the shim's `Transaction` wraps Fabric's native transaction, so AE2's `SnapshotJournal`s
  (`InternalInventoryResourceHandler`, `InsertionOnlyResourceHandlerWithJournal`, `GenericStackInv`...) take part in Fabric
  transactions opened by other mods, and AE2's `Transaction.openRoot()` throws if a Fabric transaction is already open on the
  thread (same rule as NeoForge).
- Invalidation: `BlockCapabilityCache`s (storage/import/export buses, P2P outputs, pattern provider targets) are invalidated
  on block entity placement/removal (`BlockEntityMixin`), chunk load/unload and, Fabric only, whenever a block is replaced by
  another block (`LevelChunkCapabilityMixin`), since Fabric mods never call `invalidateCapabilities`.
- Non-slotted Fabric storages (`CombinedStorage`, drawer/barrel controllers) are exposed with one index per non-empty view,
  captured on `size()`; index based insert/extract on them goes to the whole storage.
- AE2's own block capabilities (`AECapabilities.ME_STORAGE`, `CRAFTING_MACHINE`, `GENERIC_INTERNAL_INV`,
  `IN_WORLD_GRID_NODE_HOST`, `CRANKABLE`) are shim-only: they work between AE2 blocks (and Fabric addons compiled against
  the shim), but are not exposed through a Fabric API lookup. Proxyable/non-proxyable marks are metadata only, as on NeoForge.

Fabric game tests (later phase). "Fabric test block/item" means a test-only block/item implementing the Fabric API directly
(`SingleVariantStorage`/`SimpleEnergyStorage`/`InventoryStorage` of a test block entity, a `CombinedStorage`, test items with
`FluidStorage.ITEM`/`EnergyStorage.ITEM`, e.g. `FullItemFluidStorage`/`SimpleEnergyItem`), so that the bridge is exercised
rather than the shim's vanilla providers. Run each row with a committed and an aborted (simulated) outer transaction where it
applies. AE2's existing NeoForge `@TestPlot`s that should also pass on Fabric are given in brackets.

| # | Setup | Direction | Expected |
|---|---|---|---|
| T1 | ME interface (block and part) stocking 64 iron ingots; Fabric extractor using `ItemStorage.SIDED` on it | Fabric -> AE2 | `StorageUtil.move` takes the ingots; aborted transaction leaves the interface unchanged; interface restocks [`interface_part_caps`, `interface_slot_filtering`] |
| T2 | ME interface configured for iron and water | Fabric inserts via `ItemStorage.SIDED`/`FluidStorage.SIDED` | Items accepted only in configured slots; 81000 droplets accepted as 1000 mB, 40 droplets returns 0, 81040 returns 81000 |
| T3 | Storage bus on a vanilla chest and a double chest | AE2 -> vanilla (shim provider) | Contents listed, insert/extract round trip [`double_chest_storage_bus`, `export_from_storagebus`, `import_into_storagebus`] |
| T4 | Storage bus on a Fabric test block with a slotted `InventoryStorage`, and on one with a non-slotted `CombinedStorage` of 3 single slots holding different items | AE2 -> Fabric | All 3 items listed (regression test for the non-slotted fix); extract by key works; "extractable only" hides a slot whose `extract` returns 0 |
| T5 | Storage bus on a Fabric tank holding 1000 mB + 40 droplets | AE2 -> Fabric | Network shows 1000 mB; extracting 1000 mB leaves 40 droplets; inserting near capacity moves whole mB only |
| T6 | Storage bus on a water cauldron (Fabric `CauldronStorage` via the fallback); then break it and place an empty cauldron | AE2 -> Fabric | 1000 mB water listed and extractable; after the replacement the bus re-queries (invalidation mixin) [`import_from_cauldron`] |
| T7 | Storage bus facing a Fabric storage block without block entity, replaced by another such block | invalidation | Bus contents update right after the block change (`LevelChunkCapabilityMixin` fires the `registerCapabilityListener` listener) |
| T8 | Import and export bus (items and fluids) on a Fabric test inventory/tank | AE2 -> Fabric | Import pulls into the network, export pushes the configured key [`import_and_export_in_one_tick`, `export_bus_dupe_regression`, `import_on_pulse_transactioncrash`] |
| T9 | Item P2P: Fabric extractor inserts into the input, output faces a Fabric inventory | Fabric -> AE2 -> Fabric | Items pass in one transaction; aborted transaction leaves both ends unchanged [`p2p_items`, `p2p_recursive_item`] |
| T10 | Fluid P2P: input fed through `FluidStorage.SIDED`, output on a Fabric tank and on a cauldron | Fabric -> AE2 -> Fabric | Whole-mB transfer as in T2; cauldron fills with exactly 1000 mB [`p2p_fluids`] |
| T11 | FE P2P: Team Reborn `SimpleEnergyStorage` pushes into the input, output on a TR consumer | Fabric -> AE2 -> Fabric | Energy arrives 1:1; `EnergyStorage.SIDED.find` on the tunnel is non-null only on its side [`p2p_energy`] |
| T12 | Energy acceptor (block and part), controller, inscriber, charger, growth accelerator fed by a TR storage | Fabric -> AE2 | Insert of N E stores N FE converted to AE; `insert(Long.MAX_VALUE)` doesn't overflow [`ExternalEnergyTestPlots` `fe_*`, with the debug generator replaced by a TR storage] |
| T13 | Energy acceptor next to a TR consumer pulling energy | AE2 -> Fabric | `EnergyStorage.SIDED` of the acceptor extracts 0 (AE2 never exports power) |
| T14 | Wireless terminal / portable cell in a player slot (`ContainerItemContext.ofPlayerSlot`), stack size 1 and 2 | Fabric charger -> AE2 item | `EnergyStorage.ITEM.find` non-null; insert charges the stack in place (slot exchanged), each item of a stack of 2; aborted transaction leaves it uncharged |
| T15 | AE2 charger holding a Fabric test item with only `EnergyStorage.ITEM` | AE2 -> Fabric item | Not charged (AE2 only charges `IAEItemPowerStorage`, as on NeoForge) |
| T16 | Fluid terminal / interface fill and drain with a Fabric test fluid container item (1 bucket) and a water bottle | AE2 -> Fabric item | Test item: 1000 mB moves both ways, carried stack exchanged through `ContextItemAccess`/`ItemAccessContext`. Water bottle: nothing moves and nothing is lost (27000 droplets isn't whole mB) |
| T17 | P2P attunement with a Fabric tank item (`FluidStorage.ITEM`) and a TR battery item (`EnergyStorage.ITEM`) | AE2 -> Fabric item | Tunnel attunes to fluid P2P / FE P2P (`InitP2PAttunements` via the item fallback) |
| T18 | Pattern provider pushing to a Fabric test machine (`InventoryStorage`), blocking mode on | AE2 -> Fabric | Inputs pushed, blocking mode waits while the machine holds them; pattern access terminal groups the machine [`PatternProviderPlots`] |
| T19 | Pattern provider -> molecular assembler; interface <- storage bus of another network; crank on a charger | AE2 <-> AE2 (shim-only caps) | `CRAFTING_MACHINE`, `ME_STORAGE`, `GENERIC_INTERNAL_INV`, `CRANKABLE`, `IN_WORLD_GRID_NODE_HOST` resolve [`interface_to_interface_different_networks`, `AutoCraftingTestPlots`] |
| T20 | Test opens a Fabric transaction, inserts into an ME interface through `ItemStorage.SIDED`, aborts a nested transaction, then commits the outer one | transaction nesting | AE2's journals revert with the nested abort, apply with the outer commit, root-commit callbacks (`sendChangeNotification`) fire once after the outer commit [`InternalInventoryTransactionTestPlots`] |
