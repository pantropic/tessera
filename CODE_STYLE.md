# Code style and quality rules

How Tessera's code is written. These rules apply to every change, whether a person or an AI agent
makes it. [AGENTS.md](AGENTS.md) covers the rest of the workflow: the project, its layout, building,
testing on a device and git.

Rules marked **(checked)** are enforced: `./gradlew spotlessCheck` runs ktlint with the Compose rules
and checks license headers and whitespace, `./gradlew lintDebug` runs Android Lint, and GitLab CI
runs both on every merge request and every push to `dev` and `main`. A release can't be built while either
fails. `./gradlew spotlessApply` fixes everything ktlint can fix by itself. The rest is for review.

## Principles

- **Clean, maintainable code.** Small, named pieces that each do one thing. Prefer clarity to
  cleverness.
- **No duplication.** If you are about to copy code, extract a shared module, composable or helper
  instead (examples: `settingsViewModel()`, `ui/PermissionSettingsDialog.kt`,
  `apps/DefaultHandlers.kt`, `applist/AppListItems.kt`'s `IconAndLabel`).
- **Pure logic stays free of Android and Compose types**, so it can be unit-tested: tile packing,
  sizing, filters, settings decoding, motion numbers, "should we show X" decisions. Android glue
  stays thin. Every piece of pure logic has a test; new pure logic gets one in the same change.
- **Match what is there.** Read the neighbouring files before writing new ones and follow their
  naming, structure and idioms.

## Files

- Every Kotlin file starts with `// SPDX-License-Identifier: Apache-2.0` **(checked)**, and so does
  every other source, resource and build file (`<!-- ... -->` in XML, `#` in YAML and properties).
- A file is named after what it holds. A file with one class is named after the class, unless it is
  named after its job; then it says so with `@file:Suppress("ktlint:standard:filename")` and a
  comment (`tiles/TilePacking.kt`).
- No trailing whitespace, a newline at the end, LF line endings, four-space indents (two in YAML)
  **(checked; `.editorconfig`)**.

## Formatting

Kotlin follows IntelliJ's Kotlin coding conventions (`kotlin.code.style=official`, ktlint's
`intellij_idea` style) **(checked)**, with these house rules. `.editorconfig` holds the settings.

- Lines are at most 140 characters **(checked)**. Wrap a long call with one argument per line, or
  group arguments that belong together (left, top, right, bottom).
- Imports in plain ASCII order, one block, no wildcards, nothing unused **(checked)**.
- Trailing commas on wrapped parameter and argument lists **(checked)**. An enum with members ends its
  entries with a trailing comma and a `;` on its own line.
- Parameters may go one per line even when they would fit on one line, and an expression body may
  start on the line after the signature. ktlint's signature and argument wrapping rules are off for
  that reason, and so is its blank line between `when` branches.
- A multiline `if`/`else` uses braces on both branches **(checked)**.

## Kotlin

- No `!!` in app code. Read the value once into a local, or make the type say it can't be null.
  (Tests may use `!!`: a failing test is the right outcome there.)
- Use the standard library's idioms: `?:`, `?.let`, `takeIf`, `orEmpty()`, `isEmpty()`,
  `firstOrNull { }`, `buildList`, `associate`, `when` as an expression. Compare a nullable
  `Boolean` with `== true`.
- Named arguments for booleans, numbers and anything whose meaning isn't obvious from the call.
- The narrowest visibility that works: `private` by default, `internal` for what one feature area
  shares.
- Coroutines only in a lifecycle-bound scope (`viewModelScope`, a composable's scope, the
  application scope in `AppContainer`). No `GlobalScope`, no `runBlocking` in app code.
- Catch the exceptions you expect. A catch-all (`catch (_: Exception)`, `runCatching`) needs a comment
  saying why every failure means the same thing ("network, server or parse errors all mean: keep the
  old data"). Don't ignore `runCatching`'s result: return it, or use `getOrNull`/`getOrDefault`.
- Constants (`const val`, and top-level or object `val`s holding immutable values such as `Dp`) are in
  `UPPER_SNAKE_CASE`, with KDoc. Values that hold an object with behaviour (a `Saver`, a converter, a
  shape) may be named like an `object`, in PascalCase. Values that tune behaviour or layout (durations,
  thresholds, sizes) are named constants, not numbers inline in logic.
- `@Suppress` only with a comment that says why, on the smallest scope possible.
- Every new stored field (layout JSON, settings) has a default, so old data keeps loading. Decoding
  is tolerant per entry, and a test covers the old format.

## Documentation

- KDoc on every class, object, interface, function and property, matching the density and tone of
  the code around it. Explain *why*, not the obvious *what*.
- Constructor properties are documented with `@property` in the class KDoc, parameters with `@param`
  where they need more than their name. Obvious ones (a `value`, a `key`) may go without.
- Comments in code explain decisions, platform quirks and non-obvious consequences ("checked on the
  API 37 emulator", "an answer a frame later is ignored"). No commented-out code, no `TODO`s in
  `main`: open an issue instead.
- A change updates every comment it makes wrong, including the ones it doesn't touch: a KDoc that
  says "the result depends only on the placements" is wrong once a new parameter changes the result.

## Compose

Checked by the [Compose rules for ktlint](https://mrmans0n.github.io/compose-rules/) **(checked)**:

- Composables that emit UI are named in PascalCase as nouns. Composables that return a value are
  named in camelCase (`rememberHomeMotion`).
- A composable that emits UI takes `modifier: Modifier = Modifier` and applies it to its root, and
  only there.
- Parameters in this order: required ones, then `modifier`, then optional ones, then at most one
  trailing content lambda.
- Event lambdas are named `on` + a verb in the present tense: `onClick`, `onPick`, `onFinish`, not
  `onClicked`.
- A lambda parameter used in an effect that doesn't restart for it is read through
  `rememberUpdatedState`.
- Hoist state. Screens get their view model through `tesseraViewModel`/`settingsViewModel` and pass
  state and callbacks down, not the view model. The one exception is `rememberStartTileActions`,
  which bundles the view model's operations for the tiles.
- New `CompositionLocal`s are avoided. The allowed ones are listed in `.editorconfig`
  (`compose_allowed_composition_locals`), each for a reason.
- Animations, live cycling and anything else that runs on a clock stop when the launcher isn't
  visible (lifecycle at least STARTED). Nothing polls in the background.
- Read fast-changing state (scroll, drag, animation values) in `graphicsLayer`, `drawBehind` or
  layout lambdas rather than in composition, so it doesn't recompose.

## Resources and accessibility

- User-visible strings live in topic files under `res/values/` (`strings_start.xml`,
  `strings_weather.xml`, …), never in code **(Android Lint)**. Sentence case, short, friendly.
  Placeholders get a comment saying what they hold.
- Every interactive element has a meaningful content description or merged semantics. Edit
  operations also exist as custom accessibility actions.
- Text sizes in `sp`. Layouts must survive font scale 2.0: no fixed heights around text, labels that
  may wrap or shrink.
- Right-to-left works: use start and end, not left and right, and `placeRelative` in layouts.

## Tests

- Unit tests for all pure logic, in `app/src/test`, mirroring the package of the code under test.
- Test names say the behaviour (`launchExitStretchesToTheChosenDelay`), not the method under test.
  Add a KDoc line when the name alone doesn't say why the behaviour matters; new test classes have a
  KDoc saying what they cover.
- Tests are deterministic: no real clock, network or device. Pass time and inputs in.
- Test the new behaviour, not machinery that already has tests. A new setting needs no backup test:
  backup copies every key generically, and that is tested once.

## When a rule doesn't fit

Change the rule, not just the code. Update this file and `.editorconfig` in the same change, with
the reason, so the rules and the checks stay in step.
