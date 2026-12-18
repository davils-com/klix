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
import com.davils.knot.shutdown.Shutdown
import com.davils.knot.shutdown.ShutdownRegistration

private const val RESTORATION_TASK: String = "klix-terminal"

internal fun Shutdown.restoring(terminal: Terminal): ShutdownRegistration = register {
    announce {
        task(RESTORATION_TASK) {
            action {
                (terminal as? StandardTerminal)?.restore()
                if (terminal.hasCursorControl) terminal.writeError(RESET + SHOW_CURSOR)
            }
        }
    }
}
