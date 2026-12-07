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

private const val USAGE_CODE: Int = 2
private const val CANCELLED_CODE: Int = 130

/**
 * The exit codes with which [Cli.execute] ends a command.
 *
 * Success, failure and an unexpected failure of the software are the codes of knot's [ExitCode], so a program that
 * also ends through a coordinated shutdown of knot reports the same codes. Usage and cancellation are the codes that
 * shells and scripts expect: 2 for a command line that could not be read, as `getopt` and most tools use it, and 130
 * for a command the user cancelled with Ctrl+C, which is 128 plus the number of `SIGINT`.
 *
 * @since 1.0.0
 */
public object CommandExitCodes {
    /**
     * The command did what it was asked: 0.
     *
     * @since 1.0.0
     */
    public val SUCCESS: ExitCode = ExitCode.SUCCESS

    /**
     * The command failed in a way its action reported: 1.
     *
     * @since 1.0.0
     */
    public val FAILURE: ExitCode = ExitCode.FAILURE

    /**
     * The command line could not be read, such as an unknown option, a missing argument or an invalid value: 2.
     *
     * @since 1.0.0
     */
    public val USAGE: ExitCode = ExitCode(USAGE_CODE)

    /**
     * The action of the command failed unexpectedly, with an exception it did not report itself: the code of
     * [ExitCode.SOFTWARE].
     *
     * @since 1.0.0
     */
    public val SOFTWARE: ExitCode = ExitCode.SOFTWARE

    /**
     * The user cancelled the command: 130.
     *
     * @since 1.0.0
     */
    public val CANCELLED: ExitCode = ExitCode(CANCELLED_CODE)
}
