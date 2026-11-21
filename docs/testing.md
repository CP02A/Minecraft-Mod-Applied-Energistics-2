# Testing AE2

| Suite | Source | Command | Needs |
| --- | --- | --- | --- |
| Unit tests (NeoForge) | `src/test` | `./gradlew :test` | nothing |
| Resource id validation | `src/buildtools` | `./gradlew :validateResources` (part of `:check`) | nothing |
| NeoForge game tests | `src/main/java/appeng/server/testplots` (registered with `-Dappeng.tests=true`) | `./gradlew :runGametest` | nothing (headless) |
| Shim build | `shim/` | `./gradlew :shim:build` | nothing |
| Fabric isolation checks | `fabric/check_injected_interfaces.py`, `fabric/check_jar_isolation.py` | `./gradlew :fabric:check` | Python 3 |
| Fabric compat launch | `fabric/compat-launch.gradle`, `buildSrc/.../CheckLaunchLogTask.java` | `./gradlew :fabric:runCompatServer` | nothing (headless); sibling port checkouts for the shim ports |
| Injected interfaces vs. sibling ports | `fabric/compat-launch.gradle` | `./gradlew :fabric:checkCompatInjectedInterfaces` | Python 3, sibling port checkouts |
| Fabric server game tests | `fabric/src/gametest` (added by the Fabric test round) | `./gradlew :fabric:runGametest` | nothing (headless) |
| Fabric server game tests with the compat mods | (no sources of its own) | `./gradlew :fabric:runCompatGametest` (exists once `:fabric:runGametest` does) | nothing (headless) |
| Fabric client game tests (screenshots) | `fabric/src/clientGametest`, see `docs/fabric-port.md` "Client game tests" | `./gradlew :fabric:runClientGametest` (`-PscreenshotTests=a,b`, `-PupdateScreenshotReferences`) | a GPU / display |
| JEI/REI/Jade on Fabric | `fabric/build.gradle` region "Integrations" (see `docs/fabric-port.md`, "Integrations") | `./gradlew :fabric:runClient -PwithIntegrations` (JEI + Jade), `-PwithRei` (REI + Jade); also for `runServer` and the game test runs | a display (client) |

`./gradlew :check` runs the unit tests, the resource id validation and Spotless. Use leading colons: AE2's root
project is the NeoForge build, so `./gradlew runGametest` would run the NeoForge **and** the Fabric game tests.

## Standard Gradle commands

The same four commands exist in every port (run from the repository root, defined in
`gradle/standard-commands.gradle`):

| Command | Does |
| --- | --- |
| `./gradlew nonUiTest` | Every test that needs no window: `:check` (NeoForge unit tests, resource validation, Spotless), `:shim:build`, `:fabric:check` (`checkInjectedInterfaces`, `checkJarIsolation`), `:fabric:checkCompatInjectedInterfaces`, then one server after another: `:fabric:runGametest` and `:fabric:runCompatGametest` (once they exist), `:fabric:runCompatServer` (writes `eula=true` first) and the NeoForge game tests (`:runGametest`). JUnit XML: `build/test-results/**`, `fabric/build/test-results/**`. Add `--continue` to run everything even after a failure. |
| `./gradlew uiTest` | The Fabric client game tests (`:fabric:runClientGametest`); opens the game window. |
| `./gradlew buildFabric` | The Fabric release jar (shim, GuideME, Forge Config API Port, Team Reborn Energy nested) in `build/dist/fabric/`. |
| `./gradlew buildForge` | The NeoForge release jar in `build/dist/neoforge/`. |

Tasks that don't exist yet are skipped by `nonUiTest`/`uiTest` (they are looked up once all projects are configured),
so both commands work before the Fabric game tests are merged.

Not part of `nonUiTest`: the client runs (`:runClient`, `:runGametestWorld`, `:fabric:runClient`), the guide export
(`:runGuideexport`, needs a display) and the JMH benchmarks (`:jmh`).

## Compat launches (Fabric port, isolation rule 8)

From the isolation rules (see `../Minecraft-Mod-EnderIO/docs/Isolation-rules.md`, rule 8): the Fabric jar has to load
together with other mods that ship their own NeoForge shim, and with common mixin-heavy Fabric mods.

`./gradlew :fabric:runCompatServer` starts a dedicated dev server (run folder `fabric/runs/compatServer`, fresh world
each time) with AE2 and the compat mods, stops it as soon as it has started and checks its log
(`checkCompatServerLog`):

- **Fails** if the server did not start, on a crash report or an uncaught exception (whoever caused it), and on an
  ERROR entry or a mixin/duplicate/registry/conflict WARN entry that mentions AE2 (`ae2`, `appeng`, `ae2_shim`, AE2's
  mixin configs), also in its stack trace.
- **Findings** (listed only): every other mod's errors and mixin/duplicate/registry warnings, and the known harmless
  AE2 entry "Registry 'ae2_shim:entity_data_serializers' was empty after loading" (vanilla logs every empty built-in
  registry; AE2 registers no entity data serializers; same with AE2 alone, and GuideME's shim logs the same).
- **Report**: `fabric/build/reports/compatServer/report.txt` with `RESULT: PASS/FAIL`, the extra mods of the run (and
  which sibling ports were missing or left out), Fabric Loader's list of loaded mods, the problems and the findings.

Before starting, the run writes `eula=true` to the run folder's `eula.txt` and sets `server-port` (default 25587,
`-Pae2CompatServerPort=<port>`) in its `server.properties`, so it can run next to other dev servers on 25565.

The compat mods are only on the compat runs' classpath (source sets `compat` and `compatGametest`), never
dependencies of the published jar:

| Mod | Source | Why |
| --- | --- | --- |
| Ender IO (EnderCore nested) | `../Minecraft-Mod-EnderIO/enderio-fabric/build/libs/enderio-fabric-*.jar` | NeoForge-shim port |
| Titanium | `../Minecraft-Mod-Titanium/fabric/build/libs/titanium-fabric-*.jar` | NeoForge-shim port |
| Industrial Foregoing | `../Minecraft-Mod-Industrial-Foregoing/fabric/build/libs/industrialforegoing-fabric-*.jar` | NeoForge-shim port (needs Titanium) |
| MineColonies (Structurize, BlockUI, Domum Ornamentum merged) | `../Minecraft-Mod-Minecolonies/build/libs/minecolonies-fabric-*.jar` | NeoForge-shim port |
| Mekanism (+ Generators, Tools, Additions) | `../Minecraft-Mod-Mekanism/fabric/build/libs/Mekanism*-fabric-*.homebaked.jar` | NeoForge-shim port; **only with `-Pae2CompatWithMekanism`**, see [Known incompatibilities](#known-incompatibilities) |
| GuideME | AE2's own dependency (mavenLocal, nested) | NeoForge-shim port; always loaded |
| Create Fly, Lithium, FerriteCore, Alternate Current, Architectury, Balm, Puzzles Lib, Collective, GeckoLib, TerraBlender | Modrinth Maven | mixins into the same vanilla classes, own multiloader event layers (Ender IO's compat set) |

The sibling ports aren't published to a Maven repository: the newest matching jar of each sibling checkout is used
(build them there first, e.g. `./gradlew :fabric:build`). The folder holding the checkouts is found by walking up from
this repository (works from git worktrees); `-Pae2CompatSiblingDir=<dir>` overrides it, `-Pae2CompatNoSiblings` leaves
the sibling ports out (e.g. on CI). Jars that aren't there are skipped and listed as `MISSING` in the report.

Other commands:

| Command | Runs | Report |
| --- | --- | --- |
| `./gradlew :fabric:runCompatServer` | as above | `fabric/build/reports/compatServer/report.txt` |
| `./gradlew :fabric:runCompatGametest` | AE2's Fabric game tests with the compat mods (copies the `gametest` run's settings; only exists once `:fabric:runGametest` does) | `fabric/build/reports/compatGametest/report.txt`, `fabric/build/test-results/compatGametest/TEST-compatGametest.xml` |
| `./gradlew :fabric:checkCompatInjectedInterfaces` | `check_injected_interfaces.py` with the sibling ports of the compat set added: AE2 shim defaults that clash with another port's shim | console output |
| `./gradlew :fabric:runServer -Pae2StopAfterStart` | AE2 alone, stops once started (no log check; read `fabric/runs/server/logs/latest.log`; needs `eula=true` in `fabric/runs/server/eula.txt`) | |

`appeng.fabric.stopAfterStart` (system property, read in `appeng.fabric.AE2Fabric`) stops a Fabric dev server once it
has started (log line "ae2: server started, stopping"). It is only honoured in a development environment and does
nothing when unset.

### Known incompatibilities

**Mekanism** (Fabric port, `Minecraft-Mod-Mekanism`, built 2026-11-20): the server doesn't start with both.

- Both shims inject the same NeoForge extension interfaces (in their own packages, `appeng.shim.neoforged...` and
  `mekanism.shim.neoforged...`) with the same default methods into the same vanilla classes. A class that gets two
  unrelated default methods with the same name and descriptor throws `IncompatibleClassChangeError` when the method is
  called: the launch crashes in Mekanism's main entrypoint on `IEntityTypeBuilderExtension.setTrackingRange` /
  `setShouldReceiveVelocityUpdates` (`EntityType.Builder`). `checkCompatInjectedInterfaces -Pae2CompatWithMekanism`
  finds 160 such methods in about 60 interfaces (`IBlockExtension` 17, `IItemExtension` 15, `IBlockStateExtension` 11,
  `IAttachmentHolder` 8, `ITransformationExtension` 7, `IBlockEntityExtension` 6, ...). None of the other sibling
  ports conflict.
- Both ports add the same Fabric API hook methods to vanilla classes with mixins, so Mixin skips one port's version
  ("Method overwrite conflict"): `FabricItem#allowComponentsUpdateAnimation` and `#allowContinuingBlockBreaking`
  (`hooks.ItemMixin`), `TntBlock#onCaughtFire` (`hooks.TntBlockMixin`), `ItemStack#getCraftingRemainder`
  (`hooks.ItemStackDefaultMixin`), `EnchantmentsPredicate#matches` (`hooks.EnchantmentsPredicateMixin`).

Fixing this needs one of the two ports to stop using NeoForge's method names for the injected methods (isolation rule
4's "mod-specific prefix" alternative, e.g. by renaming them in the compiled classes) and to merge the hooks instead
of overwriting them. Until then the compat launch leaves Mekanism out by default.

## CI

`.github/workflows/build.yml` runs `./gradlew build` (every project's build, so `:shim:build` and `:fabric:build`
with its isolation checks as well) and `./gradlew runGametest` (no leading colon: the NeoForge game tests, and the
Fabric ones once `:fabric:runGametest` exists). The compat launch is not on CI (it would need
`-Pae2CompatNoSiblings`, as the sibling ports aren't checked out there).
