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
package com.davils.klix.core.fixture

import com.davils.knot.shutdown.exit.ExitCode
import com.davils.knot.shutdown.process.ShutdownRuntime
import com.davils.knot.shutdown.process.UncaughtHandler
import kotlin.time.Duration

internal class RecordingRuntime : ShutdownRuntime {
    private val hooks: MutableList<() -> Unit> = mutableListOf()
    private var handler: UncaughtHandler? = null

    val hookCount: Int get() = hooks.size

    fun interrupt() {
        hooks.toList().forEach { hook -> hook() }
    }

    override fun addHook(name: String, action: () -> Unit): AutoCloseable {
        hooks += action
        return AutoCloseable { hooks -= action }
    }

    override fun uncaughtHandler(): UncaughtHandler? = handler

    override fun installUncaughtHandler(handler: UncaughtHandler?) {
        this.handler = handler
    }

    override fun reportUncaught(origin: String, cause: Throwable): Unit = throw cause

    override fun schedule(name: String, after: Duration, action: () -> Unit): AutoCloseable = AutoCloseable {}

    override fun exit(code: ExitCode): Nothing = throw Exited(code.value)

    override fun halt(code: ExitCode): Nothing = throw Exited(code.value)
}
