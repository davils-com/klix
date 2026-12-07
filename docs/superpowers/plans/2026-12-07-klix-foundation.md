# klix Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A complete, non-interactive CLI library: command tree, arguments and options declared in a DSL, values from the command line and the environment, generated help, errors with suggestions, exit codes and `execute`.

**Architecture:** `cli(name) { … }` stores the declaration block and builds it once eagerly to validate it. Every `execute` builds a fresh command tree from the block, so the `ValueHandle`s read by `run { }` belong to that one execution and no state is shared between executions. Parsing, value resolution and rendering are internal; the public surface is the DSL, `Cli`, `Terminal`, `RunScope`, `CommandExitCodes` and `Limits`.

**Tech Stack:** Kotlin 2.4.21 Multiplatform (`jvm`, `wasmJs`), JDK 25, Kreate 5.7.1, kore-core 3.3.0, knot-shutdown 2.x (for `ExitCode`), kotlinx-coroutines 1.11.0, Kotest `FunSpec`.

**Spec:** `/Users/lucas/Development/klix/docs/superpowers/specs/2026-12-07-klix-design.md`

**Depends on:** `2026-12-07-kore-choice-converter.md` (kore 3.3.0 published locally through `kreateLocalPublish`).

## Global Constraints

- Repository `/Users/lucas/Development/klix` (remote `davils-com/klix`, empty). Work on branch `develop`, created from the first commit. **Never push.** The same holds for the `workspace` change in Task 7.
- Shape and rules come from knot (`/Users/lucas/Development/knot`), the closest sibling that depends on other Davils libraries: copy its files and rename `knot` → `klix`. Every rule of its `AGENTS.md` applies to klix unchanged (license header, no comments, no `else`, at most two chained calls, no `!!`/`lateinit`, explicit API, KDoc with `@since 1.0.0` on public API only, one top-level type per file, a subpackage holds ≥ 2 files, immutable public types, no public `data class`, Kover 97 %, Detekt without baseline, warnings as errors).
- Root package `com.davils.klix.core`, Java module `com.davils.klix.core` (`src/jvmMain/java/module-info.java`, `exports` only packages with public API, never `internal` packages).
- No library-name prefix on any type (`Terminal`, never `KlixTerminal`).
- No reflection beyond the `KProperty` parameter of `getValue`; no `kotlin-reflect`.
- Every text that may come from input (arguments, environment values, names the user typed) is written through `SafeText.text` / `SafeText.quoted` exactly once, at the sink. A sensitive value appears only as `SafeText.REDACTED`.
- Foreign code (converters, the `run` action) runs through kore's `isolated` / `attempted`, never `runCatching`.
- `./gradlew check` green at the end of every task from Task 1 on.
- `./gradlew :klix-core:allTests` in this plan stands for the task that runs `commonUnitTest` on the JVM and on Wasm. Confirm its name once with `./gradlew :klix-core:tasks --all | grep -i test` and use that name; `./gradlew check` always runs it.

## Review Focus

1. **A value starting with `-` after an option that takes a value** (`--offset -5`): it is the value, not an unknown option. Test in Task 3.
2. **The same execution of `execute` twice on one `Cli`** (e.g. a test or a REPL-like host): the second run must not see values of the first. Test in Task 4.
3. **A typo in a subcommand name** (`davils inti`): error with "did you mean 'init'?", exit 2, not "unexpected argument". Test in Task 3.
4. **A converter that throws something other than `ConversionException`** (or an `Error`): reported as an invalid value, never crashes `execute`, never prints the exception's message. Test in Task 4.
5. **A sensitive option whose conversion fails or that is given twice**: no error message contains the raw value. Property test in Task 4.

---

### Task 1: Repository scaffold with exit codes and limits

**Files:**
- Create from knot (rename `knot` → `klix`, keep content otherwise): `.editorconfig`, `.gitattributes`, `.gitignore`, `.github/` (CODEOWNERS, ISSUE_TEMPLATE/*, dependabot.yml, workflows/pipeline.yml with `if: github.repository == 'davils-com/klix'`), `.idea/.gitignore`, `.idea/copyright/*`, `LICENSE`, `NOTICE`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `CONTRIBUTING.md`, `CLAUDE.md`, `detekt.yaml`, `trivy-secret.yaml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `gradle/gradle-daemon-jvm.properties`, `gradle.properties` (`version=1.0.0`), `settings.gradle.kts` (`rootProject.name = "klix"`, `include(":klix-core")`), `build.gradle.kts`, `build-logic/**` (plugins `klix.*`; drop `knot.bom` and `knot.standards` and `standards.lock` – klix has no BOM and implements no RFC in this plan)
- Create: `.github/kotlin-workflow.yml` (from knot; module list `klix-core`; `os: [ubuntu-latest, windows-latest]` on develop, main and tags as in kore)
- Create: `gradle/libs.versions.toml` (`kore = "3.3.0"`, `knot = "<latest released knot>"`, `coroutines = "1.11.0"`, entries `kore-core`, `kore-testing`, `knot-shutdown`, `kotlinx-coroutines-core`, the two Gradle plugin entries and the `tooling-*` patches copied from knot)
- Create: `klix-core/build.gradle.kts` (`id("klix.kotlin-library")`, description, `commonMainApi(libs.kore.core)`, `commonMainApi(libs.knot.shutdown)`, `commonMainApi(libs.kotlinx.coroutines.core)`)
- Create: `klix-core/src/jvmMain/java/module-info.java`
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/CommandExitCodes.kt`, `Limits.kt`
- Create: `CHANGELOG.md` (Keep a Changelog header, `## 1.0.0` section in the form `kreateChangelogCheck` accepts, `### Added` with one line "First release." to be filled in Task 7)
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/CommandExitCodesTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  public object CommandExitCodes {
      public val SUCCESS: ExitCode     // ExitCode.SUCCESS (0)
      public val FAILURE: ExitCode     // ExitCode.FAILURE (1)
      public val USAGE: ExitCode       // 2: the command line could not be read
      public val SOFTWARE: ExitCode    // ExitCode.SOFTWARE: the action failed unexpectedly
      public val CANCELLED: ExitCode   // 130: the user cancelled (Ctrl+C)
  }
  public object Limits {
      public const val MAX_ARGUMENTS: Int
      public const val MAX_ARGUMENT_LENGTH: Int
      public const val MAX_REPEATS: Int          // occurrences of one option
      public const val MAX_COMMAND_DEPTH: Int
      public const val MAX_DECLARATIONS: Int     // values plus subcommands of one command
  }
  ```
  `ExitCode` is `com.davils.knot.shutdown.exit.ExitCode`. Limit values: the same numbers as kore's `ParameterLimits` defaults where the quantity is the same; `MAX_COMMAND_DEPTH = 8`, `MAX_DECLARATIONS = 256`.

- [ ] **Step 1: Make the first commit on `main` and branch `develop`**

Copy the files listed above, then:
```bash
cd /Users/lucas/Development/klix
git add -A && git commit -m "build: set up klix like the other Davils libraries"
git switch -c develop
```
The spec and plans in `docs/superpowers/` go into this commit too.

- [ ] **Step 2: Write the failing test**

```kotlin
class CommandExitCodesTest : FunSpec({
    test("usage is 2 and cancelled is 130, the codes shells expect") {
        CommandExitCodes.USAGE.value shouldBe 2
        CommandExitCodes.CANCELLED.value shouldBe 130
    }
    test("success, failure and software are the codes of knot") {
        CommandExitCodes.SUCCESS shouldBe ExitCode.SUCCESS
        CommandExitCodes.FAILURE shouldBe ExitCode.FAILURE
        CommandExitCodes.SOFTWARE shouldBe ExitCode.SOFTWARE
    }
})
```

- [ ] **Step 3: Run it to verify it fails**

Run: `./gradlew :klix-core:allTests`
Expected: FAIL, `Unresolved reference 'CommandExitCodes'`

- [ ] **Step 4: Implement `CommandExitCodes` and `Limits`**

- [ ] **Step 5: Lock dependencies, write verification metadata, dump the API**

```bash
./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --no-configuration-cache
./gradlew --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache check
./gradlew kreateApiDump
```
Expected: `gradle.lockfile`s, `gradle/verification-*` and `klix-core/api/*` exist. Review the verification diff: `com.davils` artifacts are trusted only by the Davils release key, plus Kreate's exact rule for `-local-SNAPSHOT`.

- [ ] **Step 6: Run the full check**

Run: `./gradlew check`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: Commit**

```bash
git add -A && git commit -m "feat(core): exit codes and limits of a command line"
```

### Task 2: Declaration DSL and its validation

**Files:**
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/Cli.kt`, `Clis.kt`, `RunScope.kt`
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/declaration/CommandBuilder.kt`, `ValueBuilder.kt`, `ValueHandle.kt`
- Create: internal model under `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/` (command and value specs; structure is the builder's call)
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/declaration/DeclarationTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  public fun cli(name: String, block: CommandBuilder.() -> Unit): Cli          // Clis.kt

  @DavilsDsl public class CommandBuilder internal constructor(…) {
      public var description: String                   // "" by default
      public var version: String?                      // root only
      public fun command(name: String, block: CommandBuilder.() -> Unit)
      public fun argument(name: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String>
      public fun <T : Any> argument(name: String, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<T>
      public fun <T : Any> optionalArgument(name: String, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<T?>
      public fun required(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String>
      public fun <T : Any> required(vararg names: String, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<T>
      public fun <T : Any> defaulted(vararg names: String, default: T, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<T>
      public fun defaulted(vararg names: String, default: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String>
      public fun optional(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<String?>
      public fun <T : Any> optional(vararg names: String, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<T?>
      public fun multiple(vararg names: String, block: ValueBuilder<String>.() -> Unit = {}): ValueHandle<List<String>>
      public fun <T : Any> multiple(vararg names: String, type: Converter<T>, block: ValueBuilder<T>.() -> Unit = {}): ValueHandle<List<T>>
      public fun flag(vararg names: String, block: ValueBuilder<Boolean>.() -> Unit = {}): ValueHandle<Boolean>
      public fun run(action: suspend RunScope.() -> Unit)
  }

  @DavilsDsl public class ValueBuilder<T> internal constructor() {
      public fun describedAs(text: String)
      public fun fromEnvironment(variable: String)      // options and flags only
      public fun sensitive()
  }

  public class ValueHandle<out T> internal constructor(…) {
      public val name: String                            // first declared name, e.g. "--template" or "<name>"
      public operator fun getValue(thisRef: Any?, property: KProperty<*>): T
  }

  @DavilsDsl public class RunScope internal constructor(public val terminal: Terminal) {
      public fun fail(message: String, exitCode: ExitCode = CommandExitCodes.FAILURE): Nothing
  }

  public class Cli internal constructor(…) {
      public val name: String
      // execute and help follow in Tasks 4 and 5
  }
  ```
  The text overloads use an internal converter with `typeName = "text"`. `Terminal` is created in Task 4; in this task `RunScope` may take it already if Task 4's interface is created first – the order inside the branch is the implementer's call.
- Declaration rules, each an `IllegalArgumentException` from `cli(…)` that lists **every** broken rule of the whole tree at once, names escaped:
  - command names and long option names are strict kebab case (`NameRule.STRICT_KEBAB` or a hand-written scanner, never `Regex`); long names start with `--`, short names are `-` plus one ASCII letter or digit;
  - a name is declared once per command; `--help`, `-h` are reserved on every command and `--version` on the root when `version` is set;
  - a command has either subcommands or arguments, not both;
  - a required argument never follows an optional one;
  - every command without subcommands has a `run`; `run` is set at most once;
  - `version` only on the root; `fromEnvironment` only on options and flags; variable names follow the environment name rules kore's `Parameters` applies;
  - more than `Limits.MAX_DECLARATIONS` per command or a tree deeper than `Limits.MAX_COMMAND_DEPTH` is refused.
- `ValueHandle.getValue` before the command line was parsed throws `IllegalStateException` naming the value.

- [ ] **Step 1: Write the failing tests**

One `context` per rule above; each builds a `cli` that breaks the rule and asserts `shouldThrow<IllegalArgumentException>` with the offending name in the message. Plus:
```kotlin
test("lists every broken rule at once") {
    val failure = shouldThrow<IllegalArgumentException> {
        cli("tool") {
            command("Bad_Name") { run {} }
            command("init") { flag("--help") }
        }
    }
    failure.message shouldContain "Bad_Name"
    failure.message shouldContain "--help"
    failure.message shouldContain "init"            // has no run
}
test("a hostile name is escaped in the message") {
    val failure = shouldThrow<IllegalArgumentException> { cli("tool") { command("init${HostileFragments.RIGHT_TO_LEFT_OVERRIDE}${HostileFragments.CLEAR_SCREEN}") { run {} } } }
    isSafeToShow(failure.message.orEmpty()) shouldBe true
}
test("reading a value before the command line was parsed fails") { … shouldThrow<IllegalStateException> … }
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew :klix-core:allTests`
Expected: FAIL (unresolved `cli`)

- [ ] **Step 3: Implement the builders, the handles and the validation**

`cli` builds the tree once inside the call to validate it and keeps the block for later executions.

- [ ] **Step 4: Run the tests**

Run: `./gradlew :klix-core:allTests`
Expected: PASS

- [ ] **Step 5: Dump the API, check, commit**

```bash
./gradlew kreateApiDump check
git add -A && git commit -m "feat(core): declare commands, arguments and options in a DSL"
```

### Task 3: Reading the command line

**Files:**
- Create: internal reader under `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/` (command path, tokens, occurrences)
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/internal/CommandLineReaderTest.kt` (tests may go through `execute` once Task 4 exists; until then through the internal reader)

**Interfaces:**
- Produces (internal): a reader that turns `List<String>` plus the command tree into either the chosen command path with raw occurrences per value, or the full list of usage problems. Names are the builder's call.
- Grammar (each line is a test):
  - `--name=value`, `--name value`, `-n value`; a flag is `--flag` or `-f`; no bundling (`-ab`) and no attached short value (`-nvalue`) in v1 – both are unknown options.
  - An option that takes a value takes the next token whatever it is (`--offset -5` → `-5`); a missing value at the end is a problem.
  - A non-option token that names a subcommand of the current command descends into it; options are read only between their command's name and the next subcommand name.
  - The first `--` ends the options; every later token is positional.
  - A non-multiple option given twice is a problem; a flag given twice is not.
  - `--help` / `-h` anywhere before `--` asks for the help of the command reached so far; `--version` on the root asks for the version.
  - More than `Limits.MAX_ARGUMENTS` tokens, a token longer than `Limits.MAX_ARGUMENT_LENGTH` or more than `Limits.MAX_REPEATS` occurrences is refused before any other work.
- Problems, all collected, each with a suggestion from kore's `closestMatch` where one exists: unknown option (candidates: the command's option names), unknown command (candidates: its subcommand names), unexpected argument, missing value of an option.

- [ ] **Step 1: Write the failing tests**, including:
```kotlin
test("a typo in a command name suggests the command") {
    problemsOf("inti").single() shouldBe "unknown command 'inti'; did you mean 'init'?"
}
test("a value that starts with a dash belongs to the option before it") {
    valuesOf("calc", "--offset", "-5")["--offset"] shouldBe listOf("-5")
}
test("options after -- are arguments") { … }
test("every problem is reported, not only the first") { problemsOf("init", "--tempalte", "x", "--nope").size shouldBe 2 }
test("too many arguments are refused before they are read") { … }
```
Use a fixture `fixture/Initializer.kt` with the `davils` tree of the spec (`init` with `<name>`, `--template/-t` choice `library, service` default `library`, `--feature` multiple, `--token` sensitive from `DAVILS_TOKEN`, `--yes/-y` flag) and `fixture/RecordingTerminal.kt` (Task 4). Shared by Tasks 3–5.

- [ ] **Step 2: Run to verify failure** – `./gradlew :klix-core:allTests`, expected FAIL.
- [ ] **Step 3: Implement the reader.** A hand-written scanner; no `Regex`.
- [ ] **Step 4: Run to verify pass** – expected PASS.
- [ ] **Step 5: Commit** – `git commit -m "feat(core): read commands, options and arguments from the command line"`

### Task 4: Values, `execute` and exit codes

**Files:**
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/Terminal.kt` (+ internal `expect fun standardTerminal(): Terminal` in `Terminals.kt`, `actual` in `Terminals.jvm.kt` and `Terminals.wasmJs.kt`)
- Modify: `Cli.kt` (add `execute`)
- Create: internal value resolution and error report under `internal/`
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/ExecuteTest.kt`, `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/SecrecyPropertyTest.kt`, `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/fixture/RecordingTerminal.kt`

**Interfaces:**
- Produces:
  ```kotlin
  public interface Terminal {
      public val isInteractive: Boolean
      public fun write(text: String)          // standard output, written as given
      public fun writeError(text: String)     // standard error, written as given
      public companion object { public fun standard(): Terminal }
  }

  // in Cli
  public suspend fun execute(
      argv: List<String>,
      environment: Map<String, String> = processEnvironment(),
      terminal: Terminal = Terminal.standard(),
  ): ExitCode
  ```
  JVM `standard()`: `System.out` / `System.err`, `isInteractive = System.console()?.isTerminal() == true`. wasmJs: Node's `process.stdout.write` / `process.stderr.write` when `process` exists, `console.log` / `console.error` otherwise; `isInteractive = false`. Plan 3 replaces both with the FFM backends.
- Resolution order per value: command line → environment variable (if declared; empty variables are treated exactly as kore's `Parameters` treats them) → default → missing. A missing required value is a problem. Flags read the environment through `Converters.boolean`.
- Conversion through the declared `Converter` inside `isolated`: a `ConversionException` contributes its reason; anything else becomes "could not be read" without its message. For a `ChoiceConverter`, a refused value adds "did you mean '…'?" from `closestMatch` over `choices`.
- A sensitive value is never shown: problems name the option and show `SafeText.REDACTED` instead of the value. A sensitive option given on the command line while it also declares `fromEnvironment` writes the warning `warning: --token was given on the command line, where other users of this machine can see it; prefer the environment variable DAVILS_TOKEN` and goes on.
- Report format on standard error, exit `CommandExitCodes.USAGE`:
  ```text
  error: unknown option '--tempalte'; did you mean '--template'?
  error: missing argument <name>

  Run 'davils init --help' for usage.
  ```
- `execute` flow: limits → read (Task 3) → `--help`/`--version` (Task 5 renders; here: exit `SUCCESS` and write to standard output) → resolve values → bind the handles of this execution → run the action through `attempted`.
  - `RunScope.fail(message, code)` → `error: <message, escaped>` on standard error, that exit code.
  - Any other throwable of the action except the caller's own cancellation → `error: 'davils init' failed unexpectedly (<simple class name>)`, exit `CommandExitCodes.SOFTWARE`; its message is never written.
  - A command with subcommands but no `run`, called without a subcommand → its help on standard error, exit `USAGE`.
  - Success → `CommandExitCodes.SUCCESS`.

- [ ] **Step 1: Write the failing tests**, including:
```kotlin
test("a value comes from the command line before the environment") { … }
test("a declared environment variable fills a missing option") { … }
test("the default applies when neither gives a value") { … }
test("a refused choice suggests the closest one") {
    run("init", "app", "--template", "libary").stderr shouldContain "did you mean 'library'?"
}
test("a converter that throws an Error is reported as an invalid value, not as a crash") { … exit shouldBe CommandExitCodes.USAGE … }
test("fail writes the message and returns its exit code") { … }
test("an unexpected exception exits with SOFTWARE and does not show its message") { … stderr shouldNotContain "secret detail" … }
test("a second execute does not see the values of the first") {
    val cli = cli("echo") { val word by argument("word"); run { terminal.write("$word\n") } }
    cli.execute(listOf("one"), emptyMap(), first); cli.execute(listOf("two"), emptyMap(), second)
    second.stdout shouldBe "two\n"
}
test("the caller's cancellation is not turned into an exit code") { … shouldThrow<CancellationException> … }
```
and a property test in `SecrecyPropertyTest`: for arbitrary strings (with `HostileFragments` mixed in) given to the sensitive `--token`, via a converter that refuses everything and twice in a row, neither standard output nor standard error contains the raw value, and both stay `isSafeToShow`.

- [ ] **Step 2: Run to verify failure** – `./gradlew :klix-core:allTests`, expected FAIL.
- [ ] **Step 3: Implement `Terminal`, value resolution, the report and `execute`.**
- [ ] **Step 4: Run to verify pass** – expected PASS on JVM and Wasm.
- [ ] **Step 5: Dump the API, check, commit**
```bash
./gradlew kreateApiDump check
git add -A && git commit -m "feat(core): execute a command line with values from the environment and defaults"
```

### Task 5: Help and version

**Files:**
- Modify: `Cli.kt` (add `help`)
- Create: internal help renderer under `internal/`
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/HelpTest.kt`

**Interfaces:**
- Produces (in `Cli`): `public fun help(commandPath: List<String> = emptyList()): String` – throws `IllegalArgumentException` for an unknown path.
- `--help` writes `help(path)` to standard output; `--version` writes `<name> <version>\n`.
- Exact layout (golden tests, two-space indent, columns aligned to the longest entry of a section, sections separated by one empty line, trailing newline, no wrapping in v1):

  Root:
  ```text
  Usage: davils [options] <command>

  Creates new Davils projects

  Commands:
    init  Creates a new project

  Options:
    -h, --help     Show this help and exit
        --version  Show the version and exit
  ```
  `davils init`:
  ```text
  Usage: davils init [options] <name>

  Creates a new project

  Arguments:
    <name>  Directory of the new project

  Options:
    -t, --template <choice>  Template of the project (one of: library, service; default: library)
        --feature <text>     Feature to enable (repeatable)
        --token <text>       Access token (env: DAVILS_TOKEN)
    -y, --yes                Accept every default
    -h, --help               Show this help and exit
  ```
  Rules: type in `<…>` is the converter's `typeName`; "one of" only for a `ChoiceConverter`; a default of a sensitive value is never shown; an optional argument is written `[<name>]`; a section without entries is left out; descriptions and names are escaped.

- [ ] **Step 1: Write the failing golden tests** (both texts above, plus: hostile description stays `isSafeToShow`; sensitive default absent; unknown path throws).
- [ ] **Step 2: Run to verify failure.**
- [ ] **Step 3: Implement the renderer.**
- [ ] **Step 4: Run to verify pass.**
- [ ] **Step 5: Dump the API, check, commit** – `git commit -m "feat(core): render help and version"`

### Task 6: Entry point for JVM `main`

**Files:**
- Create: `klix-core/src/jvmMain/kotlin/com/davils/klix/core/Mains.kt`
- Test: `klix-core/src/jvmUnitTest/kotlin/com/davils/klix/core/MainsTest.kt`

**Interfaces:**
- Produces: `public fun Cli.main(argv: Array<String>): Nothing` – runs `execute(argv.toList())` in `runBlocking` and ends the process with the exit code. It delegates to `internal fun Cli.runMain(argv: Array<String>, terminal: Terminal, exit: (Int) -> Nothing): Nothing`, which the test calls with a throwing `exit`. Plan 3 moves the process exit to `knot-shutdown`.

- [ ] **Step 1: Write the failing test** – `runMain(arrayOf("--version"), recording, exit = { code -> throw Exited(code) })` throws `Exited(0)` and wrote the version.
- [ ] **Step 2: Run to verify failure.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run to verify pass.**
- [ ] **Step 5: Commit** – `git commit -m "feat(core): run a command line from a JVM main function"`

### Task 7: Documentation and the workspace

**Files:**
- Create: `README.md` (in the style of knot's: one paragraph what klix is, module table, installation through `exclusiveContent`, a short tour with the `davils init` example, what is not in 1.0.0 yet: prompts, styled output, spinner – they follow)
- Create: `AGENTS.md` (knot's file with the repository table, module purpose and dependencies of klix; code, security, test and build rules unchanged; plus the klix-specific rules of this plan's Global Constraints)
- Modify: `CHANGELOG.md` (`### Added` lists what Tasks 1–6 delivered)
- Modify in `/Users/lucas/Development/workspace` on a new branch `feature/klix` from `origin/develop`: `build.gradle.kts` (`library("klix") { path = "klix"; dependsOn("kore", "konfetti", "kollect", "knot") }`), the JSON graph further down in the same file, `README.md` table row `| klix | knot |`

- [ ] **Step 1: Write the files.**
- [ ] **Step 2: Verify klix** – `cd /Users/lucas/Development/klix && ./gradlew check`, expected `BUILD SUCCESSFUL`.
- [ ] **Step 3: Verify the workspace** – `cd /Users/lucas/Development/workspace && ./gradlew kreateLocalStatus`, expected klix listed after knot.
- [ ] **Step 4: Commit both, push neither**
```bash
cd /Users/lucas/Development/klix && git add -A && git commit -m "docs: describe klix and its rules"
cd /Users/lucas/Development/workspace && git add -A && git commit -m "build: add klix above knot"
```
Report branches and commit hashes to the owner.
