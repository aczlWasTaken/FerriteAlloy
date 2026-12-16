<img src="Common/src/main/resources/assets/ferritealloy/icon.png" width="96" alt="FerriteAlloy logo"/>

# FerriteAlloy

An unofficial fork of [FerriteCore](https://github.com/malte0811/FerriteCore) with MAJOR further memory optimizations and an in-game settings screen, for Fabric.

FerriteAlloy is an independent project. It is not affiliated with or endorsed by malte0811 or FerriteCore. Please report FerriteAlloy problems here, not to FerriteCore.

## Minecraft versions

Each Minecraft version has its own branch and its own jar:

| Branch | Minecraft | Jar |
|---|---|---|
| `main` | 26.1, 26.1.1, 26.1.2 | `ferritealloy-<version>-fabric.jar` |
| `mc/26.2` | 26.2 | `ferritealloy-<version>+mc26.2-fabric.jar` |
| `mc/26.3` | 26.3 | `ferritealloy-<version>+mc26.3-fabric.jar` |
| `mc/26.4` | 26.4 | `ferritealloy-<version>+mc26.4-fabric.jar` |

Every jar needs Fabric Loader 0.18.4 or newer and nothing else (Fabric API isn't required). Releases are published on Modrinth.

## What it does

FerriteAlloy does everything FerriteCore does, and then cuts the game's memory use further. Most of the saving comes from chunk and light data: smaller thread-safety checks on chunk sections, sharing identical single-value sections, dropping light arrays that are the same everywhere, and, in singleplayer, letting the game and its built-in server share one copy of chunk data. It also shares identical model data and compacts the fallback font, delays parts of the data fixer until old data needs upgrading, and starts several of the game's large buffers small.

On by default are the options that have been checked closely. The others are opt-in and sorted by risk (Safe, Cautious, Risky, Dangerous) on the settings screen, which opens from the FerriteAlloy button on the title screen. The same options are in `config/ferritealloy.mixin.properties`.

FerriteAlloy replaces FerriteCore. If both are installed, FerriteAlloy turns all of FerriteCore's options off and says so on the title screen.

Memory figures for FerriteAlloy were measured on Minecraft 26.1 only and may differ on other versions.

## Building

You need JDK 25. Then run:

```
./gradlew :Fabric:build
```

The jar is written to `Fabric/build/libs/`. The first build downloads and prepares the Minecraft version the branch targets, which takes a few minutes and needs an internet connection.

Unit tests:

```
./gradlew :Common:test
```

Many tests read the vanilla game's own classes and check that the code each mixin depends on still looks the way it expects. A Minecraft update that changes those classes fails here rather than at game start.

To try a build in a development client or server, run `./gradlew :Fabric:runClient` or `./gradlew :Fabric:runServer`. The server runs in `run-server/` and needs you to accept the Minecraft EULA there first.

## Project layout

- `Common/`: the mod itself. It is compiled against Mojang-named Minecraft through ModDevGradle's NeoForm mode (FerriteAlloy doesn't support the NeoForge loader). `src/main/java/ferritealloy/mixin/` holds the mixins, mostly one package and one `*.mixin.json` config per option. `impl/` and `util/` hold the code they call, and `gui/` holds the settings screen. The tests are in `src/test/`.
- `Fabric/`: the Fabric loader side. It contains the config file handling and the `fabric.mod.json` template, and packages `Common` into the release jar.
- `buildSrc/`: shared Gradle conventions.
- `gradle.properties`: the versions a branch builds against.
  - `minecraft_version` and `minecraft_version_below` set the Minecraft range the jar declares.
  - `neo_form_version` is the Mojang-named Minecraft used to compile `Common`.
  - `mod_version_mc_suffix` is the `+mcX` part of the jar name.
  - `modrinth_game_versions` lists the game versions used when publishing.

The source is published without code comments.

## Reporting problems

Open an issue and fill in the bug report form. The most useful things to include are the Minecraft and FerriteAlloy versions, your mod list, which options you changed, and the full `logs/latest.log` or crash report. See [CONTRIBUTING.md](CONTRIBUTING.md) for more.

## License

FerriteAlloy contains code under two licenses:

- **FerriteCore's code** (by malte0811) is under the MIT license: [LICENSE-FerriteCore-MIT](LICENSE-FerriteCore-MIT).
- **FerriteAlloy's own code and artwork** are under the PolyForm Shield License 1.0.0: [LICENSE.md](LICENSE.md). In short, you may use, change and share it for any purpose except providing a product that competes with FerriteAlloy. The license text is what counts.

The jar's license field is `MIT AND LicenseRef-PolyForm-Shield-1.0.0`.

FerriteAlloy is a fork of a human-written project (FerriteCore), and the fork's original code contains a mix of both human and AI authorship.

## Credits

FerriteAlloy is built on [FerriteCore](https://github.com/malte0811/FerriteCore) by malte0811. Thank you for making it possible.
