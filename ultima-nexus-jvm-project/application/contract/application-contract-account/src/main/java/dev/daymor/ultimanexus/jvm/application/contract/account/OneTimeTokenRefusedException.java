/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.io.Serial;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * A one-time code was refused.
 *
 * <p>
 * One refusal for every cause (unknown, expired, already used, issued for another purpose, issued for another
 * account): the caller is not told which, so a guess learns nothing.
 * </p>
 *
 * {@snippet :
 *
 * throw new OneTimeTokenRefusedException();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class OneTimeTokenRefusedException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "one_time_token_refused";

    @Serial
    private static final long serialVersionUID = -6731640098221436618L;

    /** Creates the exception. */
    public OneTimeTokenRefusedException() {

        super(CODE, "The code is not valid.");
    }
}
