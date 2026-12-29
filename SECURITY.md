# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major release.

| Version | Supported |
|---------|-----------|
| 1.1.x   | Yes       |
| 1.0.x   | No        |

## Reporting a Vulnerability

**Do not open a public issue for a security problem.**

Report it privately through GitHub's
[private vulnerability reporting](https://github.com/davils-com/klix/security/advisories/new),
or by email to development@davils.com.

Please include:

- the affected klix version and target (JVM, or Wasm in which runtime),
- a description of the impact: what an attacker gains,
- the steps to reproduce it, ideally as a minimal Kotlin snippet or test,
- any mitigation you are already aware of.

We acknowledge a report within three working days and agree on a disclosure date with you.

## Scope

klix is a library: it runs with the privileges of the tool that uses it. It treats as untrusted the arguments of the
command line, the values of environment variables, what a `ValueSource` or an argument file gives, what is typed at a
prompt, the candidates of a completion, and every text that a converter or an action of the tool throws.
The texts of a declaration, such as names and descriptions, come from the author of the tool; klix checks the names
and escapes the descriptions all the same.

The following are **in scope**:

- a command line that makes klix use memory or CPU beyond `Limits`, or throw out of `execute` instead of reporting a
  problem,
- untrusted text that reaches the standard output or the standard error unescaped, so it can forge lines or control a
  terminal,
- a value declared `sensitive()` that appears anywhere klix writes: in an error, as the reason of its converter or its
  rules, as a suggestion, as a default in the help or as a candidate of a completion,
- a completion script, or a candidate it offers, that makes a shell run something other than the tool itself,
- an argument file that makes klix read another one, or use memory beyond `Limits.MAX_ARGUMENT_FILE_LENGTH`,
- a secret typed into `RunScope.secret` or into the question of a sensitive value that klix writes in any form: its
  characters, its length or its default, while it is typed, in the line that sums up the answer or in an error,
- a terminal that klix leaves in raw mode or with a hidden cursor after `Cli.main` ends, whether the command ends on
  its own, by Ctrl+C or the end of the input inside a prompt, or by an interrupt or a termination signal,
- the message of an exception that an action throws, written by klix,
- a converter or an action whose exception escapes `execute`, other than the cancellation of the calling coroutine
  and the failures of the platform that Kore's `isolated` and `attempted` pass on,
- a value of one execution that another execution of the same `Cli` can read.

The following are **not** vulnerabilities in klix:

- a vulnerability in the JDK, Node.js, the Kotlin standard library, Kore or knot: report those to the respective
  project,
- what an action writes to its terminal itself, or through `OutputFile` of `klix-files`; klix escapes only what it
  writes,
- a file that another process replaces between `mustExist`, `mustBeReadable` or `mustBeWritable` and its use: these
  checks are early, friendly errors and no protection,
- an argument file or a path that the tool may read and its caller may not, when the tool runs with more rights than
  its caller; such a tool must not declare them,
- a sensitive value given on the command line: other users of the machine can see the arguments of a process, so klix
  warns when the option also reads an environment variable, but it cannot hide the value,
- a `VirtualMachineError` or an `InterruptedException` that a converter or an action throws and that reaches the
  caller: as everywhere Kore's `isolated` and `attempted` contain foreign code, these are not contained,
- a terminal left in raw mode by a process killed with `SIGKILL`, which runs no code before it ends; `stty sane`
  repairs the terminal on Linux and macOS,
- a secret that stays in the memory of the process: klix returns it as a `String`, which it cannot wipe.

## Known Limitations

- Argument files are off until a tool declares them. An error can quote a word of such a file, as it quotes a word of
  the command line. They are not nested, and all files of a call share one limit.
- Pressing Tab runs the tool with `__complete`: it reads the command line up to the cursor and runs the `suggests { }`
  blocks of the tool, but no action, no source of values and no prompt. The answer holds only candidates that are safe
  to show, and the scripts quote each one, so a file or a branch with a hostile name is never run. The script of Bash
  leaves out a candidate it cannot put into an open quotation.
- klix hides a word it cannot place when it may be a secret: the one after an unknown option, which may be a mistyped
  one, and the one after a sensitive option, as in `--password my secret`. An error then shows `****`.
- Reading an argument file waits for its end, so a terminal or a pipe that nobody writes to keeps the tool waiting.
- What an `information` option writes keeps its line breaks, and so do an epilog and the text of a group; everything
  else in them is escaped.
- `Terminal.standard()` writes the text klix gives it as it is. On the JVM it is interactive when the process has a
  console that is a terminal, on Kotlin/Native when the standard input and the standard output are both terminals; on
  Wasm it is never interactive. It shows styles only on a terminal and never when `NO_COLOR` is set. Every text in a
  style is escaped first, so the input cannot write escape sequences of its own.
- klix prompts only when the terminal is interactive, has cursor control and reads input, and no flag declared with
  `skipsPrompts()` is `true`; otherwise a prompt takes its non-interactive answer without reading anything. A prompt
  switches the terminal to raw mode, where nothing is echoed and Ctrl+C is a key, and leaves it however the prompt
  ends. Every text a prompt shows, the answers included, is escaped, and a secret is never echoed: neither its
  characters nor its length appear while it is typed, and the line that sums up the answer shows `****`. Typed input
  is capped at `Limits.MAX_ARGUMENT_LENGTH` characters.
- On the JVM, raw mode, the input and the size of the terminal, and on Windows cursor control, call the C library or
  `kernel32` through the foreign function API of the JDK, and only when the tool grants klix native access with
  `--enable-native-access=com.davils.klix.core` on the module path, `ALL-UNNAMED` on the class path or
  `Enable-Native-Access: ALL-UNNAMED` in the manifest of an executable JAR. On the class path that grant covers every
  other library of the tool as well; on the module path it covers klix alone. `--illegal-native-access=allow` is no
  grant. Without one klix calls no native code, reads no input and never prompts. The layout of termios is known for
  Linux on x86_64 and aarch64 and for macOS; on any other system klix calls no native code either.
- `Cli.main` on the JVM and on Kotlin/Native ends the process with `exitProcess`. While the command runs it installs a
  shutdown of knot that restores the terminal when an interrupt or a termination signal ends the process: it leaves
  raw mode, resets the style and shows the cursor. A tool that calls `Cli.execute` itself handles its signals and the
  restoration of the terminal on its own; raw mode still ends with each prompt that ends inside `execute`.
- `@DavilsInternal` is a compile-time opt-in, not an access boundary. Kotlin `internal` is public in JVM bytecode:
  Java code and reflection reach internal declarations through their mangled names. On the module path the
  `module-info` exports only packages with public API; on the class path every class is reachable.

## Verifying a Release

Releases are published to `https://repo.davils.com/releases` and signed with the release key of Davils,
`36F578E8AD2D4391E0FA6C18154C625FAD370063`, which a consumer can pin as a `trusted-key` in its own
`gradle/verification-metadata.xml`. A release also carries a signed build provenance attestation made by the
GitHub Actions run that built it:

```bash
gh attestation verify klix-core-jvm-1.1.0.jar --repo davils-com/klix --signer-repo davils-com/kotlin-workflow
```

Snapshots in `https://repo.davils.com/snapshots` are neither signed nor attested and are not meant for production.
