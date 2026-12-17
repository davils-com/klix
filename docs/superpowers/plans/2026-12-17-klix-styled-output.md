# klix 1.1 – styled output, spinner and restoration – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `klix-core` writes styled output that honours `NO_COLOR`, shows a spinner around a block of work and restores the terminal through knot-shutdown when `Cli.main` is interrupted, on the JVM, Linux, macOS and Windows.

**Architecture:** Styles are SGR escape sequences built in common code and written only when `Terminal.supportsStyles` holds. Each target decides `supportsStyles` for its standard terminal behind the existing `standardTerminal()` expect; native Windows enables virtual terminal processing through the console API. The spinner animates in a coroutine of the caller. `Cli.main` installs a knot `Shutdown` whose task resets the style and shows the cursor.

**Tech Stack:** Kotlin 2.5.0 Multiplatform, kotlinx-coroutines 1.11.0, kore 3.4.1 (`SafeText`), knot-shutdown 4.0.0, Kotest, Kreate 5.11.0.

**Spec:** `docs/superpowers/specs/2026-12-07-klix-design.md` (step 3 of its delivery order) with the amendment `docs/superpowers/specs/2026-12-17-klix-terminal-native-design.md`.

## Rulings made while planning

- **Output now, input with the prompts.** Step 3 of the spec names the termios and console backends. This plan
  delivers only the output side: styles, cursor, spinner, restoration. Raw mode, key input, the terminal size and their FFM, termios
  and `ReadConsoleInputW` backends move to the plan of step 4, where the prompts that consume them are designed
  together with them. Cost if wrong: the input API is designed one plan later.
- **No FFM yet.** Without raw mode, the JVM needs FFM only to switch on virtual terminal processing on Windows. The
  JVM therefore reports `supportsStyles = false` on Windows until step 4 brings FFM. Cost if wrong: JVM tools on
  Windows stay plain for one more step.
- **Restoration only through `Cli.main`.** knot's `install` exists only on the JVM and Kotlin/Native, and `Cli.main`
  is the one place allowed to touch the process. `execute` keeps its signature (a new parameter would break the
  binary API of 1.0.0); a host that calls `execute` itself handles its signals. Cost if wrong: a later overload.
- **Virtual terminal processing stays on** after a native Windows tool ends, as with cmd and PowerShell, which switch
  it on themselves.

## Global Constraints

- AGENTS.md of klix is binding:
  - License header on every new `.kt` file, byte for byte.
  - No comments, no `else`, at most two `return`s, at most two chained calls, named arguments.
  - KDoc with `@since 1.1.0` on new public API only.
  - One top-level type per file.
  - Detekt `allRules`, warnings as errors, 120 columns.
- The version is `1.1.0` in `gradle.properties`. Every public addition gets an entry in `## 1.1.0 - 2026-12-17` of
  `CHANGELOG.md` and a refreshed dump through `./gradlew kreateApiDump`.
- Every text from an author or from input that reaches a styled sink goes through `SafeText.text` of kore exactly
  once.
- Tests are Kotest `FunSpec`, golden strings with `shouldBe`, never the string `shouldContain`, which is too slow on
  Kotlin/Native.
- Local runs need `JAVA_HOME=~/.local/share/mise/installs/java/temurin-25.0.5.1+2.0.LTS`,
  `DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer` and `-Pkreate.local=false`.
- Escape sequences, exactly:
  - `RESET = "\u001B[0m"`
  - `HIDE_CURSOR = "\u001B[?25l"`
  - `SHOW_CURSOR = "\u001B[?25h"`
  - `CLEAR_LINE = "\r\u001B[K"`
  - a style is `"\u001B[" + codes joined by ";" + "m"`.

## Review Focus

1. A `NO_COLOR` that is set but empty counts as unset (no-color.org); `TERM=dumb` switches styles off. Task 1 tests
   both.
2. Text with escape sequences of its own in `styled`, `success`, `warning` and the spinner label never reaches the
   terminal raw. Tasks 1 and 3 test it.
3. A command that ends normally under `Cli.main` writes no restoration sequence. Only an interrupted one does. Task 4
   tests it.
4. A spinner whose block throws or is cancelled still clears its line and shows the cursor. Task 3 tests both.
5. A Windows handle that is a pipe, not a console, never gets its mode changed and yields plain output. Task 2 tests
   it.

---

### Task 1: Styles in common code

**Files:**
- Modify: `gradle.properties` (version `1.1.0`)
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/Style.kt`
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/Styles.kt`
- Modify:
  - `klix-core/src/commonMain/kotlin/com/davils/klix/core/Terminal.kt`
  - `klix-core/src/commonMain/kotlin/com/davils/klix/core/RunScope.kt`
  - `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/Execution.kt`
- Modify: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/fixture/RecordingTerminal.kt`
- Test:
  - `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/StyleTest.kt`
  - `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/internal/StylesTest.kt`
- Docs: `CHANGELOG.md`, `README.md`, `klix-core/api/*`

**Interfaces:**
- Produces:
  - `public enum class Style(internal val code: Int) { BOLD(1), DIM(2), RED(31), GREEN(32), YELLOW(33), BLUE(34), CYAN(36) }`
  - On `Terminal`: `public val supportsStyles: Boolean get() = false`
  - In `internal/Styles.kt`:
    - `internal fun stylesAllowed(environment: Map<String, String>): Boolean`
    - `internal fun painted(text: String, styles: List<Style>, isEnabled: Boolean): String`
    - the constants `RESET`, `HIDE_CURSOR`, `SHOW_CURSOR`, `CLEAR_LINE`
  - On `RunScope`:
    - `public fun styled(text: String, vararg styles: Style): String`
    - `public fun success(message: String)`
    - `public fun warning(message: String)`
  - On the fixture: `RecordingTerminal(isInteractive: Boolean = false, override val supportsStyles: Boolean = false, onWriteError: (String) -> Unit = {})`

- [ ] **Step 1: Write the failing tests**

  - **`StylesTest`** (internal):
    - `stylesAllowed(emptyMap())` is `true`.
    - `stylesAllowed(mapOf("NO_COLOR" to "1"))` is `false`.
    - `stylesAllowed(mapOf("NO_COLOR" to ""))` is `true`.
    - `stylesAllowed(mapOf("TERM" to "dumb"))` is `false`.
    - `painted("x", listOf(Style.BOLD, Style.GREEN), isEnabled = true)` is `"\u001B[1;32mx\u001B[0m"`.
    - `painted("x", listOf(Style.RED), isEnabled = false)` is `"x"`.
    - `painted("x", emptyList(), isEnabled = true)` is `"x"`.
  - **`StyleTest`**, through `cli("tool") { run { … } }.execute(emptyList(), emptyMap(), terminal)`:
    - **styled:** `styled("ok", Style.GREEN)` is `"\u001B[32mok\u001B[0m"` with `supportsStyles = true` and `"ok"`
      without it.
    - **styled escapes:** `styled("a\u001B[2Jb")` contains no `'\u001B'`. Assert
      `('\u001B' in result) shouldBe false`, plain terminal.
    - **success:** `success("Created demo")` writes `"\u001B[32m✔\u001B[0m Created demo\n"` to stdout with styles and
      `"Created demo\n"` without.
    - **warning:** `warning("slow disk")` writes `"\u001B[33mwarning:\u001B[0m slow disk\n"` to stderr with styles and
      `"warning: slow disk\n"` without.
    - **fail is labelled:** `fail("disk full")` with styles writes `"\u001B[31merror:\u001B[0m disk full\n"` to
      stderr.
    - **existing goldens:** The 1.0.0 golden texts of `ExecuteTest` and `HelpTest` stay unchanged on a terminal
      without styles.

- [ ] **Step 2: Run them to verify they fail**

  Run: `./gradlew :klix-core:jvmUnitTest -Pkreate.local=false`
  Expected: FAIL. The build does not compile, because `Style`, `supportsStyles`, `styled`, `success` and `warning`
  are missing.

- [ ] **Step 3: Implement**

  - `Style`, `supportsStyles` (default `false`), `Styles.kt` and the three `RunScope` members, as in Interfaces.
  - `styled`, `success` and `warning` run their text through `SafeText.text(value = …)` once, with its default
    maximum length.
  - `Execution` paints its own labels when `terminal.supportsStyles` holds: `error:` in `Style.RED`, `warning:` in
    `Style.YELLOW`. The rest of the line stays plain.
  - Set the version to `1.1.0`.
  - Add `## 1.1.0 - 2026-12-17` with an `### Added` entry for styles, `success` and `warning` to `CHANGELOG.md`.
  - Retitle the README section "Not in 1.0.0 yet" to "Not in 1.1.0 yet" and drop styled output from it.
  - KDoc:
    - **`supportsStyles`:** klix writes styles only when it holds, and a custom terminal keeps `false` unless it
      shows ANSI styles.
    - **`styled`:** the text is escaped and shortened to kore's `Limits.MAX_DISPLAY_LENGTH`.

- [ ] **Step 4: Run the tests and the API dump**

  Run: `./gradlew :klix-core:jvmUnitTest :klix-core:macosArm64Test :klix-core:wasmJsTest kreateApiDump -Pkreate.local=false`
  Expected: PASS. The dumps gain `Style`, `Terminal.getSupportsStyles` and the three `RunScope` functions.

- [ ] **Step 5: Commit**

  ```bash
  git add -A && git commit -S -m "feat(core): write styled text, success and warning lines that honour NO_COLOR"
  ```

### Task 2: Styles of the standard terminal on every target

**Files:**
- Modify:
  - `klix-core/src/jvmMain/kotlin/com/davils/klix/core/internal/Terminals.jvm.kt`
  - `klix-core/src/nativeMain/kotlin/com/davils/klix/core/internal/Terminals.native.kt`
  - `klix-core/src/nativeMain/kotlin/com/davils/klix/core/internal/StandardStreams.kt`
  - `…/linuxMain/…/StandardStreams.linux.kt`, `…/macosMain/…/StandardStreams.macos.kt`, `…/mingwMain/…/StandardStreams.mingw.kt`
- Test:
  - `klix-core/src/mingwX64Test/kotlin/com/davils/klix/core/internal/StandardStreamsTest.kt`
  - `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/TerminalTest.kt`
- Docs: `Terminal.standard()` KDoc, `AGENTS.md` (Targets), `SECURITY.md` (limitations)

**Interfaces:**
- Consumes: `stylesAllowed` from Task 1.
- Produces:
  - `internal expect fun enableStyles(): Boolean` in nativeMain `StandardStreams.kt`.
  - mingwMain: `internal fun enableVirtualTerminal(handle: HANDLE?): Boolean`.

- [ ] **Step 1: Write the failing tests**

  - **`TerminalTest`, context "the standard terminal":** a new test "shows no styles while tests run without a
    terminal", with `Terminal.standard().supportsStyles shouldBe false`. It passes today because of the default. It
    stays as a guard that the actuals never report styles without a terminal.
  - **`StandardStreamsTest` (mingwX64Test)**, set up like the existing console test (`AllocConsole`, saved and restored
    std handles, `CreateConsoleScreenBuffer`):
    - **"switches on virtual terminal processing on a console":**
      - `enableVirtualTerminal(buffer)` is `true`.
      - `GetConsoleMode` of the buffer has `ENABLE_VIRTUAL_TERMINAL_PROCESSING`.
      - After `writeConsole(buffer, "\u001B[31mX")`, `ReadConsoleOutputCharacterW` at `COORD(0,0)` reads `"X"`.
      - `ReadConsoleOutputAttribute` at `COORD(0,0)` has `FOREGROUND_RED` set and `FOREGROUND_GREEN` and
        `FOREGROUND_BLUE` clear.
    - **"leaves a pipe alone":** `enableVirtualTerminal(pipeWriteHandle)` is `false`.

- [ ] **Step 2: Run them to verify they fail**

  Run: `./gradlew :klix-core:compileTestKotlinMingwX64 -Pkreate.local=false`
  Expected: FAIL with "Unresolved reference 'enableVirtualTerminal'". The test itself runs only on the Windows leg of
  CI.

- [ ] **Step 3: Implement**

  - **JVM:** `supportsStyles` holds when all three are true:
    - `System.console()?.isTerminal() == true`;
    - `System.getProperty("os.name")` does not start with `"Windows"`;
    - `stylesAllowed(processEnvironment())`.
  - **Native:** `supportsStyles = stylesAllowed(processEnvironment()) && enableStyles()`. The environment is checked
    first, so a `NO_COLOR` tool never changes a console mode.
  - **Linux and macOS `enableStyles`:** `isatty(STDOUT_FILENO) != 0 && isatty(STDERR_FILENO) != 0`.
  - **mingw:**
    - `enableStyles` is `enableVirtualTerminal` of the output handle and of the error handle.
    - `enableVirtualTerminal` reads `GetConsoleMode` and returns `false` when that fails. Otherwise it sets
      `mode or ENABLE_VIRTUAL_TERMINAL_PROCESSING` and returns whether `SetConsoleMode` succeeded.
  - **wasmJs:** keeps the default `false`.
  - **Docs:**
    - The `standard()` KDoc and the Targets section of AGENTS.md say when each target reports styles.
    - SECURITY.md says the JVM writes no styles on Windows yet.

- [ ] **Step 4: Run the tests**

  Run: `./gradlew :klix-core:jvmUnitTest :klix-core:macosArm64Test :klix-core:compileTestKotlinMingwX64 :klix-core:compileTestKotlinLinuxX64 -Pkreate.local=false`
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add -A && git commit -S -m "feat(core): show styles on the standard terminal of every target that has one"
  ```

### Task 3: The spinner

**Files:**
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/Spinning.kt`
- Modify: `klix-core/src/commonMain/kotlin/com/davils/klix/core/RunScope.kt`
- Test: `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/SpinnerTest.kt`
- Docs: `CHANGELOG.md`, `README.md` (drop the spinner from "Not in 1.1.0 yet"), `klix-core/api/*`

**Interfaces:**
- Consumes: `painted`, `HIDE_CURSOR`, `SHOW_CURSOR`, `CLEAR_LINE`, `RecordingTerminal(onWriteError = …)` from Task 1.
- Produces:
  - `public suspend fun <T> spinner(label: String, block: suspend () -> T): T` on `RunScope`.
  - `internal suspend fun <T> spinning(terminal: Terminal, label: String, interval: Duration, block: suspend () -> T): T`.
  - `internal val SPINNER_FRAMES: List<String> = listOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏")`.
  - `internal val SPINNER_INTERVAL: Duration = 80.milliseconds`.

- [ ] **Step 1: Write the failing tests** (`SpinnerTest`, through `spinning` unless noted)

  Let `frame(i) = "\r\u001B[36m${SPINNER_FRAMES[i]}\u001B[0m Generating\u001B[K"`.

  - **"names the work once without a terminal":** terminal not interactive, no styles. The result is the block's
    value, stderr is `"Generating\n"` and stdout is `""`.
  - **"draws a frame and clears it":** interactive with styles, `interval = 1.hours`, block returns `42` at once.
    stderr is `HIDE_CURSOR + frame(0) + CLEAR_LINE + SHOW_CURSOR`.
  - **"turns while the work suspends":** `interval = 1.milliseconds`. The block awaits a `CompletableDeferred` that
    `onWriteError` completes on the third frame.
    - `stderr.startsWith(HIDE_CURSOR + frame(0) + frame(1) + frame(2)) shouldBe true`.
    - `stderr.endsWith(CLEAR_LINE + SHOW_CURSOR) shouldBe true`.
  - **"shows the cursor when the work fails":** the block throws. The exception propagates, and stderr ends with
    `CLEAR_LINE + SHOW_CURSOR`.
  - **"shows the cursor when cancelled":** the block awaits forever and the job is cancelled. stderr ends with
    `CLEAR_LINE + SHOW_CURSOR`.
  - **"escapes the label":** the label is `"a\u001B[2Jb"` and the terminal is plain. `('\u001B' in stderr) shouldBe
    false`.
  - **"fail inside the spinner ends the command":** through `cli { run { spinner("x") { fail("disk full") } } }`. The
    exit code is `CommandExitCodes.FAILURE`. On a plain terminal stderr is `"x\nerror: disk full\n"`.

- [ ] **Step 2: Run them to verify they fail**

  Run: `./gradlew :klix-core:jvmUnitTest -Pkreate.local=false`
  Expected: FAIL to compile because `spinning`, `spinner` and `SPINNER_FRAMES` are missing.

- [ ] **Step 3: Implement**

  - **Without animation:** when `terminal.isInteractive && terminal.supportsStyles` does not hold, write the escaped
    label and `"\n"` to stderr once and return `block()`.
  - **With animation:**
    - Inside `coroutineScope`, launch the animation. It writes `HIDE_CURSOR`, then for each frame in turn writes
      `"\r" + painted(frame, CYAN) + " " + label + "\u001B[K"` and then calls `delay(interval)`.
    - Run `block()` in `try` and in `finally` call `cancelAndJoin()` on the animation, then write
      `CLEAR_LINE + SHOW_CURSOR`.
    - klix starts no thread of its own.
  - `RunScope.spinner` calls `spinning(terminal, label, SPINNER_INTERVAL, block)`.
  - KDoc on `spinner`:
    - The spinner writes to the standard error.
    - It animates only while `block` suspends: blocking work belongs in `withContext(Dispatchers.IO)`.
    - The label is escaped.
  - CHANGELOG entry for `spinner`; README: drop the spinner from "Not in 1.1.0 yet".

- [ ] **Step 4: Run the tests and the API dump**

  Run: `./gradlew :klix-core:jvmUnitTest :klix-core:macosArm64Test :klix-core:wasmJsTest kreateApiDump -Pkreate.local=false`
  Expected: PASS.

- [ ] **Step 5: Commit**

  ```bash
  git add -A && git commit -S -m "feat(core): show a spinner while a block of work suspends"
  ```

### Task 4: Restore the terminal when `Cli.main` is interrupted

**Files:**
- Create: `klix-core/src/commonMain/kotlin/com/davils/klix/core/internal/Restoration.kt`
- Modify: `klix-core/src/jvmAndNativeMain/kotlin/com/davils/klix/core/Mains.kt`
- Test:
  - `klix-core/src/commonUnitTest/kotlin/com/davils/klix/core/internal/RestorationTest.kt`
  - `klix-core/src/jvmAndNativeUnitTest/kotlin/com/davils/klix/core/MainsTest.kt`
- Docs: `Cli.main` KDoc, AGENTS.md ("Nothing global" now names the knot installation), `CHANGELOG.md`, `README.md`

**Interfaces:**
- Consumes: `RESET`, `SHOW_CURSOR` from Task 1, and from knot-shutdown 4.0.0:
  - `shutdown(scope) { }`
  - `Shutdown.register { announce { task(name) { action { } } } }`
  - `Shutdown.initiate()`
  - `Shutdown.install()`
  - `ProcessInstallation.uninstall()`
- Produces: `internal fun Shutdown.restoring(terminal: Terminal): ShutdownRegistration`. It registers the task
  `klix-terminal` in the announce phase, which writes `RESET + SHOW_CURSOR` to stderr when
  `terminal.supportsStyles` holds.

- [ ] **Step 1: Write the failing tests**

  - **`RestorationTest`:** a `Shutdown` on a `CoroutineScope(SupervisorJob())`, cancelled after the test.
    - **"resets the style and shows the cursor":** `restoring(terminal)` with styles, then `initiate()`. stderr is
      `"\u001B[0m\u001B[?25h"`.
    - **"writes nothing to a plain terminal":** without styles, stderr is `""` after `initiate()`.
  - **`MainsTest`:** "writes no restoration when the command ends". Use `runMain` with a styled `RecordingTerminal`,
    an action that writes `"ok\n"` and a fake `exit`. stdout is `"ok\n"`, stderr is `""` and the exit code is `0`.
    This holds because the installation is uninstalled before the exit, so knot's exit hook never runs the
    restoration.

- [ ] **Step 2: Run them to verify they fail**

  Run: `./gradlew :klix-core:jvmUnitTest -Pkreate.local=false`
  Expected: FAIL to compile because `restoring` is missing.

- [ ] **Step 3: Implement**

  - Write `restoring` as in Interfaces.
  - In `runMain`:
    - Create the shutdown on its own `CoroutineScope(SupervisorJob())`, named after the program.
    - Call `install()` on it, then `restoring(terminal)`.
    - Run `execute` in `try`. In `finally`, call `uninstall()` and cancel the scope.
    - Then call `exit(code)` as today.
  - On SIGINT or SIGTERM, knot's hook runs the shutdown, and with it the restoration, before the process ends.
  - Docs:
    - **`Cli.main` KDoc:** It installs a knot shutdown for the duration of the command, and Ctrl+C restores the
      terminal.
    - **AGENTS "Nothing global":** It names this installation as part of the sanctioned exception.
    - **CHANGELOG:** an entry for the restoration.
    - **README:** drop the restoration from "Not in 1.1.0 yet". What is left there is the prompts, raw mode and
      `klix-testing`.

- [ ] **Step 4: Run the whole check**

  Run: `./gradlew assemble check -Pkreate.local=false`
  Expected: BUILD SUCCESSFUL.
  - **Native tests:** `assemble` compiles the shared metadata, which caught `exitProcess` before. `macosArm64Test`
    passes, `linuxX64Test` and `mingwX64Test` are skipped on macOS.
  - **Gates:** Kover reaches 97 %. Detekt, the API check and the semver check (1.0.0 → 1.1.0 is a minor change) are
    green.

- [ ] **Step 5: Commit**

  ```bash
  git add -A && git commit -S -m "feat(core): restore the terminal when an interrupt ends Cli.main"
  ```

- [ ] **Step 6: Manual check on a real terminal (macOS)**

  Build a tiny `main` that runs `spinner("wait") { delay(10.seconds) }`, start it in a terminal and press Ctrl+C.
  Expected: the cursor is visible again and no style is left on.
