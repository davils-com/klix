# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.1.0 - 2026-12-29

### Changed

- **A native tool that Ctrl+C ends exits with 130.** `Cli.main` restores the terminal first and then ends the process
  with exit code 130, instead of letting it die by SIGINT.
- **klix builds on Kore 3.5.0, knot 4.0.1, Kreate 5.12.2 and the pipeline of kotlin-workflow 2.2.0.** The JVM variants
  of every module now declare `org.gradle.jvm.version` 25, so Gradle refuses klix on an older JDK when it resolves the
  dependencies and not at run time.
- The help of an interactive terminal wraps its lines at the width of the terminal.
- **A word that may be a secret is hidden.** The word after an unknown option, which may be a mistyped one, and the word
  after a sensitive option no longer appear in an error, wherever klix reads them.
- **A native tool started without its standard streams keeps their numbers free.** On Linux and macOS `Cli.main` opens
  `/dev/null` for each one that is closed, so that no file the tool opens later is taken for one.

### Added

- **Short options as people type them.** `-xvf a.tar`, `-xvfa.tar` and `-xvf=a.tar` are the same.
- **More kinds of values.** `arguments` takes several positional arguments, `counted` counts a flag, `several` takes a
  fixed number of values at once, `pairs` gives a map, `unique` a set, `oneOf` a value per switch and `derived`
  computes its default. `negatable()`, `split()` and `impliedValue()` extend a flag or an option.
- **Rules for values.** `inRange`, `validate` with the rules of Kore and the suspending `check` refuse a value before
  the action runs, or warn about it. The command has `validate` for several values and `exclusive`, `requires`,
  `together` and `onlyWith` for its options.
- **More kinds of commands.** `alias`, also for several words, `chainsCommands`, `before`, `helpsWhenEmpty`,
  `information` for options such as `--license`, `ignoresCase` and `takesUnknownOptions` for a tool that wraps another.
- **More places a value comes from.** `environmentPrefix` gives every option a variable, `source` asks a `ValueSource`
  such as a configuration, and `argumentFiles` reads arguments from a file the user names with `@`. Argument files are
  off until a tool declares them, and the value of an option is never one.
- **Help that says more.** `group`, `epilog`, `placeholder`, `hidden` and `deprecated` shape the help, and
  `Cli.help(commandPath, columns)` wraps it to a width. `wording` translates every text of klix, each a constant of
  `Message`.
- **Shell completion.** `completion()` adds `--generate-completion` for Bash, Zsh and Fish, and
  `Cli.completionScript(shell)` returns the script. klix completes commands, options and choices; `suggests` adds files,
  directories, hosts, users or candidates of the tool. A sensitive value is never completed.
- **Progress and tables.** `RunScope.progress` shows a bar for work of a known size and `RunScope.table` writes aligned
  columns, cut to the width of an interactive terminal.
- **A new secret is typed twice.** `RunScope.newSecret` and `ValueBuilder.prompt(question, repeated)` ask until both
  answers are the same.
- **`klix-files`, a module for files.** Paths, files and directories of `katalog-files` are values with `mustExist`,
  `mustBeReadable` and `mustBeWritable`, `Converters.input` and `Converters.output` take `-` for the standard streams,
  and `argumentFiles(disk)` reads argument files from the disk. It covers the JVM and Kotlin/Native.
- Limits for all of it: `Limits.MAX_ALIAS_WORDS`, `MAX_ARGUMENT_FILE_LENGTH`, `MAX_SUGGESTIONS`, `MAX_TABLE_COLUMNS` and
  `MAX_TABLE_ROWS`.
- **Raw input and the size of a terminal.** `Terminal.readingInput { }` hands the text the user types, chunk by
  chunk, to its block while the terminal is in raw mode, and leaves raw mode however the block ends. `Terminal.columns`
  and `Terminal.rows` report the size, 80 x 24 by default. A terminal of 1.0.0 stays valid: it reads no input.
- **Whether a terminal reads input.** `Terminal.hasInput` says whether `readingInput` can hand out what the user
  types; klix reads input only when it holds. It is `false` unless a terminal overrides it, so a terminal of 1.0.0
  reports no input. The standard terminal has input when it is interactive, on the JVM only with native access on
  Linux on x86_64 or aarch64, macOS or Windows, and never on WebAssembly.
- **Raw input and styles on the JVM through FFM.** On the JVM the standard terminal switches to raw mode, reads the
  input and reports its size through the foreign function API of the JDK: termios on Linux on x86_64 and aarch64 and
  on macOS, the console API of `kernel32` on Windows, where it now shows styles too. It does so only when the tool
  grants klix native access, with `--enable-native-access=com.davils.klix.core` on the module path, `ALL-UNNAMED` on
  the class path or `Enable-Native-Access: ALL-UNNAMED` in the manifest of an executable JAR. Without the grant klix
  calls no native code and the JVM never warns: the terminal reads no input, keeps the default size and shows no styles
  on Windows, as in 1.0.0.
- **Prompts in `run { }`.** `RunScope.ask`, `RunScope.secret`, `RunScope.confirm`, `RunScope.select` and
  `RunScope.multiSelect` ask the user on the standard output and return the answer. Each takes a `default` that is
  also its answer where nobody can answer: klix asks only when the terminal is interactive, has cursor control and
  reads input. Without a `default` such a prompt ends the command with exit code 1. A secret is never shown, an empty
  answer to `ask` or `secret` is refused, and Ctrl+C or the end of the input ends the command with exit code 130.
- **Questions for declared values.** `ValueBuilder.prompt(question)` asks for an argument, an option or a flag when
  neither the command line nor its environment variable gives it, before the action runs and after the command line
  was found sound. A flag is confirmed, a `multiple` value with a choice converter is a selection of several choices,
  a sensitive value is a secret, a choice converter gives a selection and anything else is typed and read by its
  converter, asking again when it refuses. The selection of an optional value ends with `(none)`, which leaves it
  out. It asks only where the prompts of `run { }` ask, and the value falls back as without a question otherwise. A
  blank question, one on a flag that skips prompts and one on a `multiple` value without choices or that is sensitive
  are refused when the commands are declared.
- **A flag that skips prompts.** `ValueBuilder.skipsPrompts()` declares a flag, such as `--yes`, that makes every
  prompt of its command and the commands below it take its `default` when it is `true`, from the command line or from
  its environment variable. Only a flag may declare it.
- **Cursor control apart from colour.** `Terminal.hasCursorControl` says whether a terminal interprets ANSI control
  sequences; its default follows `hasStyles`. `TERM=dumb` switches it off, `NO_COLOR` does not, so the spinner still
  turns, without colour, and the terminal is still restored under `NO_COLOR`.
- **`klix-testing`, a module for testing a tool.** `ScriptedTerminal` is an interactive terminal with cursor control
  and input that types a script into the prompts of a tool, one element after the other, keeping what a prompt left
  for the next one and ending the input when the script is used up. `screen` holds the lines it shows, from the
  standard output and the standard error, without styles and wrapped at its columns; `output` and `errorOutput` hold
  the raw text and `isCursorVisible` whether the cursor shows. An element of the script is one read of the terminal,
  so the keys after an answer in the same element are dropped, as on a real terminal. `Keys` holds the text of Enter,
  Backspace, Up, Down, Space, Ctrl+C and Ctrl+D. It is meant for tests and never for production.
- **More styles.** `Style.ITALIC`, `Style.UNDERLINE`, `Style.MAGENTA` and `Style.WHITE`.
- **Styled output.** `Style` and `RunScope.styled` write text in colours and emphasis, `RunScope.success` and
  `RunScope.warning` write a line of success or a warning, and the `error:` and `warning:` labels of klix are painted
  as well. A terminal declares through `Terminal.hasStyles` whether it shows styles; the default is `false`, so
  a terminal of a 1.0.0 tool stays plain. Styles are never written when `NO_COLOR` is set to a value other than the
  empty text or `TERM` is `dumb`.
- **A spinner.** `RunScope.spinner(label) { }` turns a spinner on the standard error while its block suspends, hides
  the cursor meanwhile and clears its line and shows the cursor again however the block ends. Without a terminal it
  writes its label once.
- **The terminal restored on an interrupt.** `Cli.main` installs a shutdown of knot for the duration of the command;
  when Ctrl+C or a termination signal ends the process, it leaves raw mode, resets the style and shows the cursor
  first.

## 1.0.0 - 2026-12-16

### Added

- **Commands, arguments and options declared in a DSL.** `cli(name) { }` declares a program with nested commands,
  positional arguments (`argument`, `optionalArgument`), options (`required`, `defaulted`, `optional`, `multiple`) and
  flags, each with a description, an environment variable it reads and whether it is sensitive. Values are typed
  through the converters of Kore and read as delegated properties inside `run { }`. A declaration with a mistake is
  refused at once with every mistake listed.
- **Values from the command line, the environment and defaults.** `Cli.execute` reads the command line, takes a
  missing value from its environment variable and then from its default, and runs the action of the command reached.
  `--` ends the options, and an option takes the next argument as its value even when it starts with `-`.
- **Errors with suggestions.** Every problem of a command line is reported at once on the standard error, with "did
  you mean" for unknown commands, options and refused choices, and ends with exit code 2. A sensitive value is shown
  only as `****`, and a sensitive option given on the command line draws a warning.
- **Help and version.** `--help` and `-h` write the generated help of a command, `--version` the version of the
  program, and `Cli.help` returns the help as text.
- **Exit codes.** `CommandExitCodes` for success, failure, usage, an unexpected failure of the software and
  cancellation; `RunScope.fail` ends an action with a message and a code of its choice, `RunScope.failIf` does so when a
  condition holds, and an unexpected exception ends it with code 70 without showing its message.
- **A terminal and an entry point for a process.** `Terminal` with `Terminal.standard()` for the standard output and
  error of the process, `Terminal.writeln` for a line, and `Cli.main` for a `main` function on the JVM and on
  Kotlin/Native.
- **Five targets.** `klix-core` is published for `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`, with the
  same behaviour on every target. `Cli.main` exists on every target but Wasm, which has no process to end, and on the
  native targets the standard terminal writes through the C library, and to a Windows console through its console
  API, so text beyond ASCII shows whatever the code page of the console.
