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

internal enum class ValueKind(
    val isArgument: Boolean = false,
    val isRequired: Boolean = false,
    val isRepeatable: Boolean = false,
    val isTakingValue: Boolean = true,
    val isPromptable: Boolean = true,
) {
    ARGUMENT(isArgument = true, isRequired = true),
    OPTIONAL_ARGUMENT(isArgument = true),
    ARGUMENTS(isArgument = true, isRepeatable = true, isPromptable = false),
    REQUIRED(isRequired = true),
    DEFAULTED,
    OPTIONAL,
    MULTIPLE(isRepeatable = true),
    FLAG(isRepeatable = true, isTakingValue = false),
    COUNTED(isRepeatable = true, isTakingValue = false, isPromptable = false),
    CHOSEN(isRepeatable = true, isTakingValue = false, isPromptable = false),
    PAIRS(isRepeatable = true, isPromptable = false),
    SEVERAL(isPromptable = false),
    DERIVED(isPromptable = false),
}
