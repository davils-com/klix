# kore 3.3.0: ChoiceConverter Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a caller ask a choice converter of kore which values it accepts, so klix can offer them in `select` prompts and suggestions.

**Architecture:** A new public interface `ChoiceConverter<T> : Converter<T>` with `choices: List<String>`. The converters returned by `Converters.choice` and `Converters.enum` implement it; their declared return types stay `Converter<…>`, so the binary API only grows. klix is registered in kore's `@DavilsInternal` usage table.

**Tech Stack:** Kotlin 2.4 Multiplatform (`jvm`, `wasmJs`), Kreate 5.7.1, Kotest `FunSpec`.

**Spec:** `/Users/lucas/Development/klix/docs/superpowers/specs/2026-12-07-klix-design.md` (section "kore prerequisites")

## Global Constraints

- Repository: `/Users/lucas/Development/kore`, branch `feature/choice-converter` created from `origin/develop` (at `2729fff` when this plan was written).
- **Never push, never tag, never release.** Commits stay local until the owner says otherwise.
- Every rule of kore's `AGENTS.md` applies: license header, no comments, no `else`, KDoc with `@since 3.3.0` on new public API, explicit API, one top-level type per file, immutable public collections, Kotest `FunSpec` only.
- Commit messages follow kore's history: `feat(core): …`, `docs: …`.
- `./gradlew check` must be green before the last commit (it needs the network).

## Review Focus

1. **A cast must not change the choices.** `(converter.choices as MutableList).add(…)` must throw: pinned in Task 1, test "choices cannot be changed through a cast".
2. **`Converters.custom` around a choice converter is not a `ChoiceConverter`.** Callers must not get a stale list: pinned in Task 1 and stated in the KDoc of `ChoiceConverter`.
3. **Default checking of `choice` must keep working.** `ValueReading` reads `isCheckingDefaults` through `as? NamedConverter`; the new class must still be a `NamedConverter`: pinned by the existing fixtures `InsideTheChoice` and `OutsideTheChoice`, which must stay green.

---

### Task 1: `ChoiceConverter`

**Files:**
- Create: `kore-core/src/commonMain/kotlin/com/davils/kore/core/arguments/conversion/ChoiceConverter.kt`
- Create: `kore-core/src/commonMain/kotlin/com/davils/kore/core/arguments/conversion/NamedChoiceConverter.kt`
- Modify: `kore-core/src/commonMain/kotlin/com/davils/kore/core/arguments/conversion/NamedConverter.kt` (make it `internal open class`)
- Modify: `kore-core/src/commonMain/kotlin/com/davils/kore/core/arguments/conversion/AsciiChoices.kt` (expose `val names: List<String>`, declared order, built with `immutableList`)
- Modify: `kore-core/src/commonMain/kotlin/com/davils/kore/core/arguments/conversion/Converters.kt:178-218` (`choice` and `enumConverter` return a `NamedChoiceConverter`; KDoc of both says the result is a `ChoiceConverter`)
- Test: `kore-core/src/commonUnitTest/kotlin/com/davils/kore/core/arguments/conversion/ChoiceConverterTest.kt`

**Interfaces:**
- Produces (public, `@since 3.3.0`):
  ```kotlin
  public interface ChoiceConverter<out T> : Converter<T> {
      public val choices: List<String>
  }
  ```
  KDoc: the values as declared, in declaration order, as a list no caller can change; a converter wrapped by `Converters.custom` is no longer a `ChoiceConverter`.
- Produces (internal): `internal class NamedChoiceConverter<out T : Any>(typeName: String, isCheckingDefaults: Boolean, choices: AsciiChoices<T>) : NamedConverter<T>(…), ChoiceConverter<T>`

- [ ] **Step 1: Create the branch**

Run: `cd /Users/lucas/Development/kore && git fetch origin && git switch -c feature/choice-converter origin/develop`
Expected: `Switched to a new branch 'feature/choice-converter'`

- [ ] **Step 2: Write the failing tests**

One `context` per behaviour; use the existing enum fixture of `conversion/fixture` (e.g. `Colour`) or a new enum next to the test.

```kotlin
class ChoiceConverterTest : FunSpec({
    context("choice") {
        test("lists the allowed values in the order they were declared") {
            val converter = Converters.choice("library", "service", "app")
            converter.shouldBeInstanceOf<ChoiceConverter<String>>().choices shouldBe listOf("library", "service", "app")
        }
        test("still reads a value regardless of the case of its ASCII letters") {
            Converters.choice("library").convert("LIBRARY") shouldBe "library"
        }
    }
    context("enum") {
        test("lists the names of the constants in declaration order") {
            val converter = Converters.enum<Colour>()
            converter.shouldBeInstanceOf<ChoiceConverter<Colour>>().choices shouldBe Colour.entries.map { it.name }
        }
    }
    context("choices") {
        test("cannot be changed through a cast") {
            val choices = (Converters.choice("a", "b") as ChoiceConverter<String>).choices
            shouldThrow<UnsupportedOperationException> { (choices as MutableList<String>).add("c") }
        }
    }
    context("custom") {
        test("is not a choice converter even when it wraps one") {
            Converters.custom("template", Converters.choice("a")).shouldNotBeInstanceOf<ChoiceConverter<*>>()
        }
    }
})
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `./gradlew :kore-core:jvmUnitTest --tests '*ChoiceConverterTest*'` (use the test task name Kreate creates for `commonUnitTest` on the JVM; `./gradlew :kore-core:tasks --all | grep -i unittest` lists it)
Expected: compilation FAILS with `Unresolved reference 'ChoiceConverter'`

- [ ] **Step 4: Implement `ChoiceConverter`, `NamedChoiceConverter`, `AsciiChoices.names` and the two factory changes**

`Converters.choice` keeps `typeName = "choice"` and `isCheckingDefaults = true`; `enumConverter` keeps its type name and `isCheckingDefaults = false`.

- [ ] **Step 5: Run the converter tests and the existing choice fixtures**

Run: the task found in Step 3, then `./gradlew :kore-core:check`
Expected: PASS, including `InsideTheChoice` / `OutsideTheChoice` tests

- [ ] **Step 6: Record the API**

Run: `./gradlew kreateApiDump`
Expected: `kore-core/api/kore-core.api` and `kore-core.klib.api` gain `ChoiceConverter` and nothing else changes (`git diff --stat kore-core/api`)

- [ ] **Step 7: Commit**

```bash
git add kore-core/src kore-core/api
git commit -m "feat(core): let choice and enum converters list their choices"
```

### Task 2: Release notes, version and klix's usage row

**Files:**
- Modify: `gradle.properties` (`version=3.3.0`)
- Modify: `CHANGELOG.md` (new `## 3.3.0` section above `## 3.2.0`, in the heading form `kreateChangelogCheck` accepts, with an `### Added` entry in kore's style: bold first sentence, then what it means for a caller, naming that `Converters.custom` drops it)
- Modify: `AGENTS.md` (usage table under "The table stays current": new row)

```markdown
| klix 1.0.0 | `kore-core` 3.3.0 | `SafeText.text`, `SafeText.quoted`, `SafeText.REDACTED`, `immutableList` | `SafeTextTest`, `ImmutablesTest` |
```

- [ ] **Step 1: Apply the three changes**

- [ ] **Step 2: Run the whole check**

Run: `./gradlew check`
Expected: `BUILD SUCCESSFUL` (API semver check accepts a minor version for an added declaration; changelog check accepts the section)

- [ ] **Step 3: Commit**

```bash
git add gradle.properties CHANGELOG.md AGENTS.md
git commit -m "docs: prepare 3.3.0 and register the internal API klix uses"
```

- [ ] **Step 4: Publish locally for klix, never remotely**

Run: `cd /Users/lucas/Development/kore && ./gradlew kreateLocalPublish`
Expected: kore `3.3.0-local-SNAPSHOT` (or the local version Kreate reports) is available to sibling builds. Report the branch, the two commit hashes and the local version to the owner; do not push.
