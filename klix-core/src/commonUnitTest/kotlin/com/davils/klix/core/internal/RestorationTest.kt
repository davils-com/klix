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
package com.davils.klix.core.internal

import com.davils.klix.core.Terminal
import com.davils.klix.core.fixture.FakeDevice
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.knot.shutdown.shutdown
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private const val RESTORED: String = "\u001B[0m\u001B[?25h"

private suspend fun restoredOn(terminal: Terminal): String {
    val scope = CoroutineScope(SupervisorJob())
    try {
        val shutdown = shutdown(scope)
        shutdown.restoring(terminal)
        shutdown.initiate()
    } finally {
        scope.cancel()
    }
    return (terminal as? RecordingTerminal)?.stderr.orEmpty()
}

class RestorationTest : FunSpec({
    context("restoring") {
        test("resets the style and shows the cursor") {
            restoredOn(RecordingTerminal(hasStyles = true)) shouldBe RESTORED
        }

        test("restores a terminal with cursor control but no colour") {
            val terminal = RecordingTerminal(hasStyles = false, hasCursorControl = true)

            restoredOn(terminal) shouldBe RESTORED
        }

        test("leaves raw mode before showing the cursor") {
            val device = FakeDevice()
            device.enterRawMode()

            restoredOn(StandardTerminal(device))

            device.calls.last() shouldBe "leaveRawMode"
            device.stderr shouldBe RESTORED
        }

        test("writes nothing to a terminal without styles") {
            restoredOn(RecordingTerminal()) shouldBe ""
        }
    }
})
