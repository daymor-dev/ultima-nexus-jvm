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
 * Registration is closed by the application's {@link AccountPolicy}.
 *
 * <p>
 * Closed registration is configuration, the same for every caller, so it can be said plainly.
 * </p>
 *
 * {@snippet :
 *
 * throw new RegistrationClosedException();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class RegistrationClosedException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "registration_closed";

    @Serial
    private static final long serialVersionUID = 8218735460123377906L;

    /** Creates the exception. */
    public RegistrationClosedException() {

        super(CODE, "Registration is closed.");
    }
}
