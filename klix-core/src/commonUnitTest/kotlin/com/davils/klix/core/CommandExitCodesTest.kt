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

import com.davils.knot.shutdown.exit.ExitCode
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val USAGE_CODE: Int = 2
private const val CANCELLED_CODE: Int = 130

class CommandExitCodesTest : FunSpec({
    context("the codes shells expect") {
        test("usage is 2 and cancelled is 130") {
            CommandExitCodes.USAGE.value shouldBe USAGE_CODE
            CommandExitCodes.CANCELLED.value shouldBe CANCELLED_CODE
        }
    }

    context("the codes of knot") {
        test("success, failure and software are the same codes") {
            CommandExitCodes.SUCCESS shouldBe ExitCode.SUCCESS
            CommandExitCodes.FAILURE shouldBe ExitCode.FAILURE
            CommandExitCodes.SOFTWARE shouldBe ExitCode.SOFTWARE
        }
    }
})
