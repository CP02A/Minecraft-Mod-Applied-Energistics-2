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
