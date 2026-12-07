# klix – design

Date: 2026-12-07
Status: draft, awaiting approval (all open questions answered)

## Intent

klix is the command line library of Davils: a Kotlin DSL with which developers build powerful, robust CLI tools.
Its first consumer is a **project initializer** in the style of `npm create`, `uv init` and `bun create`, shipped as a
**standalone binary**.

klix lives in the existing, empty repository `davils-com/klix` and follows the shape and the rules of the other Davils
libraries (kore, knot, …): Kotlin Multiplatform for `jvm` and `wasmJs`, built with Kreate, the same `AGENTS.md`
rules, CI through `kotlin-workflow`, published to `repo.davils.com`.

## Why not kore's `Parameters`

`kore-core` already has `com.davils.kore.core.arguments.Parameters`: a flat schema of options read from the command
line, the environment and value sources, declared as delegated properties of a subclass. It has no subcommands and no
positional arguments (everything after `--` lands unread in `rest`, other positionals are unknown arguments), no
interactive input and no terminal output. A CLI tool needs all of these.

## Goals (v1)

What the initializer needs, and therefore what klix v1 delivers:

- **Command tree:** a root command with nested subcommands, e.g. `davils init my-app --template library`.
- **Arguments and options:** positional arguments, options with long and short names, flags, repeatable options,
  typed values through converters, defaults, required values.
- **Help and errors:** generated help per command, `--help` and `--version`, error messages that name every problem
  and suggest close matches ("did you mean `--template`?").
- **Interactive prompts:** text input, select (arrow keys), multi-select, confirm.
- **One declaration, every mode:** a value is declared once. Given on the command line, it is used. Missing and the
  terminal is interactive, klix prompts for it. Missing without a TTY or with `--yes` (or the equivalent the author
  declares), the default applies, otherwise it is a clear error. The author writes no separate code for the
  interactive and the CI case.
- **Output:** styled text (colours, emphasis) that honours `NO_COLOR` and plain output when stdout is not a terminal,
  a spinner/progress indicator around a block of work, success/warning/error lines.
- **Lifecycle:** defined exit codes; Ctrl+C inside a prompt restores the terminal and ends with a defined exit code;
  the terminal is never left in raw mode.
- **Testability for CLI authors:** a scripted terminal that feeds keystrokes and captures the rendered output.

## Non-goals (v1)

- Shell completion.
- Configuration files (konfig covers that).
- Full-screen TUIs, layouts, mouse input.
- Templates and file generation – that is the initializer's job.
- Building the native binary. GraalVM `native-image` support is added to **Kreate later**, as its own project.
- Changes to kore's `Parameters` beyond the prerequisites below.

## Anti-goals

- A tool built with klix that behaves differently between interactive use and CI in ways its author did not declare.
- A terminal left in raw mode or with a hidden cursor after any exit path.
- A sensitive value echoed in a prompt, help text, error or report.
- Reflection or anything else that blocks a later `native-image` build.

## Constraints

- Davils conventions as in kore's `AGENTS.md`: Kotlin 2.4, JDK 25, explicit API, no comments, no `else`, KDoc on
  public API with `@since`, one top-level type per file, immutable public types, Detekt with the Kreate rule set,
  Kover at 97 %, API dumps, changelog, license headers, Trivy and the Kreate assurance gate, `./gradlew check` green.
- Targets `jvm` and `wasmJs`. Platform-specific code behind `internal expect fun` with `actual` in `<Role>.jvm.kt` and
  `<Role>.wasmJs.kt`; no `expect`/`actual` classes.
- Every input is hostile: bounded by limits, escaped in every rendered text, as in kore.
- No reflection, so the initializer can later be compiled with `native-image`.
- klix joins the `workspace` dependency graph above kore and knot.

## Approaches considered

| | Approach | Trade-off | Decision |
|---|---|---|---|
| A | JVM code, standalone binary later via GraalVM `native-image`; terminal through FFM on the JVM | Stays in the Davils ecosystem and can use kore, katalog and every other library; needs `native-image` support in Kreate later; FFM in `native-image` on Windows is unverified | **Chosen** |
| B | Kotlin/Native targets (`linuxX64`, `macosArm64`, `mingwX64`, …) | Real native binaries with Kreate's existing C interop, but no Davils library has native targets, so klix and the initializer could use neither kore nor katalog | Rejected |
| C | Bundled JVM via `jpackage` | "Standalone", but ~50 MB and slow start; does not feel like `bun` or `uv` | Rejected |

## Decided design

### Modules

| Module | Artifact | Holds |
|---|---|---|
| `klix-core` | `com.davils:klix-core` | Command tree, arguments and options, parsing, help, errors with suggestions, exit codes, styled output, prompt logic (common), the terminal backend (JVM via FFM) |
| `klix-testing` | `com.davils:klix-testing` | A scripted terminal for tests of tools built with klix; never on a production class path |
| `build-logic` | – | Convention plugins as in kore |

- Prompt logic is common code: a prompt is a state machine over key events that renders to a terminal abstraction.
- The real terminal (raw mode, terminal size, TTY detection) lives in `jvmMain` and talks to the OS through FFM
  (termios on Linux and macOS, the console API on Windows).
- On `wasmJs`, klix behaves as if no TTY were attached: parsing, help and output work, prompts fall back to defaults
  or errors exactly like in CI.

### Relationship to kore

klix has its own command grammar. It depends on `kore-core` and builds on its building blocks – `Converters`,
`closestMatch`, the masking of sensitive values, escaping of rendered text and the limits approach – instead of
re-implementing them; kore's rules forbid copies of shared building blocks. Accepted cost: the organisation then has
two ways of reading arguments (`Parameters` for flat service parameters, klix for CLI tools).

### kore prerequisites (decided: change kore first)

Checked against kore `develop` (3.2.0): masking and escaping need no change. kore's rule is that the only mask is
`SafeText.REDACTED` and that other Davils libraries escape through `SafeText.text` and `SafeText.quoted`, which are
`@DavilsInternal`; klix uses them and is registered in kore's `@DavilsInternal` usage table (with `immutableList`,
which klix uses for its public collections). What is missing is that `Converters.choice(...)` and
`Converters.enum<E>()` return a plain `Converter` that cannot list its options, which `select` and suggestions need.
Decision of the owner: **kore is changed for klix**, in kore 3.3.0, before klix depends on it:

- a public `ChoiceConverter<T> : Converter<T>` with `choices: List<String>`, implemented by the converters of
  `Converters.choice` and `Converters.enum` (return types unchanged, so the change is not breaking),
- klix's row in the `@DavilsInternal` usage table of kore's `AGENTS.md`.

Process: the kore change is made on **its own branch** in `davils-com/kore`. Nothing is pushed and nothing is
released without the owner's explicit go-ahead. Until the kore release exists, klix builds against a local
`-local-SNAPSHOT` through the `workspace` setup.

### Concurrency and lifecycle (builder's proposal, accepted as call)

- `execute(argv)` and `run { }` are `suspend`; klix uses `kotlinx-coroutines-core`, which kore already depends on.
  A thin blocking entry for JVM `main` functions is fine.
- The spinner animates in a coroutine of the caller's scope: klix starts no thread or timer of its own, as kore's
  "nothing global" rule demands.
- Ctrl+C inside a prompt is a byte in raw mode and handled by klix. Outside raw mode (e.g. during a spinner with a
  hidden cursor) the process gets a real interrupt signal.
- **Decided: klix depends on `knot-shutdown`.** `execute` registers the restoration of the terminal (cursor shown,
  raw mode off, styles reset) as a task in an early phase of a knot `Shutdown`, so every cleanup the tool registers
  in later phases writes to a sound terminal. An author who already has a `Shutdown` passes it to klix; otherwise
  klix creates and installs one for the duration of `execute`. Why: two independent JVM shutdown hooks run
  concurrently in no defined order, and kore's rules forbid a library its own global hook; `knot-shutdown` is the
  place in Davils where that hook lives. Accepted cost: `konfetti`, `kollect` and `kore-kheck` come along, and klix
  sits above knot in the `workspace` graph.
- On `wasmJs`, `execute` returns the exit code; turning it into a process exit is up to the host. klix does not
  promise to be a Node.js command line host in v1.

### Prompts without a TTY

Declared values follow the "one declaration, every mode" rule. A prompt called ad hoc inside `run { }` (such as
`confirm(...)`) must take its **non-interactive answer as a mandatory parameter**, so the author always declares
what happens in CI. v1 prompts: text, secret (hidden input, never echoed), select, multi-select, confirm.

### Values from the environment

An option may declare an environment variable as a second source, as in kore's `Parameters`; the command line wins.

### Platforms of the terminal backend

**Decided: v1 supports Linux, macOS and Windows.**

- Linux and macOS: termios through FFM, input decoded from escape sequences.
- Windows: the console API through FFM (console modes, virtual-key input records, enabling VT processing for
  output), Ctrl+C handled through the console control handler as well.
- CI runs the terminal tests on all three operating systems, which needs Windows and macOS runners in the pipeline
  (`kotlin-workflow` may have to learn a runner matrix).
- Known risk for later: whether GraalVM `native-image` supports FFM downcalls on Windows is unverified. It concerns
  the Kreate `native-image` work, not klix itself, but must be checked before a Windows binary is promised.

### Testing

- Common code (grammar, help, prompt state machines, key decoding, rendering) is covered like any Davils code.
- The FFM layer stays thin and is tested against a pseudo-terminal in CI (a pty on Linux and macOS, ConPTY on
  Windows); no coverage exclusion.
- `klix-testing` compares the **visible screen**, not the raw byte stream: it holds a small terminal emulator for the
  subset of escape sequences klix emits, so tests of authors do not break when klix changes how it redraws.

### DSL shape

Lambda-builder DSL; values are delegated properties declared inside a command block; `run { }` holds the action.
Illustrative, not final API:

```kotlin
fun main(argv: Array<String>) = cli("davils") {
    description = "Creates new Davils projects"

    command("init") {
        val name by argument("name") { describedAs("Directory of the new project") }
        val template by option("--template", "-t", type = choice("library", "service"))
            .prompting { select("Which template?") }
        val features by multiple("--feature").prompting { multiSelect("Which features?") }

        run {
            if (!confirm("Create $name from $template?")) return@run ExitCode.CANCELLED
            spinner("Generating files") { generate(name, template, features) }
            success("Created $name")
        }
    }
}.execute(argv)
```

## Delivery order

Each step is its own implementation plan and ends with working, tested software:

1. **kore 3.3.0:** `ChoiceConverter` and klix's row in the usage table (branch in kore, nothing pushed).
2. **klix foundation:** repository scaffold, command tree, arguments and options, environment values, help, errors
   with suggestions, exit codes, `execute`; a complete non-interactive CLI. klix joins `workspace`.
3. **Terminal and output:** the `Terminal` backends (termios on Linux and macOS, console API on Windows, through
   FFM), styled output with `NO_COLOR`, the spinner, the restoration of the terminal through `knot-shutdown`, CI on
   all three operating systems.
4. **Prompts and testing:** the prompts, `prompting { }` on declared values, the non-interactive rules and
   `klix-testing` with its screen emulator.

The plans for steps 3 and 4 are written once step 2 is done, because they build on its API.

## Left to the builder

- Exact API names, the DSL marker (`@DavilsDsl`), the structure of packages inside `klix-core`.
- The set of exit codes and their numbers.
- The limits (argument count, length, prompt input length) and their defaults.
- Key decoding details (escape sequences, Windows virtual-key codes).
- The name of the kore branch and how the kore changes are split into commits.
- Whether a `klix-bom` is worth it with two modules.
- Repository files copied from kore: `.github`, `.idea/copyright`, `detekt.yaml`, `gradle/`, `CONTRIBUTING.md`,
  `SECURITY.md`, `CODE_OF_CONDUCT.md`, `LICENSE`, `NOTICE`, issue templates, `kotlin-workflow.yml`.
- Adding klix to `davils-com/workspace`.
