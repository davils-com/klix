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
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.internal.CLEAR_LINE
import com.davils.klix.core.internal.HIDE_CURSOR
import com.davils.klix.core.internal.SHOW_CURSOR
import com.davils.klix.core.internal.progressing
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

private const val LABEL: String = "Copying"
private const val TOTAL: Long = 10L
private const val BAR: Int = 30
private const val NARROW: Int = 20
private const val WORKERS: Int = 8
private const val STEPS: Int = 1_000
private const val CLEAR: String = "\u001B[K"

private fun parallel(dispatcher: CoroutineDispatcher = Dispatchers.Default): CoroutineDispatcher = dispatcher

private fun drawing(onWriteError: (String) -> Unit = {}): RecordingTerminal =
    RecordingTerminal(isInteractive = true, hasCursorControl = true, onWriteError = onWriteError)

class ProgressTest : FunSpec({
    context("a progress") {
        test("names the work once without a terminal") {
            val execution = executed(RecordingTerminal()) {
                run { progress(LABEL, total = TOTAL) { advance() } }
            }

            execution.stderr shouldBe "Copying\n"
        }

        test("draws a bar and clears it") {
            val terminal = drawing()

            progressing(terminal = terminal, label = LABEL, total = TOTAL, interval = 1.hours) { advance() }

            terminal.stderr shouldBe HIDE_CURSOR + "\r${"░".repeat(BAR)}   0 % Copying$CLEAR" + CLEAR_LINE + SHOW_CURSOR
        }

        test("follows the work") {
            val drawn = CompletableDeferred<Unit>()
            val terminal = drawing { text -> if ("50 %" in text) drawn.complete(Unit) }

            progressing(terminal = terminal, label = LABEL, total = TOTAL, interval = 1.milliseconds) {
                advance(by = 5L)
                drawn.await()
            }

            terminal.stderr shouldContain "${"█".repeat(BAR / 2)}${"░".repeat(BAR / 2)}  50 % Copying"
        }

        test("escapes its label and fits the terminal") {
            val terminal = RecordingTerminal(isInteractive = true, hasCursorControl = true, columns = NARROW)

            progressing(terminal = terminal, label = "a\u001B[2J" + "b".repeat(BAR), total = 1L, interval = 1.hours) {}

            terminal.stderr.contains("\u001B[2J") shouldBe false
            val drawn = terminal.stderr.substringAfter("\r")
            drawn.substringBefore(CLEAR).length shouldBe NARROW - 1
        }

        test("shows nothing to do as done, and refuses less than nothing") {
            val terminal = drawing()

            progressing(terminal = terminal, label = LABEL, total = 0L, interval = 1.hours) { delay(1.milliseconds) }

            terminal.stderr shouldContain "100 %"
            shouldThrow<IllegalArgumentException> {
                progressing(terminal = terminal, label = LABEL, total = -1L, interval = 1.hours) {}
            }
        }
    }

    context("what is done") {
        test("never goes beyond the total or back") {
            val scope = ProgressScope(TOTAL)

            scope.advance(by = Long.MAX_VALUE)
            scope.advance(by = Long.MAX_VALUE)

            scope.done shouldBe TOTAL
            shouldThrow<IllegalArgumentException> { scope.advance(by = -1L) }
        }

        test("counts what several coroutines do") {
            val scope = ProgressScope(total = Long.MAX_VALUE)

            withContext(parallel()) {
                repeat(WORKERS) { launch { repeat(STEPS) { scope.advance() } } }
            }

            scope.done shouldBe WORKERS.toLong() * STEPS
        }
    }
})
