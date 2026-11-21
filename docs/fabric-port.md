# Fabric port

AE2 is ported to Fabric with the same approach as the Mekanism Fabric port (`Minecraft-Mod-Mekanism`, branch
`multiloader-fabric`, `docs/multiloader.md`): AE2's code stays written against NeoForge's API, and a shim implements the
NeoForge APIs AE2 uses on top of Fabric. Unlike Mekanism, the sources are **not** moved into a `common/` directory:
the root project stays the unchanged NeoForge build, so upstream merges stay easy.

The isolation rules of the ports (`Minecraft-Mod-EnderIO/docs/Isolation-rules.md`) are binding.

## Layout

| Project  | Compiles against | Contents |
|----------|------------------|----------|
| root (`:`) | NeoForge (ModDevGradle) | AE2 as before: `src/main`, `src/client`, `src/generated/resources`, tests, datagen. Never depends on `:shim`/`:fabric` |
| `shim/`  | Vanilla Minecraft only (NeoForm `neo_form_version`) | Fabric implementation of the subset of NeoForge's API AE2 uses, in `appeng.shim.neoforged.*` (NeoForge's `net.neoforged.*` relocated). Copied from Mekanism's shim (`mekanism.shim.*` -> `appeng.shim.*`); mostly NeoForge code, LGPL-2.1 (`shim/LICENSE-NeoForge.txt`) |
| `fabric/` | Fabric Loader + Fabric API (Loom, no mappings) + `:shim` | Fabric entrypoints, the shim's Fabric backends and mixins, and AE2's sources copied from the root project |

- `shim/` shades and relocates its libraries: NeoForge's event bus -> `appeng.shim.neoforged.bus`, typetools ->
  `appeng.shim.lib.typetools`, maven-artifact -> `appeng.shim.lib.maven`. `:fabric` consumes the shaded jar and nests
  it (mod id `ae2_shim`). Loader specific functionality goes through the service interfaces in
  `appeng.shim.neoforged.neoforge.shim` (`ShimServices`), implemented in `fabric/src/main/java/appeng/fabric/shim`.
  Everything the shim registers uses the `ae2_shim` namespace.
- `fabric/src/main/java/appeng/fabric/`
  - `AE2Fabric`/`AE2FabricClient`: Fabric `main`/`client` entrypoints (start `ShimModLoader`).
  - `AE2ShimMod`/`AE2ShimClientMod`: the `ae2_shim`/`ae2_shim_client` entrypoints, the equivalents of AE2's `@Mod`
    classes (`AppEngServer` on the dedicated server, `AppEngClient` on the client).
  - `shim/`: generic backends copied from Mekanism (`ShimModLoader`, registries, networking, attachments, data maps,
    biome modifiers, `transfer/` = NeoForge transfer API <-> Fabric Transfer API / Team Reborn Energy, `client/` =
    client events and model bridges).
  - `mixin/`: generic hook mixins copied from Mekanism (`ae2-fabric.mixins.json`) and the generated `mixin/shim`
    interface-injection mixins (`ae2-shim.mixins.json`). AE2's own `ae2.mixins.json` is loaded as well.
- Generated, committed glue: `fabric/gen_fabric_glue.py <merged MC jar>` regenerates `ae2.accesswidener` (from AE2's
  and the shim's access transformers plus `fabric/fabric-accesstransformer.cfg`), the `loom:injected_interfaces` of
  `fabric.mod.json` and `mixin/shim/*`. Re-run it after changing `src/main/resources/META-INF/accesstransformer.cfg`
  or `shim-injected-interfaces.json`. The merged jar is `~/.gradle/caches/fabric-loom/26.3/minecraft-merged.jar`.

## Source sync and reference rewriting

`:fabric` does not compile the root sources in place (IntelliJ can't share a content root between two modules). The
`syncMainSources`/`syncClientSources` tasks copy `src/main/java` and `src/client/java` into
`fabric/build/generated/ae2{Main,Client}Sources`, and both are compiled into Fabric's single `main` source set (one
mod, like the NeoForge jar). While copying, `relocateShimReferences` rewrites every reference to a class **the shim
provides** from `net.neoforged.X` to `appeng.shim.neoforged.X` (the list is built from the shim's source tree), plus
`net.neoforged.bus.*` and `org.apache.maven.*`. References to NeoForge classes the shim lacks stay `net.neoforged.*`
and fail to compile: add the class to the shim (it is then rewritten automatically). NeoForge's config API
(`ModConfigSpec`, `fml.config`) keeps its name; Forge Config API Port provides it.

**Never edit the copies in `fabric/build/generated`.** Fix AE2 code in `src/`, and keep it compiling on NeoForge
(`./gradlew compileJava compileClientJava`). Fabric-only replacements of AE2 classes are not set up yet; if needed,
follow Mekanism (same named class in `fabric/src/main/java`, excluded from the sync).

`processResources` adds `src/main/resources`, `src/client/resources` and `src/generated/resources`, moves
`data/*/neoforge/{biome,structure}_modifier` to `data/*/ae2_shim/...` and expands `fabric.mod.json`.

## Member prefixing

Isolation rule 4: every member AE2 adds to a vanilla (or other foreign) class carries the prefix `ae2$`, so that it
can't clash with the same member another mod adds. This matters most for the other NeoForge-shim ports: Mekanism's shim
injects the same NeoForge extension interfaces (`IBlockExtension`, `IItemExtension`, `IAttachmentHolder`, ...) with the
same default methods into the same vanilla classes, and two unrelated defaults with the same signature make the JVM
throw `IncompatibleClassChangeError` when the method is called.

AE2's sources (`src/`, shared with NeoForge) call and override these methods by NeoForge's names (`state.isLadder(...)`,
`TinyTNTBlock#onCaughtFire`), so the renaming happens in the **compiled classes** (`buildSrc`,
`appengbuild.prefix.MemberPrefixer`, ASM). Renaming in the source sync was the alternative; it was rejected because it
would need Java-aware rewriting of every call site and override (a call's target depends on the receiver's type, which
regex rewriting can't know), and the shim's own sources would have to be renamed too (others edit them in parallel).
On bytecode the owner and descriptor of every reference are explicit, and the rule below can be applied exactly.

- `:shim:prefixShimJar` (`shim/member-prefix.gradle`) renames the methods of the interfaces in
  `shim-injected-interfaces.json` and their shim super interfaces in the shaded jar, and writes the list of renamed
  methods into it (`META-INF/ae2-prefixed-members.txt`; report: `shim/build/reports/memberPrefix/report.txt`). The
  shim's `apiElements` (compiling) stay unprefixed, its `runtimeElements` (`:fabric`'s runtime classpath, dev runs and
  the nested jar of the release jar) are the prefixed jar.
- `:fabric:compileJava` (`fabric/member-prefix.gradle`) renames, right after compiling, the overrides, call sites and
  method references in `:fabric`'s classes (AE2's synced code, the backends, the mixins) with that list, in place. Dev
  runs, the jar and the checks only ever see prefixed classes. Reports: `fabric/build/reports/memberPrefix/<compile task>.txt` (the main classes and the two game test mods, which call the shim too).
- A reference `owner.name desc` (or a declaration in a class or mixin, whose closure includes its targets) is renamed
  when a renamed interface method with that name and descriptor is among `owner`'s supertypes, unless a foreign type
  among them (vanilla, Fabric API, another mod) declares it too: then it really is that foreign method (e.g. Fabric's
  `FabricItemStack#getCraftingRemainder()` or `FabricTooltipFlag#shouldDisplayAllInformation()`).
- An interface method keeps its name if it overrides a method of a foreign super interface
  (`UnbakedModelExtension#resolveDependencies`) or if a vanilla class implementing the interface declares it (it then
  implements it, like on NeoForge: `MutableDataComponentHolder#set/update/...` on `ItemStack`). These are listed as
  "kept" in the shim report and in `ALLOWED_MEMBERS` of `check_injected_interfaces.py`.
- Members added by AE2's own mixins and interfaces (`appeng.fabric.*`) are prefixed in the sources (`ae2$...`,
  `@Unique`). Methods that implement Fabric API or vanilla methods keep their names and are allow-listed.
- `loom:injected_interfaces` and the mixin configs only name interfaces and classes, so they stay as they are. Loom's
  interface injection still uses the unprefixed shim, as the sources compile against NeoForge's names.
- Fabric API hooks on vanilla classes that two ports would both add can't be prefixed. `FabricItem`'s
  `allowComponentsUpdateAnimation`/`allowContinuingBlockBreaking` are therefore not added to `Item` by a mixin any
  more: `MemberPrefixer` generates them in each AE2 class that overrides `IItemExtension#shouldCauseReequipAnimation`/
  `#shouldCauseBlockBreakReset` (currently `AEBasePoweredItem`), calling `appeng.fabric.shim.ItemHookBridges`
  (`memberPrefixBridges` in `fabric/member-prefix.gradle`). Mixins that only resolved a clash between the shim's and
  Fabric API's defaults (`ItemStackDefaultMixin`, `TooltipFlagDefaultMixin`) are gone: the shim's defaults are
  prefixed now. `EnchantmentsPredicateMixin` (NeoForge's `IItemExtension#getAllEnchantments` in enchantment item
  predicates) is gone too: no AE2 item overrides that hook, so it only behaved like vanilla. Bring it back as an
  injector (not an added `matches`) if one does. `UnbakedModelResolveDependenciesMixin` implements vanilla's
  `ResolvableModel#resolveDependencies` (empty) on vanilla's unbaked models, where every shim's
  `UnbakedModelExtension` default would otherwise clash.
- `checkInjectedInterfaces` (in `:fabric:check`) runs on the prefixed jar and classes with `--prefix ae2$`: it fails on
  conflicting defaults, on a method that an AE2 mixin and another mod's mixin both add to a class, and on any unprefixed
  member added to a foreign class (methods of injected interfaces and of AE2 interfaces implemented by mixins, members
  of AE2's mixins except `@Shadow`/injector handlers/private `@Unique` members) that isn't in `ALLOWED_MEMBERS` with a
  reason. `checkCompatInjectedInterfaces` adds the sibling ports' jars (Mekanism: 0 clashes).

Numbers (2026-11-21, full build): 244 methods of 83 shim interfaces renamed (8 kept); in the shim 113 classes changed (260
declarations, 148 references), in `:fabric` 171 classes (55 declarations, 227 references) and one bridge. An incremental
compile only reports the classes it recompiled.

Caveat: classes compiled by IntelliJ itself are not prefixed. Run the Fabric runs through Gradle (or let IntelliJ
delegate building to Gradle), otherwise AE2's overrides are not called by the prefixed shim.

## Exclusions (TODO(fabric))

`fabricSourceExclusions` / `fabricResourceExclusions` in `fabric/build.gradle`:

- Mod integrations without a Fabric 26.3 build of the mod: WTHIT, The One Probe, EMI, Curios' entrypoint. JEI, Jade
  and REI are compiled (see "Integrations").
- `appeng/datagen/**`: data generation stays NeoForge only (not a TODO).

The only source rewrite besides the shim relocation is `ModConfig.Type.LOCAL/SYNCED` -> `COMMON/SERVER` (Forge Config
API Port predates FML 12's renamed config types). NeoForge-added statics/constructors of vanilla classes can't be
shimmed; AE2 uses the vanilla spelling instead (e.g. `new CreativeModeTab.Builder(Row.TOP, 0)`).
- Everything importing `guideme.*` (GuideME is ported separately): `appeng/items/tools/GuideItem.java`,
  `appeng/client/AppEngClient.java`, `appeng/client/gui/AEBaseScreen.java`,
  `appeng/client/gui/implementations/PriorityScreen.java`, `appeng/client/gui/me/common/MEStorageScreen.java`,
  `appeng/client/gui/me/patternaccess/PatternAccessTermScreen.java`, `appeng/client/guidebook/**`; and the resources
  `META-INF/services/guideme.**`. The guidebook is not packaged.

Excluding `AEBaseScreen` breaks every screen (they all extend it), and `AppEngClient` everything that calls it,
including `AE2ShimClientMod`. These errors go away once GuideME is back.

## Integrations

JEI, Jade and REI are optional (isolation rule 8): compiled against the mods' Fabric builds (`compileOnly`, never
nested) and only loaded through the mods' own Fabric entrypoints in `fabric.mod.json`, so AE2 runs without them. Build
logic: the commented region "Integrations" in `fabric/build.gradle`; versions in `gradle.properties`.

| Mod | Version | Entrypoint -> class | Sources |
|-----|---------|---------------------|---------|
| JEI | `jei_fabric_version` 31.18.0.120 | `jei_mod_plugin` -> `appeng.client.integrations.jei.JEIPlugin` | AE2's `appeng/client/integrations/jei`, synced. JEI's Fabric fluid ingredient is `FabricTypes.FLUID_STACK` (`IJeiFluidIngredient`, FluidVariant + droplets): `FluidIngredientConverter` and `FluidBlockRenderer` are replaced by Fabric versions in `fabric/src/main/java` (excluded from the sync), and `NeoForgeTypes.FLUID_STACK` is rewritten to `FabricTypes.FLUID_STACK` while syncing |
| Jade | `jade_fabric_version` 26.3.5+fabric | `jade` -> `appeng.integration.modules.jade.JadeModule` | AE2's `appeng/integration/modules/jade` and `igtooltip` (with its `TooltipProvider` service file), unchanged |
| REI | `rei_fabric_version` 26.3.823 (+ Architectury 22.0.3, Cloth basic-math 0.6.1 for compiling) | `rei_client` -> `appeng.client.integration.rei.ReiClientPlugin` | Fabric only, in `fabric/src/main/java/appeng/{integration/modules,client/integration}/rei`: AE2's REI module as removed in 26.1 (`git show adf39bca8^`), ported to MC/REI 26.3 |

Dev runs: `./gradlew :fabric:runClient -PwithIntegrations` adds JEI and Jade, `-PwithRei` adds REI and Jade instead
of JEI (they shouldn't run together). Both also apply to `runServer`. Verified (log check, singleplayer world): JEI
starts with the `ae2:core` plugin (categories, recipes, `FacadeRegistryPlugin`, gui handlers), Jade loads `JadeModule`
on the client and the dedicated server, REI loads the `AE2` client plugin; AE2 also loads without any of them.

REI, what differs from the old module / is missing:
- REI 26 builds recipe displays on the server (`REICommonPlugin` + `DisplaySerializer`s). AE2 syncs its own recipe
  types to the client (`AppEngClient#getRecipeMapForType`, as used by the JEI plugin), so the REI displays are added
  client side and have no serializer (`getSerializer()` returns null): they are not persisted in REI's display
  history/favorites.
- No common/server plugin (the old `ReiPlugin`): its converters and item list adapter are registered by the client plugin.
- Storage cell upgrade displays are dropped (crafting recipes aren't synced to the client in 26.x).
- The crafting terminal transfer (`UseCraftingRecipeTransfer`) still has the old module's `TODO 1.21.4`s: it highlights
  missing ingredients but doesn't move them. The pattern encoding transfer is unchanged.
- Only verified by plugin loading in a singleplayer world (no client game test opens REI yet).
- NeoForge still excludes REI (`build.gradle`, "TODO 1.21.11"); the restored module could move back to `src/` once it
  compiles against REI's NeoForge build (Architectury's `FluidStackHooksForge` instead of the Fabric fluid code).

Client game test scenes (`fabric/src/clientGametest/.../IntegrationScenes.java`, skipped unless the mod is loaded):
`jei` (JEI's inscriber category, reference `jei_inscriber.png`) and `jade` (Jade's tooltip on an ME drive, reference
`jade_drive.png`, and on an ME controller, not compared: its lights are animated). Run them with
`./gradlew :fabric:runClientGametest -PwithIntegrations -PscreenshotTests=jei,jade`. No REI scene yet.

## Commands

| Command | Does |
|---------|------|
| `./gradlew buildForge` | NeoForge release jar into `build/dist/neoforge/` |
| `./gradlew buildFabric` | Fabric release jar (shim, Forge Config API Port, Team Reborn Energy nested) into `build/dist/fabric/` |
| `./gradlew nonUiTest` | Every window-less test: root `check`, `:shim:build`, `:fabric:check`, the Fabric game tests, the Fabric compat launch (`:fabric:runCompatServer`) and the NeoForge game tests (see `docs/testing.md`) |
| `./gradlew uiTest` | Fabric client game tests (`:fabric:runClientGametest`) |
| `./gradlew :shim:build` | Builds the shim |
| `./gradlew :fabric:compileJava` | Compiles AE2 for Fabric (reports all errors: `-Xmaxerrs 100000 -XDshould-stop.ifError=ATTR`) |
| `./gradlew :fabric:check` | Includes `checkInjectedInterfaces` (conflicting injected default methods vs Fabric API/mods/vanilla, clashing mixin-added methods, unprefixed members; see [Member prefixing](#member-prefixing)) and `checkJarIsolation` (jar only contains `appeng/` classes, allowlisted nested jars, `ae2*` mixin/AW names, `appeng.*` services, `ae2*`/standard entrypoints, no `data/*/neoforge/` registry folders) |
| `./gradlew :fabric:runClient` / `:fabric:runServer` | Fabric dev runs (`-Pae2StopAfterStart`: the server stops once started) |
| `./gradlew :fabric:runCompatServer` | Fabric server with other NeoForge-shim ports and common Fabric mods, log check (`docs/testing.md`) |
| `./gradlew :fabric:runGametest` | Fabric server game tests (see below) |

Both checks need Python 3 (`python` on the path, or `PYTHON`). The build needs Gradle 9.8+ and a Java 25 daemon
(`gradle/gradle-daemon-jvm.properties`), both required by Loom 1.19.

## Server game tests

`./gradlew :fabric:runGametest` starts Fabric's headless game test server (`fabric-gametest-api-v1`, run dir
`fabric/runs/gametest`, fresh world each time) with AE2 and the test-only mod `ae2_gametest` (source set
`fabric/src/gametest`, not in the release jar), runs every registered test and exits non-zero if a required test fails.
JUnit XML: `fabric/build/test-results/runGametest/TEST-fabric-gametest.xml`. `-Pae2.gametest.filter=<selector>`
(`/test` selector syntax, e.g. `ae2_gametest:*t12*`, `ae2:p2p_*`) runs a subset.

- **AE2's own test plots** (`appeng.server.testplots`, the same ~80 tests as the NeoForge `:runGametest`): the run sets
  `-Dappeng.tests=true`, and `RegisterGameTestsEvent` is fired by `RegistryDataLoaderGameTestMixin`.
- **`MixinAuditTests`**: `MixinEnvironment.audit()` force-loads every class targeted by a server-side mixin, so a mixin
  that doesn't apply fails the run instead of crashing later in game.
- **Transfer matrix** of `docs/fabric-port-gaps.md` (`ItemFluidTransferTests` T1-T10/T20,
  `EnergyAndItemTransferTests` T11-T17, `Ae2CapabilityTests` T18/T19). They build AE2 setups with AE2's `Plot` builder
  (`TestSupport.buildPlot`) and use stand-ins for other Fabric mods (`TestContent`, namespace `ae2_gametest`): blocks
  without block entity whose storages implement the Fabric Transfer API / Team Reborn Energy directly (slotted
  `ContainerStorage`, a non-slotted `CombinedStorage` with a non-extractable slot, a tank, a TR energy storage, two
  fixed storages for the block-replacement case), fluid container items (`EmptyItemFluidStorage`/`FullItemFluidStorage`)
  and a `SimpleEnergyItem` battery. Rows run with committed and aborted outer Fabric transactions where it applies.
- **`HookTests`**: `BlockCapabilityCache` invalidation when a block without block entity is replaced, a Fabric-only
  block through the NeoForge capability, cable anchor `isLadder`, quartz `getPistonPushReaction` (state and a real
  piston), matrix frame `onBlockExploded` and `canEntityDestroy` (wither skull), `PlayerEvent.ItemCraftedEvent` from
  AE2's auto crafting.

`:fabric:runCompatGametest` (same 115 tests with the compat mods, passes) inherits the `gametest` run, but Loom's
`inherit()` doesn't carry the vmArgs over, so the `runGametest` block also sets `appeng.tests`/`fabric-api.gametest` on
that task; without them it starts a plain server that never exits.

Known AE2 behaviour the tests work around (same code on NeoForge, not port bugs): a storage bus in the default
"extractable only" mode hides a cauldron's content (`ExternalStorageFacade` probes with 1 unit, and its retry for
all-or-nothing handlers repeats the same 1 unit), so T6 uses `StorageFilter.NONE`; a single burst of energy into the
controller of an unpowered grid is not stored (also through AE2's own capability), so T12 feeds the controller
continuously like AE2's `fe_controller` plot. `ae2:fe_charger` is timing dependent (random charging) and failed once in
about ten runs.

## Compile error report

`fabric/build/port-reports/compile-errors.txt` is the full output of `:fabric:compileJava`;
`compile-errors-summary.md` groups it by AE2 package, by missing NeoForge class/member and by kind, and separates
errors caused by the exclusions ("excl.") from real shim gaps ("own"). Regenerate both with:

```
./gradlew :fabric:compileJava > fabric/build/port-reports/compile-errors.txt 2>&1
python -I fabric/compile_error_summary.py fabric/build/port-reports/compile-errors.txt fabric/build/port-reports/compile-errors-summary.md
```

## Client events and the spatial storage environment

How NeoForge's client hooks are mapped (backends in `fabric/src/main/java/appeng/fabric/shim/client`, mixins in
`appeng.fabric.mixin.client`):

| NeoForge | Fabric |
|----------|--------|
| `InitializeClientRegistriesEvent`, `RegisterRangeSelectItemModelPropertyEvent`, `RegisterCustomEnvironmentEffectRendererEvent` | fired during client init (`ClientRegistrationBridge`) |
| `RegisterClientTooltipComponentFactoriesEvent` | `ClientTooltipComponentManager` behind Fabric's `ClientTooltipComponentCallback` |
| `RegisterClientCommandsEvent` | Fabric's `ClientCommandRegistrationCallback`; the `CommandSourceStack` tree is copied into Fabric's dispatcher with a `ClientCommandSourceStack` (`ClientCommandBridge`) |
| `AddClientReloadListenersEvent.addDependency` | Fabric's `addListenerOrdering`; `VanillaClientListeners` uses Fabric's vanilla listener keys |
| `InputEvent.Key` | `KeyboardHandlerKeyInputMixin` |
| client `PlayerInteractEvent.LeftClickBlock` (`START`, `CLIENT_HOLD`) | `MultiPlayerGameModeLeftClickMixin` |
| `ExtractLevelRenderStateEvent`, custom sky/cloud/weather renderers | `LevelExtractorEnvironmentMixin`, `LevelRenderStateMixin`, `LevelRendererEnvironmentMixin`, `ClientLevelEffectsMixin` (rain ticking) |
| `IClientBlockExtensions.addHitEffects`/`addDestroyEffects` | `ClientLevelEffectsMixin` |
| `IBlockEntityRendererExtension.getRenderBoundingBox` | intentionally not called: it only feeds NeoForge's extra frustum culling of block entities, vanilla culls by chunk section |
| `ModLoader.dispatchParallelEvent` (AE2's `RegisterPartRendererEvent`) | serial dispatch, then the `DeferredWorkQueue` runs |

NeoForge's environment attributes `CUSTOM_{CLOUDS,SKYBOX,WEATHER_EFFECTS}` (spatial storage biome) are registered as
`ae2_shim:custom_*`. The biome JSON written by datagen keeps NeoForge's `neoforge:custom_*` keys; on Fabric
`MappedRegistryAliasMixin` resolves `neoforge:custom_*` to the `ae2_shim:` entries when the environment attribute registry
is queried by id (which is what `EnvironmentAttributes.CODEC` does), unless a real `neoforge:` entry exists (another mod's
shim). So no `neoforge:` id is registered and the data files stay shared; encoding writes the `ae2_shim:` ids
(`appeng.fabric.shim.RegistryAliases`).

## Client game tests

`./gradlew :fabric:runClientGametest` (also `uiTest`) boots a Fabric client with the test mod `ae2_client_gametest`
(`fabric/src/clientGametest`, own source set and mod id, never in the released jar) through Fabric API's client game
test API, and exits non-zero if a check fails. It opens a window (needs a GPU/display); the test mod's mixins keep the
sound engine off and never grab the mouse, the window doesn't take the focus (`SDL_WINDOW_ACTIVATE_WHEN_SHOWN=0`), and
the client game test API drops real input, so the PC stays usable.

The run takes a screenshot of the title screen, creates a superflat world (`setUseConsistentSettings`, player `Dev`,
noon, no weather/mobs, HUD hidden) and runs the scenes of `Scenes` (`-PscreenshotTests=a,b` for a subset). Scenes build
their blocks with AE2's test plot builder (`appeng.server.testworld.Plot`, as in `appeng.server.testplots`):

| Scene | Screenshots | Shows / checks |
|-------|-------------|----------------|
| (startup) | `title_screen` | client init and resource loading without errors (not compared: panorama and splash change) |
| `cables` | `cables` | glass, covered, smart and dense smart cables in all 17 colours (per-vertex colours) |
| `parts` | `parts_facades_p2p`, `p2p_close` | buses, terminals, planes, monitor with its item, facades (tinted grass, glass, leaves), ME P2P tunnels with fixed frequencies; the cable bus model must yield the 96 frequency quads; the frequency colours are on the tunnels' back |
| `storage` | `storage_chest_drive` | ME chests and drives with cells (cell models, status LEDs), energy cells |
| `terminals` | `terminal`, `crafting_terminal` | ME and crafting terminal opened by a real right click, with items and fluids |
| `guidebook` | `guidebook_drive` | the AE2 guide (GuideME) on the ME drive page, 3D scene included |
| `spatial_sky` | `spatial_sky` | the spatial storage dimension: custom black skybox (`neoforge:custom_skybox` -> `ae2_shim:`), checked by pixels; the dimension has no ambient light colour, so the floor is lit with glowstone (vanilla behaviour, same on NeoForge) |
| `key_bindings` | `hotkey_portable_cell` | `InputEvent.Key`: holding Ctrl is synchronized to the server (press and release); a hotkey bound to the portable item cell opens it |

Checks per screenshot (`ScreenshotChecker`, as in the other ports): blank frame (> 98 % one colour), missing textures
(>= 32 magenta pixels), and when `fabric/src/clientGametest/references/<name>.png` exists, more than 2 % of the pixels
differing by more than 32 in a channel fails (diff image in `diff/<name>.png`). Every ERROR logged (plus model/texture
loading warnings naming `ae2`) fails the scene it happened in (`LogErrorCollector`; the empty shim registries and
vanilla's anisotropic filtering message are ignored). Output: `fabric/runs/clientGametest/screenshots/ae2/` (PNGs,
`report.txt`). `-PupdateScreenshotReferences` rewrites the references; check them by eye before committing. The
references were made on a Windows GPU; other GPUs/drivers may differ slightly.

Client runtime fixes found by the first runs:

- `ClientShimLoader` fires `FMLClientSetupEvent` (and IMC/load complete) on `ClientLifecycleEvents.CLIENT_STARTED`
  instead of in the Fabric client entrypoint, which runs early in `Minecraft`'s constructor: AE2's client setup creates
  `ItemKeyRenderer`, which reads `Minecraft#getItemModelResolver()` (was `null`, crashing the first frame that rendered
  a storage monitor).
- `KeyboardHandlerKeyInputMixin` fires `InputEvent.Key` at every `RETURN` of `keyPress` (skipping events a screen
  consumed, like NeoForge) instead of `TAIL`: key releases return from an earlier branch, so releasing Ctrl never
  reached AE2.
- `LightningFXGroup`'s particle render type is named `ae2:lightning` (was `AE2_LIGHTNING`): Fabric's particle group
  registry parses the name as an identifier and failed client initialization. NeoForge only uses the name for debugging.
