# AGENTS.md

Binding rules for every agent and every person working in this repository. klix is the command line library of Davils:
commands, arguments and options declared in a Kotlin DSL, values from the command line and the environment, help, errors
with suggestions, exit codes and `execute`, for Kotlin on the JVM, on WebAssembly (`wasmJs`) and on Kotlin/Native. It is
built on [Kore](https://github.com/davils-com/kore) and the exit codes of [knot](https://github.com/davils-com/knot),
follows the rules of Kore and knot and is published under the Apache License 2.0, with security first. Its first
consumer is a project initializer in the style of `npm create`, shipped later as a standalone binary.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `klix-core` | `com.davils:klix-core` | The DSL (`cli`, `CommandBuilder`, `ValueBuilder`, `ValueHandle`), `Cli` with `execute`, `help` and, on the JVM and Kotlin/Native, `main`, `Terminal`, `RunScope`, `CommandExitCodes` and `Limits`; reading the command line, resolving values, the report of problems and the help live in its `internal` package |
| `klix-files` | `com.davils:klix-files` | Converters for paths, files, directories and the standard streams, checks before the action and `argumentFiles` over a `Disk` of `katalog-files`; it has no `wasmJs` target, because `katalog-files` has no disk there |
| `klix-testing` | `com.davils:klix-testing` | `ScriptedTerminal`, a `Terminal` for tests that types a script into the prompts of a tool and shows what it drew as the lines of a screen, and `Keys`, the text of the keys that drive the prompts; the screen it emulates is its internal `Screen` |
| `build-logic` | - | One convention plugin per Kreate concern, composed by `klix.kotlin-library` for a library module, by `klix.host-library` for one without `wasmJs` and `klix.root` for the root project; they hold nothing but `plugins { }` and `kreate { }` |

`klix-core` builds on `kore-core`, `knot-shutdown` and `kotlinx-coroutines-core`, all three as `api`, because
`Converter`, `ExitCode` and suspending functions appear in its public API. `klix-testing` builds on `klix-core` as
`api`, because `ScriptedTerminal` is a `Terminal`. `klix-files` builds on `klix-core` and `katalog-files`, both as
`api`; `klix-core` never depends on it, so a tool without files does not carry the disk.

The root package is `com.davils.klix.core`, the DSL lives in `com.davils.klix.core.declaration`. The Java module
`com.davils.klix.core`, declared in `src/jvmMain/java/module-info.java`, exports both and never the `internal`
package. `klix-testing` has the single package `com.davils.klix.testing`, the root package of its module, and the Java
module `com.davils.klix.testing`, which exports it and requires `com.davils.klix.core` transitively.

klix uses Kore wherever Kore has the building block: `Converters` and `ChoiceConverter`, `ConversionException`,
`closestMatch`, `SafeText`, `immutableList()`, `isolated` and `attempted`, `processEnvironment`, `NameRule`,
`Limits` and `@DavilsDsl`. Never write a second version of something Kore has; what klix needs from Kore and Kore
does not offer yet is added to Kore, as `ChoiceConverter` was for 1.0.0.

## Targets

`klix-core` and `klix-testing` are Kotlin Multiplatform with the targets `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and
`mingwX64`, all declared in `klix.platform`. The Wasm tests run under Node.js. Every host compiles the klibs of all
three native targets, but the tests of a native target run only on a host of its operating system. The Kotlin/Native
toolchain is resolved, verified and installed by Kreate through `kreateSettings.nativeToolchainRepository`; the compiler
never downloads anything itself.

- Code lives in `src/commonMain/kotlin` unless it needs a process: `Cli.main` in `Mains.kt` lives in
  `src/jvmAndNativeMain/kotlin`, the source set Kreate shares between the JVM and the native targets, because Wasm has
  no process to end.
- A platform difference hides behind an `internal expect fun` in `<Role>.kt` with its `actual` in `<Role>.jvm.kt`,
  `<Role>.wasmJs.kt` and `<Role>.native.kt` in `src/nativeMain/kotlin`, such as `standardTerminal` in `Terminals.kt`.
  klix declares no `expect` or `actual` class.
- On the native targets the standard terminal writes UTF-8 through the C library of `platform.posix`, except to a
  Windows console: there `src/mingwMain/kotlin` writes UTF-16 with `WriteConsoleW`, so the text does not depend on the
  code page of the console. `writeStandardOutput` and `writeStandardError` in `StandardStreams.kt` of `nativeMain`
  are the `expect` for it, with their `actual` in `src/posixMain` for Linux and macOS and in `src/mingwMain`.
- `Cli.main` calls `occupyStandardStreams` first. On Linux and macOS it opens `/dev/null` in place of a standard stream
  that the caller closed, in the mode that cannot serve it, so no descriptor of the process, such as the signal pipe of
  knot, ever becomes a standard stream and a read or write of it fails as if it were still closed.
- The standard terminal has cursor control, which lets klix hide the cursor and redraw lines, when `TERM` is not
  `dumb` and the target agrees, and shows colours on top of it when `NO_COLOR` is unset or empty. The target agrees: on
  the JVM when the process has a terminal and, on Windows, `WindowsConsole.enableVirtualTerminal` could switch on
  virtual terminal processing for both outputs; on Linux and macOS when the standard output and the standard error are
  terminals; on Windows when `enableStyles` in `src/mingwMain/kotlin` could switch on virtual terminal processing for
  both, a mode that stays on after the process, as cmd and PowerShell leave it. `enableStyles` in `StandardStreams.kt`
  of `nativeMain` is its `expect`. The environment is checked first, so a tool with `TERM=dumb` never changes the mode
  of a console; `NO_COLOR` does change it, for cursor control.
- On the native targets raw mode, the input and the size of the terminal sit behind `enterStandardRawMode`,
  `leaveStandardRawMode`, `readStandardInput` and `standardWindowSize` in `RawModes.kt` of `nativeMain`. Their
  `actual` in `src/linuxMain` and `src/macosMain`, with the same text in both because `tcflag_t` and `nfds_t` differ in
  width, uses termios, `poll` and `ioctl` with `TIOCGWINSZ`; the one in `src/mingwMain` reads the console with
  `ReadConsoleInputW` and translates its key records into the escape sequences of a POSIX terminal, with
  `ENABLE_VIRTUAL_TERMINAL_INPUT` left off.
- On the JVM, raw mode, the input and the size of the terminal go through FFM (`java.lang.foreign`) in
  `src/jvmMain/kotlin`: `PosixConsole` with the `TermiosLayout` of Linux on x86_64 and aarch64 or of macOS, chosen by
  `os.name` and `os.arch`, and `WindowsConsole` over `kernel32`. klix uses FFM only when its own module has native
  access (`Module.isNativeAccessEnabled`), which only a grant gives: `--enable-native-access=com.davils.klix.core` on
  the module path, `ALL-UNNAMED` on the class path or `Enable-Native-Access: ALL-UNNAMED` in the manifest of a JAR
  started with `java -jar`; `--illegal-native-access=allow` is none. Without it, and on any other system, `consoleOf`
  gives a `RefusingConsole`, which touches no native code, so the JVM never warns and never throws: no raw mode, no
  input, no size, and on Windows no cursor control. Every downcall goes through `ForeignFunctions`, so both backends
  are tested with `FakeFunctions` on every host and against a real pseudo-terminal or console on their own host. The
  console is created on first use. A variadic C function, such as `ioctl`, declares
  `ForeignFunction.firstVariadic`; Apple silicon reads a variadic argument passed as a fixed one as garbage. The unit
  tests run on the class path with `--enable-native-access=ALL-UNNAMED`, set in `klix.testing`, so their output stays
  free of the warning of the JVM.
- The standard terminal has input when it is interactive and can read raw input: on Kotlin/Native always then, on
  the JVM only with native access on one of the systems above, and on `wasmJs` never. klix prompts only when the
  terminal is interactive, has cursor control and has input, and no flag declared with `skipsPrompts()` is `true`;
  otherwise every prompt takes its non-interactive answer without reading anything. A prompt reads on the thread of
  the caller in polls of at most `INPUT_POLL`, 50 ms, and checks for cancellation between two polls.
- On `wasmJs` the standard terminal is never interactive and `execute` returns the exit code; ending a process is up
  to the host.
- JavaScript interop is written with `js("...")` or `@JsFun` in `src/wasmJsMain/kotlin` only, behind a file-level
  `@file:OptIn(ExperimentalWasmJsInterop::class)`, and every access to `process` is guarded.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green. `check` compiles with warnings as errors, runs Detekt with type resolution, the
Kreate rule set and `allRules` over the main and the test sources, the unit tests on the JVM, on Node.js and on the
native target of the host, Kover verification at 97 % of lines, branches and instructions, the API and semver check, the
license header check, the changelog check, every Trivy scan and the Kreate assurance gate, which blocks on every
finding. The gate reads OSV.dev and deps.dev and Trivy downloads its database, so `check` needs the network. The build
runs on JDK 25; `gradle/gradle-daemon-jvm.properties` pins the daemon to it and toolchains are never downloaded.

## Code rules

Enforced by Detekt with the Kreate rule set, the `libraries` rule set, `allRules` and warnings as errors, without a
baseline, for main and test sources alike. Build scripts and `build-logic` follow the same rules, although Detekt does
not analyse them.

- **License header first.** Every `.kt`, `.kts`, `.java`, `.properties` and YAML file starts with the Apache 2.0
  header, byte for byte as in the existing files; only the files Gradle generates in `gradle/` are exempt.
  `kreateLicenseHeaderCheck` and Detekt enforce it.
- **No comments.** No `//`, no `/* */` other than the license header. Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, and never on internal or private
  declarations; protected members of public open or abstract classes are API and get KDoc. A new declaration gets
  the version it first ships in; existing `@since` values never change. KDoc states what a caller must know:
  behaviour on invalid input, the limits that apply, thread safety, the targets it exists on and every security
  consideration.
- **No `else`.** Return early; a `when` over a sealed type or an enum is exhaustive without `else ->`. At most two
  `return` statements per function.
- **At most two chained calls.** Name intermediate results and computed conditions.
- **Named arguments** wherever a call passes two or more values of which the meaning is not obvious from the call.
- **One top-level type per file**, named after it; a file of functions is named after its role, such as
  `ValueResolving.kt`.
- **No package for a single file.** A subpackage holds at least two files. A file that would stand alone in a
  package lives in the parent package instead. Exceptions are the root package of a module and an `internal` package.
- **No `!!`, no `lateinit`.** Model absence as a type or return early.
- **Explicit API.** Everything is `internal` unless a consumer needs it. A type only klix creates, such as `Cli`,
  `RunScope` or `ValueHandle`, has an `internal` constructor.
- **Names.** No type, file, function or property carries the name of the library as a prefix: `Terminal`,
  never `KlixTerminal`. The package says where a declaration comes from. The only prefix is
  `Davils` on the annotations of Kore. The ids of the Gradle plugins in `build-logic` keep their `klix.` prefix.
- **`@DavilsInternal`** API of Kore is used only through a local or file-level `@OptIn(DavilsInternal::class)`, and
  every such use is listed under [Kore internals](#kore-internals).
- **Immutable values.** Public types are immutable; public collections are copied with `immutableList()`,
  `immutableSet()` or `immutableMap()` of Kore, never stored from `toList()` or `+`. `immutableSet()` keeps no order:
  what is shown in order is sorted first.
- **No public `data class`.** It freezes `copy` and `componentN` into the binary API. Write a regular class with
  `equals`, `hashCode` and `toString`, its values declared in the constructor; `value class` stays allowed.
- **Explicit return types** on public functions with an expression body or a result; a block body that returns
  nothing omits `: Unit`, which the compiler rejects as redundant.
- **Kotlin first**, Java only where Kotlin offers no equivalent, and only in `jvmMain`. Suspending calls are the
  primary API and a declaration is a DSL of builders marked `@DavilsDsl`. Experimental Kotlin API is allowed only through a
  local `@OptIn` and never appears in a public signature.
- **Nothing global.** No mutable singletons, no static configuration and no threads or timers of the library's own. The
  one sanctioned exception is `Cli.main` in `src/jvmAndNativeMain/kotlin/com/davils/klix/core/Mains.kt`, the one place
  that blocks a thread with `runBlocking` and ends the process, and only when a `main` function calls it. It ends the
  process through `endProcess`, whose `actual` in `Mains.jvm.kt` and `Mains.native.kt` calls `exitProcess`, because the
  Kotlin standard library offers `exitProcess` to the JVM and to Kotlin/Native separately and not to the source set they
  share. For the duration of the command it installs a knot `Shutdown` on the process, whose task `klix-terminal`
  leaves raw mode, resets the style and shows the cursor when an interrupt or a termination signal ends the process,
  and uninstalls it before the process ends.
  Detekt's `ExitOutsideMain` and `ForbiddenMethodCall` exclude these three files and no other. Executing a
  command has no effect outside it: the action runs in the coroutine of the caller, and klix never chooses a dispatcher
  of its own.
- **No logging.** klix writes to the `Terminal` it is given and nowhere else.
- **No reflection.** Nothing beyond the `KProperty` parameter of `getValue`, and never `kotlin-reflect`, so a tool
  built with klix can later be compiled with GraalVM `native-image`.

## Security rules

The command line, the environment and every text that a converter or an action throws may come from an attacker; the
texts of a declaration come from the author of the tool. klix is built so that a mistake of an author fails closed.

- **Limits before work.** The command line is checked against `Limits` before it is read: the count and the length
  of its arguments, the repeats of an option, the depth of the commands and the count of declarations. A new limit
  goes into `Limits`, never into a private constant.
- **No input decides the complexity.** The grammar of the command line and the rules for names are written by hand or
  as `NameRule`s of Kore, never as regular expressions.
- **Every text klix says is a `Message`.** Internal code writes through `Wording`, which fills the placeholders of a
  message or of its translation once; what it fills in is escaped before. A new text is a new constant of `Message`.
- **A script is a constant.** The completion scripts take the name of the tool, which is kebab case, and nothing else.
  Candidates reach the shell only as the answer of `__complete`, one per line, and a script never evaluates them.
- **Escape untrusted text exactly once, at the sink.** Every text that may come from input, an argument, the value of an
  environment variable, the message of a `ConversionException` or of `fail` and `failIf`, and every text of a
  declaration in the help, is written through `SafeText.text` or `SafeText.quoted` of Kore. Names and values are quoted
  with `SafeText.quoted`, in double quotes. Names that a declaration rule already restricts to a safe alphabet, such as
  the names of commands and options, are shown as they are.
- **Sensitive values are secrets.** A value declared `sensitive()` appears only as `SafeText.REDACTED`: not in an
  error, not as the reason of its converter, not as a suggestion and not as a default in the help. A sensitive option
  that reads an environment variable warns when it is given on the command line.
- **No raw input in exceptions.** Messages are constant text plus escaped, bounded fields. The message of an
  exception that an action throws is never written: the error names the command and the simple name of the type.
- **Foreign code is contained.** Converters run inside `isolated` of Kore, actions inside `attempted`; never
  `runCatching`. What they throw becomes a problem or an exit code, never an exception out of `execute`. The
  cancellation of the calling coroutine is thrown on; fatal errors pass through.
- **Hide what Java must not reach.** Kotlin's `internal` is `public` in the bytecode, so a Java caller on the module
  path reaches every internal class of an exported package. Reading, resolving and rendering live in the `internal`
  package, which `module-info.java` does not export.
- **Every sink has an injection test.** Errors and the help are tested with `HostileFragments` and `isSafeToShow` of
  `kore-testing`; a sensitive value has a property test that it appears nowhere, and every limit has a test at the
  limit and one past it.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes, such as `RecordingTerminal`, live next to
  the tests that use them in a `fixture` folder, which holds at least two files.
- One `context` per behaviour or function; test names read as sentences.
- Tests live in `src/commonUnitTest/kotlin`, which runs on the JVM, on Wasm and on the native target of the host, in
  the package of the code they test. A test of `src/jvmAndNativeMain` lives in `src/jvmAndNativeUnitTest/kotlin`, a
  test that needs the JVM in `src/jvmUnitTest/kotlin`, and one that needs a real pseudo-terminal or console of its
  system in `src/linuxX64Test/kotlin`, `src/macosArm64Test/kotlin` or `src/mingwX64Test/kotlin`, which run only on a
  host of that system. `src/test` is rejected by the build.
- Help is tested against golden texts; a change of the layout changes them in the same commit.
- Property tests with adversarial generators for every security invariant.
- Every change ships with its tests; a fixed weakness ships with a test that would have caught it.

## Build

- A library module applies exactly one plugin, `id("klix.kotlin-library")` or, without `wasmJs`,
  `id("klix.host-library")`, and declares nothing but its description and its dependencies, through the
  configurations of the source sets such as `commonMainApi`. `kore-testing` reaches every test suite through
  `klix.testing`. Detekt, Kover, Kotest, Trivy, the compiler and publishing are configured only in
  `build-logic`, through Kreate.
- `build-logic` holds no Kotlin classes, no tasks of its own and no Gradle API calls beyond reading the version
  catalog. What Kreate cannot express yet is added to Kreate, never programmed here.
- Every plugin in `build-logic` configures one Kreate concern and applies `klix.base`:

  | Plugin | Configures |
  |---|---|
  | `klix.base` | The Kreate plugin, the group and the version |
  | `klix.dependency-locking` | Strict locking of every configuration |
  | `klix.git-hooks` | The Git hooks |
  | `klix.trivy` | Every Trivy scan |
  | `klix.assurance` | The assurance gate, its members and its `ignore` rules |
  | `klix.platform` | The JDK, the Kotlin compiler, the JVM and native targets and the Java module name |
  | `klix.web-platform` | The `wasmJs` target |
  | `klix.web-tools` | Node.js and Yarn for the Wasm target, from the repositories of the settings |
  | `klix.testing` | Kotest, the test suites and `kore-testing` |
  | `klix.detekt` | Detekt and its reports |
  | `klix.coverage` | Kover and its verification |
  | `klix.api-validation` | The API dump and the semver check |
  | `klix.docs` | Dokka |
  | `klix.publish` | The POM, the release guard and the Davils repository |
  | `klix.archives` | The legal files and the manifest of every archive |
  | `klix.tool-classpaths` | The version floors on the class paths of the build tools |
  | `klix.changelog` | The changelog check |
  | `klix.license-header` | The license header check |

  `klix.kotlin-library` and `klix.host-library` compose them for a module and add only the class paths the assurance
  gate reads;
  `klix.root` composes them for the root project. A new concern gets a plugin of its own, never a block in a
  composing plugin.
- A new module is added to `settings.gradle.kts`, to the members of `klix.assurance` and to
  `.github/kotlin-workflow.yml`: its reproducible tasks and artifacts, `publish.tasks`,
  `release.publications.list` and `attest.subjects`. A module missing from the release list is silently left out of
  a release.
- Dependencies are declared in `gradle/libs.versions.toml`. Libraries of JetBrains, Kore, knot and katalog may be added
  when they are needed; every other dependency needs the approval of a maintainer.
- Only `repo.davils.com` serves `com.davils` and its subgroups, through `exclusiveContent`. Nothing is ever resolved
  from `mavenLocal()`; a local build installed by `kreateLocalPublish` comes only through the repository the Kreate
  settings plugin declares, and only while local mode is on, never in CI.
- After a dependency changes, refresh the locks and the verification metadata in one run and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache
  ```

- klix builds only with released versions of Kreate, Kore, knot and katalog; a snapshot is never put into the catalog.

## Kore internals

klix opts into these `@DavilsInternal` declarations of Kore; Kore changes them only in a major version:
`SafeText.text`, `SafeText.quoted`, `SafeText.REDACTED` and `immutableList`. A new use is added here and to the
table of Kore's `AGENTS.md`.

## Public API

The `api/*.api` dumps are the contract. `kreateApiCheck` fails on every unrecorded change and `kreateApiSemverCheck`
on a version that does not match it. A deliberate change is recorded with `./gradlew kreateApiDump` and gets a
`CHANGELOG.md` entry. A breaking change needs a major version and a commit marked as breaking. Deprecate before
removing: `@Deprecated` with a `ReplaceWith`, for at least one minor release. Every module carries the same version.
The values of `CommandExitCodes` and the grammar of the command line never change within a major version.

## Releases

The version lives in `gradle.properties` and nowhere else; `kreateReleaseGuard`, which runs before every
publication, refuses a build whose resolved version differs from it, so no environment variable can change what is
published. Every build without a release tag is a `-SNAPSHOT`. A release is a tag without a `v`, such as `1.0.0`,
that equals that version, sits on a commit of `main` and is built without any snapshot tooling; the guard refuses
every other combination before anything is published. Snapshots go to `https://repo.davils.com/snapshots`, releases
to `https://repo.davils.com/releases`, and never to Maven Central. The pipeline publishes with
`publishAllPublicationsToDavilsRepository` and `--no-configuration-cache`, with the credentials in
`DAVILS_MAVEN_NAME` and `DAVILS_MAVEN_SECRET`, as kotlin-workflow hands them to Gradle, and the signing key in
`ORG_GRADLE_PROJECT_signingInMemoryKey`, `…KeyId` and `…KeyPassword`; a release without a signing key fails. The
GitHub release is titled with a `v`, such as `v1.0.0`, and carries the section of `CHANGELOG.md` as its notes. A
release of klix needs released versions of Kore, knot and katalog.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope, such as
`feat(core): ...`, `fix(core): ...` or `build: ...`. Small commits, one concern each. Commit only when
asked. No `Co-Authored-By` trailer and no other attribution to tools or AI assistants.
