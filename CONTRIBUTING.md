# Contributing to FerriteAlloy

## Reporting a bug

Use the bug report form on the Issues page. Please include:

- **Versions:** Minecraft, Fabric Loader and the FerriteAlloy jar's exact name (for example `ferritealloy-1.0.0+mc26.4-fabric.jar`).
- **Your mod list.** If you can, check whether the problem still happens with FerriteAlloy as the only mod.
- **Options you changed** from their defaults. Either paste `config/ferritealloy.mixin.properties`, or say you're using the defaults.
- **The full log:** `logs/latest.log`, and the crash report from `crash-reports/` if the game crashed. Upload them as files or through a paste site rather than pasting only the last lines; the cause is often far above the end.
- **What you did and what happened**, and whether it happens every time.

Turning a Risky or Dangerous option off is often the quickest way to tell whether it is the cause, and saying so in the report helps a lot.

Please don't report FerriteAlloy problems to FerriteCore: its author isn't involved with this fork.

## Suggesting an optimization

Open an issue describing what uses the memory and how you found it (a heap dump, a profiler, a measurement). Ideas that come with numbers are much easier to act on.

## Pull requests

- Open an issue first for anything larger than a small fix, so we can agree on the approach.
- Base your change on the branch for the Minecraft version it targets. A change to shared code usually has to go to every version branch (`main`, then `mc/26.2`, `mc/26.3`, `mc/26.4`); say which ones you've tried.
- Every new optimization belongs behind its own option in `FerriteConfig`, with an entry in `OptionCatalog` saying what it saves and what could go wrong. New options start off by default.
- Run `./gradlew :Common:test` before you submit. If your mixin depends on how vanilla code looks, add a test that checks it, as the existing `*VanillaUseTest` classes do.
- Check the change in game (a client and, if it touches server code, a dedicated server), with the option off and on.

By submitting a pull request, you agree that your contribution is licensed under the license of the files it changes (see the README's License section).
