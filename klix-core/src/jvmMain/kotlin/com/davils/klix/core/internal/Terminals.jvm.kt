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

import com.davils.kore.core.processEnvironment
import kotlin.time.Duration

private const val END_OF_INPUT: String = "\u0004"

internal actual fun standardDevice(): TerminalDevice = object : TerminalDevice {
    override val isInteractive: Boolean = System.console()?.isTerminal() == true

    private val osName: String? = System.getProperty("os.name")

    override val hasCursorControl: Boolean = hasCursorControl(
        isInteractive = isInteractive,
        osName = osName,
        environment = processEnvironment(),
    )

    override val hasStyles: Boolean = hasStyles(
        isInteractive = isInteractive,
        osName = osName,
        environment = processEnvironment(),
    )

    override fun write(text: String) {
        System.out.print(text)
        System.out.flush()
    }

    override fun writeError(text: String) {
        System.err.print(text)
        System.err.flush()
    }

    override fun enterRawMode(): Boolean = false

    override fun leaveRawMode() = Unit

    override fun read(timeout: Duration): String = END_OF_INPUT

    override fun windowSize(): WindowSize? = null
}

internal fun hasCursorControl(isInteractive: Boolean, osName: String?, environment: Map<String, String>): Boolean {
    val isWindows = osName.orEmpty().startsWith("Windows")
    return isInteractive && !isWindows && cursorControlAllowed(environment)
}

internal fun hasStyles(isInteractive: Boolean, osName: String?, environment: Map<String, String>): Boolean =
    hasCursorControl(isInteractive, osName, environment) && stylesAllowed(environment)
