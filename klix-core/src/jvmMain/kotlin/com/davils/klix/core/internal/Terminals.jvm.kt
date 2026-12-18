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

private const val KERNEL32: String = "kernel32"

private val linuxArchitectures: Set<String> = setOf("amd64", "x86_64", "aarch64")

internal actual fun standardDevice(): TerminalDevice = deviceOf(
    isInteractive = System.console()?.isTerminal() == true,
    environment = processEnvironment(),
) {
    consoleOf(
        osName = System.getProperty("os.name"),
        osArch = System.getProperty("os.arch"),
        isNativeAccessEnabled = isNativeAccessEnabled(),
        functionsOf = ::systemFunctions,
    )
}

internal fun isNativeAccessEnabled(): Boolean {
    val module = Console::class.java.module
    return module.isNativeAccessEnabled
}

internal fun deviceOf(
    isInteractive: Boolean,
    environment: Map<String, String>,
    console: () -> Console,
): TerminalDevice = object : TerminalDevice {
    private val backend: Lazy<Console> = lazy(console)

    override val isInteractive: Boolean = isInteractive

    override val hasCursorControl: Boolean by lazy {
        isInteractive && cursorControlAllowed(environment) && backend.value.enableVirtualTerminal()
    }

    override val hasStyles: Boolean by lazy { hasCursorControl && stylesAllowed(environment) }

    override val hasInput: Boolean by lazy { isInteractive && backend.value.hasInput }

    override fun write(text: String) {
        System.out.print(text)
        System.out.flush()
    }

    override fun writeError(text: String) {
        System.err.print(text)
        System.err.flush()
    }

    override fun enterRawMode(): Boolean = backend.value.enterRawMode()

    override fun leaveRawMode() {
        if (backend.isInitialized()) backend.value.leaveRawMode()
    }

    override fun read(timeout: Duration): String? = backend.value.read(timeout)

    override fun windowSize(): WindowSize? = backend.value.windowSize()
}

internal fun consoleOf(
    osName: String?,
    osArch: String?,
    isNativeAccessEnabled: Boolean,
    functionsOf: (library: String?) -> ForeignFunctions,
): Console {
    val name = osName.orEmpty()
    val isWindows = name.startsWith("Windows")
    if (!isNativeAccessEnabled) return RefusingConsole(isVirtualTerminal = !isWindows)
    return nativeConsoleOf(isWindows = isWindows, osName = name, osArch = osArch, functionsOf = functionsOf)
}

private fun nativeConsoleOf(
    isWindows: Boolean,
    osName: String,
    osArch: String?,
    functionsOf: (library: String?) -> ForeignFunctions,
): Console {
    if (isWindows) return standardWindowsConsole(functionsOf(KERNEL32))
    val layout = termiosLayoutOf(osName = osName, osArch = osArch)
    return layout?.let { known -> PosixConsole(functions = functionsOf(null), layout = known) }
        ?: RefusingConsole(isVirtualTerminal = true)
}

private fun termiosLayoutOf(osName: String, osArch: String?): TermiosLayout? {
    if (osName.startsWith("Mac")) return TermiosLayout.MACOS
    return TermiosLayout.LINUX.takeIf { osName == "Linux" && osArch in linuxArchitectures }
}
