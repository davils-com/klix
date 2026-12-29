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

internal sealed interface OptionRule {
    val names: List<String>

    class Exclusive(override val names: List<String>, val isRequired: Boolean) : OptionRule

    class Needing(val option: String, override val names: List<String>) : OptionRule

    class Together(override val names: List<String>) : OptionRule

    class OnlyWith(val option: String, val value: Any, override val names: List<String>) : OptionRule
}
