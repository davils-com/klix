# klix

klix is the command line library of Davils: a Kotlin DSL for powerful, robust command line tools on the JVM, on
WebAssembly (`wasmJs`) and on Kotlin/Native. A program declares its commands, arguments and options once; klix reads
them from the command line, the environment and sources of the tool's own, converts them with the converters of
[Kore](https://github.com/davils-com/kore), writes the help, reports every problem with a suggestion and ends with a
defined exit code. Its exit codes are those of [knot](https://github.com/davils-com/knot). It is published under the
[Apache License 2.0](LICENSE).

| Module | Artifact | What it holds |
|---|---|---|
| `klix-core` | `com.davils:klix-core` | Commands, arguments and options declared in a DSL, values from the command line, the environment and other sources, help, shell completion, prompts, progress and tables, errors with suggestions, exit codes and `execute` |
| `klix-files` | `com.davils:klix-files` | Paths, files and directories as values with checks, `-` for the standard input and output, and arguments from files, on the disk of [katalog](https://github.com/davils-com/katalog) |
| `klix-testing` | `com.davils:klix-testing` | `ScriptedTerminal` and `Keys`, to test the prompts and the output of a tool against what its screen shows |

All are Kotlin Multiplatform libraries for the targets `jvm`, `wasmJs`, `linuxX64`, `macosArm64` and `mingwX64`,
`klix-files` without `wasmJs`, which has no disk. They are written for Kotlin 2.4 or newer, `klix-files` for Kotlin
2.5. On the JVM they require JDK 25 and are the named Java modules `com.davils.klix.core`, `com.davils.klix.files` and
`com.davils.klix.testing`. On Wasm they are tested under Node.js. The native targets cover Linux on x86_64, macOS on
Apple silicon and Windows on x86_64.

## Installation

klix is published to the Davils repository, not to Maven Central. Declare it for the `com.davils` group only:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.davils:klix-core:1.1.0")
    implementation("com.davils:klix-files:1.1.0") // only for paths and files
}
```

In a multiplatform project, declare it in `commonMain`; Gradle picks the artifact of each target. A Maven build names
the JVM artifact directly, `com.davils:klix-core-jvm`.

## A tour

```kotlin
val davils = cli("davils") {
    description = "Creates new Davils projects"
    version = "1.0.0"

    command("init") {
        description = "Creates a new project"
        val name by argument("name") { describedAs("Directory of the new project") }
        val template by defaulted("--template", "-t", default = "library", type = Converters.choice("library", "service")) {
            describedAs("Template of the project")
        }
        val features by multiple("--feature") { describedAs("Feature to enable") }
        val token by optional("--token") {
            describedAs("Access token")
            sensitive()
            fromEnvironment("DAVILS_TOKEN")
        }
        val isYes by flag("--yes", "-y") { describedAs("Accept every default") }

        run {
            failIf(token == null, "set DAVILS_TOKEN to create a project")
            success("Created $name from $template with ${features.size} features")
        }
    }
}

fun main(argv: Array<String>): Unit = davils.main(argv)
```

`cli` checks the declaration at once and throws an `IllegalArgumentException` that lists every mistake, such as a name
that is not kebab case, an option declared twice or a required argument after an optional one. Values are delegated
properties: they are read inside `run { }`, never while the commands are declared. Every `execute` declares the
commands anew, so two executions never share a value.

| Declaration | Command line | Value | When it is not given |
|---|---|---|---|
| `argument(name)` | `app` | the positional argument | an error |
| `optionalArgument(name, type)` | `app` | the positional argument or `null` | `null` |
| `arguments(name, count = 1..9)` | `a b c` | a list of arguments, one or more by default | an error, or an empty list when `count` starts at 0 |
| `required(names)` | `--name app` | the value of the option | an error |
| `defaulted(names, default)` | `--name app` | the value of the option | the default |
| `derived(names, default = { … })` | `--name app` | the value of the option | what the block computes, which may read other values |
| `optional(names)` | `--name app` | the value of the option or `null` | `null` |
| `multiple(names)` | `--tag a --tag b` | every value of a repeated option, in order | an empty list |
| `unique(names, type)` | `--tag a --tag a` | the values without repetition, in order | an empty set |
| `several(names, count = 2)` | `--size 80 24` | the values the option takes at once | `null` |
| `pairs(names)` | `-D key=value` | a map, in order | an empty map |
| `oneOf("--small" to 1, "--large" to 2)` | `--large` | the value of the switch that is given | `null`, or its `default` |
| `counted(names)` | `-vvv` | how often the flag is given | `0` |
| `flag(names)` | `--yes` | `true` when given | `false` |

`--` ends the options: everything after it is an argument. An option takes the next argument as its value, even when
it starts with `-`, so `--offset -5` works; a long option also takes it after `=`. Short options can be bundled and
take their value directly, so `-xvf a.tar`, `-xvfa.tar` and `-xvf=a.tar` are the same. An option that is given twice is
an error unless it may be repeated: klix never picks one of two contradicting values.

`execute(argv, environment, terminal)` is the suspending entry for any host and returns the exit code; `main(argv)` on
the JVM and on Kotlin/Native runs it for a `main` function and ends the process. `Terminal.standard()` writes to the
standard output and the standard error of the process; a test passes a terminal of its own.

## Values and their rules

The block of a declaration describes the value:

```kotlin
val port by defaulted("--port", "-p", default = 8080, type = Converters.int) {
    describedAs("Port to listen on")
    placeholder("port")
    inRange(1..65535)
    validate { value -> if (value < 1024) warn("needs the rights of an administrator") }
}
val color by defaulted("--color", default = "auto", type = Converters.choice("auto", "always", "never")) {
    impliedValue("always")
}
val isPushed by flag("--push") { negatable() }
val tags by multiple("--tag") { split(",") }
```

| In the block | What it does |
|---|---|
| `describedAs`, `placeholder`, `inGroup`, `hidden`, `deprecated` | how the help shows the value |
| `fromEnvironment`, `noEnvironment`, `sensitive` | where the value may come from, and that it is a secret |
| `prompt`, `skipsPrompts` | see [Prompts](#prompts) |
| `inRange`, `validate`, `check` | rules of the value; `validate` takes those of Kore, `check` may suspend |
| `negatable` | a flag also has `--no-<name>` |
| `impliedValue` | the option may be given without a value, so its value needs a `=` |
| `split` | one text holds several values |
| `takesUnknownOptions` | an argument with several values takes options klix does not know, for a tool that wraps another |
| `suggests` | see [Shell completion](#shell-completion) |

Rules between values belong to the command. klix checks them before the action runs and reports every problem at once:

```kotlin
command("publish") {
    val output = group("Output", description = "How the result is shown")
    val isJson by flag("--json") { inGroup(output) }
    val isXml by flag("--xml") { inGroup(output) }
    val user by optional("--user")
    val password by optional("--password") { sensitive() }
    val storage by defaulted("--storage", default = "disk", type = Converters.choice("disk", "s3"))
    val bucket by required("--bucket")
    val from by defaulted("--from", default = 0, type = Converters.int)
    val to by defaulted("--to", default = 10, type = Converters.int)

    exclusive("--json", "--xml")
    together("--user", "--password")
    onlyWith("--storage", "s3", "--bucket")
    validate { if (from > to) fail("--from is after --to") }

    run {
        if (storage == "s3") success("Uploading to the bucket $bucket")
        success("Published $from to $to")
    }
}
```

`requires(option, others)` is the one-sided `together`, and `exclusive(…, isRequired = true)` wants exactly one of its
options. An option of `onlyWith` is refused next to another choice, and a required one is demanded only with its own
choice; read it only then.

## Commands

```kotlin
val tool = cli("tool") {
    environmentPrefix("TOOL")
    helpsWhenEmpty()
    alias("ci", "commit", "--all")
    information("--license", description = "Show the license and exit") { "Apache License 2.0" }
    val isVerbose by flag("--verbose", "-v")

    before { if (isVerbose) terminal.writeError("verbose\n") }

    command("commit") {
        epilog = "Examples:\n  tool commit --all"
        val isAll by flag("--all", "-a")
        run { success("Committed, all: $isAll") }
    }
    command("save") {
        deprecated("use commit")
        run { success("Saved") }
    }
}
```

| In a command | What it does |
|---|---|
| `alias(name, words)` | another word for a subcommand, alone or with its first arguments |
| `before { }` | runs before the action of a subcommand |
| `chainsCommands()` | one call runs several subcommands in their order: `tool clean build test` |
| `helpsWhenEmpty()` | an empty command line shows the help |
| `information(names) { }` | an option that writes a text and ends, such as `--license` |
| `hidden()`, `deprecated(advice)`, `epilog` | how the help shows the command |
| `environmentPrefix(prefix)` | every option reads a variable, such as `TOOL_COMMIT_ALL`; on the root command |
| `ignoresCase()` | commands and options match in any letter case; on the root command |
| `source(…)`, `argumentFiles(…)`, `wording { }`, `completion()` | see below; on the root command |

## Where a value comes from

klix takes a value from the first of these that has one:

1. the command line,
2. its environment variable, where an empty text counts as not set,
3. the sources of the tool, in the order they are declared,
4. the user, when the value has a `prompt` and the terminal can ask,
5. its default.

A `ValueSource` puts any configuration behind the options. klix asks it for the texts of an option by its command and
name, converts and checks them like those of the command line, and names the source in an error:

```kotlin
class Settings(private val values: Map<String, String>) : ValueSource {
    override val name: String = "tool.properties"

    override suspend fun read(key: ValueSourceKey): List<String>? = values[key.dotted]?.let(::listOf)
}

val tool = cli("tool") {
    source(Settings(mapOf("serve.port" to "9090")))
    command("serve") {
        val port by defaulted("--port", default = 8080, type = Converters.int)
        run { success("Listening on $port") }
    }
}
```

`argumentFiles(reader)` lets the user keep arguments in a file and name it as `@file`. It is off until a tool declares
it. The value of an option is never a file, so a password that starts with `@` stays what it is. Words are separated
by white space, `'` and `"` keep words together, `\` takes the next character as it is outside of `'`, and `#` starts
a comment. A path of Windows therefore needs `'C:\data'`. `@@name` is the plain word `@name`, a file does not read
another one, and all files of a call share the limit `Limits.MAX_ARGUMENT_FILE_LENGTH`. `klix-files` brings a reader
for the disk.

## Help and errors

`--help` and `-h` write the help of the command reached so far, `--version` the name and version of the program:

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

On an interactive terminal the help wraps at its width; everywhere else its lines stay whole.
`Cli.help(commandPath, columns)` gives the same text to a tool that writes documentation.

`wording { }` on the root command translates what klix itself says. Every text is a constant of `Message` with named
placeholders, and klix refuses a placeholder the message does not have:

```kotlin
wording {
    translate(Message.USAGE, "Aufruf")
    translate(Message.UNKNOWN_OPTION, "die Option {option} gibt es nicht")
}
```

The reasons of the converters of Kore, such as `is not a valid integer`, and the keys `y` and `n` stay English.

A command line with problems names all of them on the standard error, suggests close matches and runs nothing:

```text
error: unknown option "--tempalte"; did you mean "--template"?
error: missing argument "<name>"

Run "davils init --help" for usage.
```

| Exit code | Constant | Meaning |
|---|---|---|
| 0 | `CommandExitCodes.SUCCESS` | The command did what it was asked |
| 1 | `CommandExitCodes.FAILURE` | The action reported a failure with `fail` or `failIf` |
| 2 | `CommandExitCodes.USAGE` | The command line could not be read |
| 70 | `CommandExitCodes.SOFTWARE` | The action failed with an exception it did not report |
| 130 | `CommandExitCodes.CANCELLED` | The user cancelled the command |

## Styled output

Inside `run { }`, `success` writes a line to the standard output and `warning` one to the standard error, and
`styled(text, Style.BOLD, Style.GREEN)` returns text in styles for `terminal.write`. klix paints its own `error:` and
`warning:` labels the same way. Styles are written only when `Terminal.hasStyles` holds: for the standard terminal
when the standard output and the standard error are terminals, `NO_COLOR` is unset or empty and `TERM` is not `dumb`.
Every text is escaped first, so `success`, `warning` and `fail` take plain text, never the result of `styled`.

`spinner("Generating files") { … }` turns a spinner on the standard error while its block suspends and returns what
the block returns. Without a terminal it writes its label once as a line, so a build log still names the work. Ask
before or after a spinner, never inside its block: the spinner would draw over the prompt.

`progress` shows a bar for work of a known size, and `table` writes aligned columns to the standard output:

```kotlin
run {
    progress("Copying", total = files.size.toLong()) {
        files.forEach { file ->
            copy(file)
            advance()
        }
    }
    table {
        column("Name")
        column("Size", alignment = Alignment.END)
        files.forEach { file -> row(file.name, file.size.toString()) }
    }
}
```

`advance` may be called by several coroutines at once. A bar follows the rules of the spinner. A table escapes every
cell, so no cell adds a line, and on an interactive terminal it cuts the widest cells until the table fits.

## Shell completion

`completion()` on the root command adds `--generate-completion <shell>` for `bash`, `zsh` and `fish`, which writes the
script of the shell:

```bash
tool --generate-completion bash > ~/.local/share/bash-completion/completions/tool
tool --generate-completion zsh > ~/.zfunc/_tool          # a directory of fpath
tool --generate-completion fish > ~/.config/fish/completions/tool.fish
```

The script asks the tool itself, so it never goes out of date: `tool __complete init --t` answers with the candidates.
klix completes commands, aliases, options and the values of a choice. `suggests` adds the rest:

```kotlin
val output by optional("--output") { suggests(Suggested.FILES) }
val branch by argument("branch") { suggests { typed -> branches().filter { name -> name.startsWith(typed) } } }
```

`suggests { }` runs whenever the user presses Tab, so it must be quick and change nothing. Its candidates are data to
the shell and never code. A sensitive value is never completed. Windows PowerShell has no script yet.

## Prompts

Inside `run { }`, `ask`, `secret`, `confirm`, `select` and `multiSelect` ask the user and return the answer. Each takes
a `default`, which is also its answer where nobody can answer, so every prompt says what happens in CI:

```kotlin
command("init") {
    flag("--yes", "-y") {
        describedAs("Accept every default")
        skipsPrompts()
    }

    run {
        val name = ask("Project name", default = null)
        val template = select("Template", listOf("library", "service"), default = "library")
        val features = multiSelect("Features", listOf("docs", "testing"), default = listOf("testing"))
        failIf(!confirm("Create $name from $template?", default = true), "nothing was created")
        success("Created $name with ${features.size} features")
    }
}
```

klix asks only when the terminal is interactive, has cursor control and reads input (`Terminal.hasInput`), and no
flag of the command or of a command above it that is declared with `skipsPrompts()`, such as `--yes`, is `true`, from
the command line or from its environment variable. klix reads such a flag itself, so it needs no property; bind it
with `val isYes by flag(…)` only when the action reads it too. Otherwise each prompt takes its `default` without
writing anything; with `default = null`, `ask`, `secret` and `select` end the command with exit code 1 and
`error: cannot ask "Project name" without an interactive terminal`. An empty `default` of `ask` or `secret` and a
`default` of `select` or `multiSelect` that is not one of the choices are mistakes of the author and end the command
with exit code 70.

`newSecret("New password", repeated = "Again")` asks twice and starts over until both answers are the same, and
`prompt(question, repeated)` does so for a declared value.

Prompts are drawn on the standard output and escape every text they show. `secret` never shows the secret, not while it
is typed and not in the line that sums up the answer, where it appears as `****`. `ask` and `secret` refuse an empty
answer with `enter a value`. Ctrl+C or the end of the input inside a prompt restores the terminal and ends the command
with `error: cancelled` and exit code 130.

A prompt reads in raw mode, on the thread of the caller, which it blocks for at most 50 ms between two checks for
cancellation. Raw mode ends with the prompt however it ends, and `Cli.main` also leaves it, resets the style and shows
the cursor when a termination signal ends the process during a prompt. A prompt takes the keys of one read up to its
answer and drops the rest, so a paste of several lines answers one prompt only. Widths are counted in code points, one
column each, so a line with wide characters, such as CJK text or emoji, can wrap on a real terminal and leave a stale
line behind when the prompt redraws. A prompt must not run inside the block of `spinner { }`, whose spinner would draw
over the prompt.

A value declared with `prompt(question)` is asked for when neither the command line nor its environment variable gives
it, before the action runs:

```kotlin
command("init") {
    flag("--yes", "-y") {
        describedAs("Accept every default")
        skipsPrompts()
    }
    val name by argument("name") { prompt("Project name") }
    val template by defaulted("--template", default = "library", type = Converters.choice("library", "service")) {
        prompt("Template")
    }
    val features by multiple("--feature", type = Converters.choice("docs", "testing")) { prompt("Features") }
    val token by optional("--token") {
        fromEnvironment("KREATE_TOKEN")
        sensitive()
        prompt("Access token")
    }

    run {
        createProject(name = name, template = template, features = features, token = token)
        success("Created $name from $template")
    }
}
```

`kreate init` in a terminal asks for the name, the template, the features and the token; `kreate init demo --yes`
asks nothing and takes the defaults. A flag asks yes or no, a `multiple` value with a choice converter lets the user
mark several choices, a sensitive value is asked as a secret, a choice converter gives a selection with the cursor on
the default, and any other value is typed and read by its converter, which asks again with its reason when it refuses
the answer. An empty answer takes the default of `defaulted` and leaves `optional` and `optionalArgument` out; the
selection of such an optional value ends with `(none)`, where its cursor starts. Questions are asked only where the
prompts of `run { }` ask; elsewhere the value falls back as without a question, so a missing required value is still
reported before anything is asked, with exit code 2. Problems of the command line are always reported first, and a
question is never asked for them.

## Files

`klix-files` makes paths, files and directories values of a command, on a disk of `katalog-files`:

```kotlin
val disk = Disk(Dispatchers.IO)

val tool = cli("tool") {
    argumentFiles(disk)

    command("convert") {
        val input by argument("input", type = Converters.input(disk)) {
            mustExist()
            suggests(Suggested.FILES)
        }
        val output by argument("output", type = Converters.output(disk)) { suggests(Suggested.FILES) }
        val cache by optional("--cache", type = Converters.directory(disk)) {
            mustExist()
            mustBeWritable()
            suggests(Suggested.DIRECTORIES)
        }

        run { output.write(input.readText().uppercase()) }
    }
}
```

`tool convert - out.txt` reads the standard input and `tool convert in.txt -` writes the standard output, byte for byte
on every system. A file is written atomically, so a failure keeps the old content. `readText` and `readBytes` hold at
most `maxReadSize` of the disk; `read { source -> … }` has no such limit. `Converters.path`, `Converters.file` and
`Converters.directory` give the handles of `katalog-files`.

`mustExist`, `mustBeReadable` and `mustBeWritable` give an early, friendly error. They are no protection: another
process can replace a file between the check and its use. On the JVM `katalog-files` runs on a native library, and the
JDK warns when a tool loads one without native access. Grant it with `--enable-native-access=com.davils.katalog.files`
on the module path or `ALL-UNNAMED` on the class path, or declare `Disk(Dispatchers.IO) { native = NativeUse.Never }`
to run on the JDK alone; the README of katalog says what that changes.

## Testing a tool

`klix-testing` tests a tool built with klix the way a person uses it. Add it to the tests only, in `commonTest` of a
multiplatform project:

```kotlin
dependencies {
    testImplementation("com.davils:klix-testing:1.1.0")
}
```

A `ScriptedTerminal` is an interactive terminal with cursor control and input, so klix prompts on it. It types its
script into the prompts, one element after the other, and shows what the tool drew as the lines of a screen:

```kotlin
val tool = cli("tool") {
    run {
        val name = ask("Project name", default = null)
        val template = select("Template", listOf("library", "service"), default = "library")
        success("Created $name from $template")
    }
}

test("asks for the name and the template") {
    val terminal = ScriptedTerminal("demo", Keys.ENTER, Keys.DOWN, Keys.ENTER)

    val exitCode = tool.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

    exitCode shouldBe CommandExitCodes.SUCCESS
    terminal.screen shouldBe listOf("✔ Project name · demo", "✔ Template · service", "✔ Created demo from service")
}
```

Text to type goes into the script as it is; `Keys` holds Enter, Backspace, Up, Down, Space, Ctrl+C and Ctrl+D. A
prompt takes elements until it is answered and leaves the rest to the next prompt. An element is one read of the
terminal, and the keys after the answer in the same element are dropped, as they are on a real terminal: give the keys
of every answer elements of their own, `"demo", Keys.ENTER, Keys.DOWN`, never `"demo" + Keys.ENTER + Keys.DOWN`. When
the script is used up, the input ends, so a prompt that still asks is cancelled and the command ends with exit code
130.

`screen` holds the visible lines, from the standard output and the standard error in the order they were written,
without styles, trailing spaces and trailing empty lines; it wraps at `columns`, 80 by default. `output` and
`errorOutput` hold the raw text with every control sequence, and `isCursorVisible` tells whether klix showed the cursor
again. `ScriptedTerminal(columns = 20, rows = 4, hasStyles = false)` tests a small terminal without styles. The
screen follows only the control sequences klix writes, and the terminal is meant for tests, never for production.

## Native access on the JVM

On the JVM klix reads raw input and the size of the terminal, and on Windows switches on the styles of the console,
through the foreign function API of the JDK, but only when the tool grants klix native access:

```bash
java --enable-native-access=com.davils.klix.core -p libs -m your.tool/your.tool.MainKt   # module path
java --enable-native-access=ALL-UNNAMED -cp 'libs/*' your.tool.MainKt                  # class path
```

An executable JAR started with `java -jar` can declare `Enable-Native-Access: ALL-UNNAMED` in its manifest instead.
`--illegal-native-access=allow` alone is no grant: klix asks the JVM whether its module has native access, and only a
grant sets that. Without the grant klix never calls native code, so the JVM never warns: the standard terminal has no
input (`Terminal.hasInput` is `false`), so klix does not prompt on it and prompts take their non-interactive answer;
it reports the default size of 80 x 24, and on Windows it shows no styles. Raw input on the JVM covers Linux on x86_64
and aarch64, macOS and Windows; on any other system the terminal reads no input and reports the default size.

On Kotlin/Native the standard terminal reads raw input and its size without a grant: through termios on Linux and
macOS and through the console API on Windows.

On Windows the JVM writes through `System.out` and `System.err`, which encode text in the code page of the console.
In a legacy code page, such as 437 or 850, the marks of prompts and the spinner (`✔ ✖ › ❯ ◉ ◯ … ↑ ↓` and the braille
frames of the spinner) print as `?`. A native binary for Windows writes UTF-16 to the console and shows them in every
code page.

## From Clikt to klix

klix has one form, the DSL; there is no class to extend.

| Clikt | klix |
|---|---|
| `class Tool : CliktCommand()` | `cli("tool") { run { … } }` |
| `subcommands(Init())` | `command("init") { … }` |
| `argument()`, `.optional()`, `.multiple()` | `argument`, `optionalArgument`, `arguments` |
| `option()`, `.required()`, `.default(x)`, `.defaultLazy { }` | `optional`, `required`, `defaulted`, `derived` |
| `.multiple()`, `.unique()`, `.split(",")`, `.pair()`, `.associate()` | `multiple`, `unique`, `split(",")`, `several(count = 2)`, `pairs` |
| `.flag("--no-x")`, `.counted()`, `.switch(…)` | `flag { negatable() }`, `counted`, `oneOf` |
| `.optionalValue(x)` | `impliedValue(x)` |
| `.int().restrictTo(1..9)`, `.choice(…)`, `.enum<E>()` | `Converters.int` with `inRange(1..9)`, `Converters.choice(…)`, `Converters.enum<E>()` |
| `.validate { }`, `.check { }` | `validate { }`, `check(problem) { }` |
| `.prompt()`, `hideInput`, `confirmationPrompt` | `prompt(question)`, `sensitive()`, `prompt(question, repeated)` |
| `OptionGroup`, `mutuallyExclusiveOptions`, `cooccurring()`, `groupChoice` | `group` with `inGroup`, `exclusive`, `together` or `requires`, `onlyWith` |
| `aliases()`, `allowMultipleSubcommands`, `invokeWithoutSubcommand` | `alias`, `chainsCommands`, `run` next to subcommands |
| `run()` of the parent | `before { }` |
| `treatUnknownOptionsAsArgs` | `takesUnknownOptions()` |
| `autoCompleteEnvvar`, `CompletionCandidates` | `completion()`, `suggests` |
| `valueSource`, `autoEnvvarPrefix`, `expandArgumentFiles` | `source`, `environmentPrefix`, `argumentFiles` |
| `localization` | `wording { }` |
| `.file(mustExist = true)`, `.path()`, `.inputStream()`, `.outputStream()` | `klix-files` |
| `CliktCommand.test(…)` | `ScriptedTerminal` of `klix-testing` |

These differences are deliberate:

- An option given twice is an error. Clikt takes the last one without a word.
- Names start with `-` or `--` only, and a number such as `-20` is no option of its own, because it would read as
  `-2 -0`.
- The help is plain text without Markdown, and klix starts no editor or other program.
- `Float` and unsigned numbers go through `Converters.custom`.

## Not in 1.1.0

klix hands out typed text, not key events: a tool that wants keys of its own decodes the text of
`Terminal.readingInput` itself. On WebAssembly the standard terminal is never interactive, so klix never prompts there.
On a Windows console, `readingInput` hands out the keys that type a character, such as letters, Enter, Backspace
and Ctrl+C, and the arrows Up and Down; every other key, such as Left, Right or Delete, is dropped.

## Security

klix assumes that the command line, the environment and every text a converter or an action throws may come from an
attacker. The command line is bounded by `Limits` before it is read, every text from input is escaped through
`SafeText` of Kore before it is written, a sensitive value appears only as `****`, and converters and actions run
contained, so the message of an unexpected exception is never written. A sensitive option given on the command line
draws a warning, because other users of the machine can see the arguments of a process. [SECURITY.md](SECURITY.md)
describes the scope, the known limitations and how to report a vulnerability.

A tool that runs with more rights than its caller should declare neither `argumentFiles` nor values that name files of
the caller's choice: both let the caller reach what only the tool may read.

## Building

```bash
./gradlew check
```

It needs JDK 25 and network access: besides compilation with warnings as errors, Detekt over main and test sources, the
tests on the JVM, under Node.js and on the native target of the host and coverage, it runs Trivy and the Kreate
assurance gate. [AGENTS.md](AGENTS.md) holds the rules every change follows and [CONTRIBUTING.md](CONTRIBUTING.md) how a
change gets in.

## License

Copyright 2026 Davils. Licensed under the [Apache License, Version 2.0](LICENSE).
