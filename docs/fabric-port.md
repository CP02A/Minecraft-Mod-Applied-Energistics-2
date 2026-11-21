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
- Not verified in-game beyond plugin loading (no client game test opens REI yet).
- NeoForge still excludes REI (`build.gradle`, "TODO 1.21.11"); the restored module could move back to `src/` once it
  compiles against REI's NeoForge build (Architectury's `FluidStackHooksForge` instead of the Fabric fluid code).

Screenshot scenes for the client game tests (to add with `fabric/src/clientGametest`, `-PwithIntegrations`): JEI's
recipe view of an inscriber recipe (e.g. the logic processor), Jade's tooltip on an ME drive and on an ME controller;
with `-PwithRei`, REI's inscriber category.

## Commands

| Command | Does |
|---------|------|
| `./gradlew buildForge` | NeoForge release jar into `build/dist/neoforge/` |
| `./gradlew buildFabric` | Fabric release jar (shim, Forge Config API Port, Team Reborn Energy nested) into `build/dist/fabric/` |
| `./gradlew nonUiTest` | Every window-less test: root `check`, `:shim:build`, `:fabric:check`, the Fabric game tests, the Fabric compat launch (`:fabric:runCompatServer`) and the NeoForge game tests (see `docs/testing.md`) |
| `./gradlew uiTest` | Fabric client game tests (`:fabric:runClientGametest`) |
| `./gradlew :shim:build` | Builds the shim |
| `./gradlew :fabric:compileJava` | Compiles AE2 for Fabric (reports all errors: `-Xmaxerrs 100000 -XDshould-stop.ifError=ATTR`) |
| `./gradlew :fabric:check` | Includes `checkInjectedInterfaces` (conflicting injected default methods vs Fabric API/mods/vanilla) and `checkJarIsolation` (jar only contains `appeng/` classes, allowlisted nested jars, `ae2*` mixin/AW names, `appeng.*` services, `ae2*`/standard entrypoints, no `data/*/neoforge/` registry folders) |
| `./gradlew :fabric:runClient` / `:fabric:runServer` | Fabric dev runs (`-Pae2StopAfterStart`: the server stops once started) |
| `./gradlew :fabric:runCompatServer` | Fabric server with other NeoForge-shim ports and common Fabric mods, log check (`docs/testing.md`) |

Both checks need Python 3 (`python` on the path, or `PYTHON`). The build needs Gradle 9.8+ and a Java 25 daemon
(`gradle/gradle-daemon-jvm.properties`), both required by Loom 1.19.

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
