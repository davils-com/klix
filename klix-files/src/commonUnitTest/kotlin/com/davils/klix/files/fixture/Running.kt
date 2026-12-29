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
package com.davils.klix.files.fixture

import com.davils.katalog.files.Disk
import com.davils.katalog.files.DiskBuilder
import com.davils.klix.core.cli
import com.davils.klix.core.declaration.CommandBuilder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal fun disk(dispatcher: CoroutineDispatcher = Dispatchers.Default, block: DiskBuilder.() -> Unit = {}): Disk =
    Disk(dispatcher, block)

internal suspend fun ran(vararg argv: String, declaration: CommandBuilder.() -> Unit): RecordingTerminal {
    val terminal = RecordingTerminal()
    val tool = cli("tool", declaration)
    tool.execute(argv = argv.asList(), environment = emptyMap(), terminal = terminal)
    return terminal
}

internal suspend fun problemOf(vararg argv: String, declaration: CommandBuilder.() -> Unit): String {
    val shown = ran(argv = argv, declaration = declaration).stderr
    return shown.substringBefore('\n')
}
