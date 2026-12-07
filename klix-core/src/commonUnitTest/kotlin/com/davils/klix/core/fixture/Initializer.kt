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

import com.davils.klix.core.Cli
import com.davils.klix.core.cli
import com.davils.kore.core.arguments.conversion.Converters

internal const val PROGRAM: String = "davils"
internal const val INIT: String = "init"
internal const val TEMPLATE: String = "--template"
internal const val FEATURE: String = "--feature"
internal const val TOKEN: String = "--token"
internal const val YES: String = "--yes"
internal const val TOKEN_VARIABLE: String = "DAVILS_TOKEN"
internal const val LIBRARY: String = "library"
internal const val SERVICE: String = "service"

internal fun initializer(record: (InitValues) -> Unit = {}): Cli = cli(PROGRAM) {
    description = "Creates new Davils projects"
    version = "1.0.0"
    command(INIT) {
        description = "Creates a new project"
        val name by argument("name") { describedAs("Directory of the new project") }
        val template by defaulted(TEMPLATE, "-t", default = LIBRARY, type = Converters.choice(LIBRARY, SERVICE)) {
            describedAs("Template of the project")
        }
        val features by multiple(FEATURE) { describedAs("Feature to enable") }
        val token by optional(TOKEN) {
            describedAs("Access token")
            sensitive()
            fromEnvironment(TOKEN_VARIABLE)
        }
        val isYes by flag(YES, "-y") { describedAs("Accept every default") }
        run {
            record(InitValues(name = name, template = template, features = features, token = token, isYes = isYes))
        }
    }
}
