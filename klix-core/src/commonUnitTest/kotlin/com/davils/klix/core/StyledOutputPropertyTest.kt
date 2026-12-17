/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.davils.klix.core

import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.choice
import io.kotest.property.arbitrary.constant
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private val ownSequences: Regex = Regex("""\u001B\[[0-9;?]*[A-Za-z]|\r""")

private val hostileTexts: Arb<String> = Arb.choice(
    Arb.string(),
    Arb.constant(HostileFragments.CLEAR_SCREEN),
    Arb.constant(HostileFragments.CLIPBOARD_WRITE),
    Arb.constant(HostileFragments.FORGED_LOG_LINE),
    Arb.constant(HostileFragments.RIGHT_TO_LEFT_OVERRIDE),
    Arb.constant(HostileFragments.LONE_HIGH_SURROGATE),
)

private suspend fun shownBy(text: String, terminal: RecordingTerminal): String {
    val program = cli("tool") {
        run {
            success(text)
            warning(text)
            terminal.writeln(styled(text, Style.BOLD, Style.RED))
            spinner(text) { terminal.write("") }
        }
    }
    program.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)
    return (terminal.stdout + terminal.stderr).replace(ownSequences, "")
}

class StyledOutputPropertyTest : FunSpec({
    test("success, warning, styled and the spinner never show a hostile text raw on a plain terminal") {
        checkAll(hostileTexts) { text ->
            val shown = shownBy(text = text, terminal = RecordingTerminal())

            shown.lines().all { line -> isSafeToShow(line) } shouldBe true
        }
    }

    test("success, warning, styled and the spinner never show a hostile text raw on a terminal with styles") {
        checkAll(hostileTexts) { text ->
            val shown = shownBy(text = text, terminal = RecordingTerminal(isInteractive = true, hasStyles = true))

            shown.lines().all { line -> isSafeToShow(line) } shouldBe true
        }
    }
})
