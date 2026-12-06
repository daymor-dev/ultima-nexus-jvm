/*
 * Copyright (C) 2025 daymor.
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
 * The credentials were not accepted.
 *
 * <p>
 * One refusal for every cause: an unknown username, a wrong password, a locked, disabled or unconfirmed account.
 * Any difference between them lets a caller learn who has an account.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TokenResponse> tokens = signIn.signIn(request); // may fail with SignInRefusedException
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class SignInRefusedException extends BaseException {

    /** The code a refusal is reported under. */
    public static final String CODE = "sign_in_refused";

    @Serial
    private static final long serialVersionUID = -4821965528131172007L;

    /** Creates the exception. */
    public SignInRefusedException() {

        super(CODE, "The username or the password is not correct.");
    }
}
