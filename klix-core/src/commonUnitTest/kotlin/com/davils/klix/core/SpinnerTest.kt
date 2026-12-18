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
import com.davils.klix.core.internal.CLEAR_LINE
import com.davils.klix.core.internal.HIDE_CURSOR
import com.davils.klix.core.internal.SHOW_CURSOR
import com.davils.klix.core.internal.SPINNER_FRAMES
import com.davils.klix.core.internal.spinning
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

private const val LABEL: String = "Generating"
private const val ANSWER: Int = 42
private const val TURNS: Int = 3
private const val DISK_FULL: String = "disk full"
private val ENDED: String = CLEAR_LINE + SHOW_CURSOR

private fun frame(index: Int): String = "\r\u001B[36m${SPINNER_FRAMES[index]}\u001B[0m $LABEL\u001B[K"

private fun styledTerminal(onWriteError: (String) -> Unit = {}): RecordingTerminal =
    RecordingTerminal(isInteractive = true, hasStyles = true, onWriteError = onWriteError)

class SpinnerTest : FunSpec({
    context("spinning") {
        test("names the work once without a terminal") {
            val terminal = RecordingTerminal()

            val result = spinning(terminal = terminal, label = LABEL, interval = 1.hours) { ANSWER }

            result shouldBe ANSWER
            terminal.stderr shouldBe "Generating\n"
            terminal.stdout shouldBe ""
        }

        test("names the work once on an interactive terminal without styles") {
            val terminal = RecordingTerminal(isInteractive = true)

            spinning(terminal = terminal, label = LABEL, interval = 1.hours) { ANSWER }

            terminal.stderr shouldBe "Generating\n"
        }

        test("turns without colour under NO_COLOR") {
            val terminal = RecordingTerminal(isInteractive = true, hasStyles = false, hasCursorControl = true)

            spinning(terminal = terminal, label = LABEL, interval = 1.hours) { ANSWER }

            terminal.stderr shouldBe HIDE_CURSOR + "\r⠋ Generating\u001B[K" + ENDED
        }

        test("draws a frame and clears it") {
            val terminal = styledTerminal()

            spinning(terminal = terminal, label = LABEL, interval = 1.hours) { ANSWER } shouldBe ANSWER

            terminal.stderr shouldBe HIDE_CURSOR + frame(0) + ENDED
        }

        test("turns while the work suspends") {
            val turned = CompletableDeferred<Unit>()
            val frames = mutableListOf<String>()
            val terminal = styledTerminal { text ->
                if (text.startsWith("\r\u001B[36m")) frames += text
                if (frames.size == TURNS) turned.complete(Unit)
            }

            spinning(terminal = terminal, label = LABEL, interval = 1.milliseconds) { turned.await() }

            terminal.stderr.startsWith(HIDE_CURSOR + frame(0) + frame(1) + frame(2)) shouldBe true
            terminal.stderr.endsWith(ENDED) shouldBe true
        }

        test("shows the cursor when the work fails") {
            val terminal = styledTerminal()

            shouldThrow<IllegalStateException> {
                spinning(terminal = terminal, label = LABEL, interval = 1.hours) { error(DISK_FULL) }
            }

            terminal.stderr.endsWith(ENDED) shouldBe true
        }

        test("shows the cursor when cancelled") {
            val terminal = styledTerminal()

            val job = launch(start = CoroutineStart.UNDISPATCHED) {
                spinning(terminal = terminal, label = LABEL, interval = 1.hours) { awaitCancellation() }
            }
            job.cancelAndJoin()

            terminal.stderr.endsWith(ENDED) shouldBe true
        }

        test("escapes the label") {
            val terminal = RecordingTerminal()

            spinning(terminal = terminal, label = "a\u001B[2Jb", interval = 1.hours) { ANSWER }

            terminal.stderr.contains('\u001B') shouldBe false
        }
    }

    context("spinner") {
        test("ends the command when the work fails") {
            val terminal = RecordingTerminal()
            val program = cli("tool") { run { spinner("x") { fail(DISK_FULL) } } }

            val exitCode = program.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            exitCode shouldBe CommandExitCodes.FAILURE
            terminal.stderr shouldBe "x\nerror: disk full\n"
        }
    }
})
