# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major release.

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |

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
command line, the values of environment variables, and every text that a converter or an action of the tool throws.
The texts of a declaration, such as names and descriptions, come from the author of the tool; klix checks the names
and escapes the descriptions all the same.

The following are **in scope**:

- a command line that makes klix use memory or CPU beyond `Limits`, or throw out of `execute` instead of reporting a
  problem,
- untrusted text that reaches the standard output or the standard error unescaped, so it can forge lines or control a
  terminal,
- a value declared `sensitive()` that appears anywhere klix writes: in an error, as the reason of its converter, as a
  suggestion or as a default in the help,
- the message of an exception that an action throws, written by klix,
- a converter or an action whose exception escapes `execute`, other than the cancellation of the calling coroutine
  and the failures of the platform that Kore's `isolated` and `attempted` pass on,
- a value of one execution that another execution of the same `Cli` can read.

The following are **not** vulnerabilities in klix:

- a vulnerability in the JDK, Node.js, the Kotlin standard library, Kore or knot: report those to the respective
  project,
- what an action writes to its terminal itself; klix escapes only what it writes,
- a sensitive value given on the command line: other users of the machine can see the arguments of a process, so klix
  warns when the option also reads an environment variable, but it cannot hide the value,
- a `VirtualMachineError` or an `InterruptedException` that a converter or an action throws and that reaches the
  caller: as everywhere Kore's `isolated` and `attempted` contain foreign code, these are not contained.

## Known Limitations

- `Terminal.standard()` writes the text klix gives it as it is. On the JVM it is interactive when the process has a
  console that is a terminal, on Kotlin/Native when the standard input and the standard output are both terminals; on
  Wasm it is never interactive. It shows styles only on a terminal and never when `NO_COLOR` is set. Every text in a
  style is escaped first, so the input cannot write escape sequences of its own. Raw mode and prompts are not part of
  1.1.0.
- On the JVM, raw mode, the input and the size of the terminal, and on Windows cursor control, call the C library or
  `kernel32` through the foreign function API of the JDK, and only when the tool grants klix native access with
  `--enable-native-access=com.davils.klix.core` on the module path, `ALL-UNNAMED` on the class path or
  `Enable-Native-Access: ALL-UNNAMED` in the manifest of an executable JAR. On the class path that grant covers every
  other library of the tool as well. Without it klix calls no native code and reads no input.
- `Cli.main` on the JVM and on Kotlin/Native ends the process with `exitProcess`. While the command runs it installs a
  shutdown of knot that restores the terminal when an interrupt ends the process; a tool that calls `Cli.execute`
  itself handles its signals and the restoration of the terminal on its own.
- `@DavilsInternal` is a compile-time opt-in, not an access boundary. Kotlin `internal` is public in JVM bytecode:
  Java code and reflection reach internal declarations through their mangled names. On the module path the
  `module-info` exports only packages with public API; on the class path every class is reachable.

## Verifying a Release

Releases are published to `https://repo.davils.com/releases` and signed with the release key of Davils; its
fingerprint is published in this section with the first release, so a consumer can pin it as a `trusted-key` in its
own `gradle/verification-metadata.xml`. A release also carries a signed build provenance attestation made by the
GitHub Actions run that built it:

```bash
gh attestation verify klix-core-jvm-1.0.0.jar --repo davils-com/klix --signer-repo davils-com/kotlin-workflow
```

Snapshots in `https://repo.davils.com/snapshots` are neither signed nor attested and are not meant for production.
