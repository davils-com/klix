# klix 1.1 – the terminal on every target

Date: 2026-12-17
Status: approved by the owner
Amends: [2026-12-07-klix-design.md](2026-12-07-klix-design.md), steps 3 and 4 of its delivery order

## Intent

The first consumer of klix, `kreate`, the project initializer of Kreate, is shipped as a Kotlin/Native binary for
Linux, macOS and Windows and should feel like `npm create` from its first version. The owner decided that the
interactive part of klix comes first, before `kreate`: raw mode, styled output, a spinner, the prompts and
`klix-testing`. The design of 2026-12-07 decided all of this but predates the native targets of klix 1.0.0: its
terminal backend exists only on the JVM, through FFM. This amendment adds the native targets and fixes the release.

## What stays as decided on 2026-12-07

Everything in "Concurrency and lifecycle", "Prompts without a TTY", "Values from the environment", "Testing" and
"DSL shape" of the original design: prompt logic as common state machines over key events, the restoration of the
terminal through `knot-shutdown`, the mandatory non-interactive answer of an ad-hoc prompt, tests against a real
pseudo-terminal without a coverage exclusion, and `klix-testing` comparing the visible screen through a small
terminal emulator.

## Goals

- Raw mode, terminal size, key input and styled output on the JVM, `linuxX64`, `macosArm64` and `mingwX64`.
- Styles that honour `NO_COLOR` and plain output when the standard output is not a terminal.
- A spinner, the prompts text, secret, select, multi-select and confirm, `prompting { }` on declared values.
- The terminal restored on every exit path, Ctrl+C included.
- `klix-testing` for the tests of tools built with klix.

## Non-goals

- Interactive input on `wasmJs`: it stays never interactive, prompts fall back as in CI.
- Shell completion, full-screen TUIs, mouse input (unchanged from 2026-12-07).

## Anti-goals

- A terminal left in raw mode, with a hidden cursor or with a style switched on, after any exit path.
- A secret echoed, on any target.
- A behaviour that differs between the JVM and a native target for the same key presses.

## Constraints

- AGENTS.md of klix: platform differences behind an `internal expect fun` with its `actual` per source set, no
  `expect` or `actual` class, Detekt `allRules`, Kover at 97 %, every limit in `Limits`.
- No new dependency beyond JetBrains, Kore and knot.

## Approaches

| | Approach | Trade-off | Decision |
|---|---|---|---|
| A | One backend per target: FFM on the JVM, `platform.posix` termios on Linux and macOS, the console API of `platform.windows` on Windows | Four small backends behind one common interface, each using what its platform offers without glue | **Chosen** |
| B | FFM only, native targets stay never interactive | Smallest change, but `kreate` is a native binary and would get no prompts | Rejected |
| C | A C library of its own through Kreate's C interop, shared by every target | One implementation, but a native build step in a pure Kotlin library and no help for the JVM | Rejected |

## Decided

- **JVM:** through FFM as decided: termios on Linux and macOS, the console API on Windows. The JVM warns
  when restricted methods are called by a module that was not granted native access; a library cannot grant it to
  itself. The documentation tells the author of a tool to start it with
  `--enable-native-access=com.davils.klix.core`, or `ALL-UNNAMED` on the class path.
- **Linux and macOS native:** termios through `platform.posix` (`tcgetattr`, `tcsetattr`), the size through
  `ioctl(TIOCGWINSZ)`, input as bytes from the standard input, decoded from escape sequences by the common decoder.
- **Windows native:** the console API of `platform.windows` in `src/mingwMain`: the console modes of the input and
  output handles, `ENABLE_VIRTUAL_TERMINAL_PROCESSING` for styled output, key input through `ReadConsoleInputW` and
  its virtual-key records, Ctrl+C through the console control handler, as `WriteConsoleW` already does for output.
- **Source sets:** the native backends live in `linuxMain`, `macosMain` and `mingwMain`, or in `nativeMain` where
  Linux and macOS share the termios code; each difference sits behind an `internal expect fun`.
- **Release:** steps 3 and 4 ship together as klix **1.1.0**, because `kreate` needs both. Each step gets its own
  implementation plan, written when the step before is done.

## Left to the builder

- Exact API names and the split of the work into commits.
- How the termios code is shared between Linux and macOS.
- The pseudo-terminal used by the tests of each target.
