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
 * The provider cannot be removed because the account would be left with no way to sign in.
 *
 * <p>
 * An account keeps a sign-in method: a password, or a link to another provider. An adapter answers {@code 409}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> removed = links.remove(accountId, claims, "google"); // may fail with this exception
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class LastSignInMethodException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "last_sign_in_method";

    @Serial
    private static final long serialVersionUID = 7114826153509864253L;

    /** Creates the exception. */
    public LastSignInMethodException() {

        super(CODE, "This is the only way to sign in to the account: set a password or link another provider first.");
    }
}
