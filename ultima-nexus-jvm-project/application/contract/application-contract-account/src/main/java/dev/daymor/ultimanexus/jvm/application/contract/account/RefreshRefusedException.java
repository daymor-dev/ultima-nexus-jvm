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
 * The refresh token was not accepted.
 *
 * <p>
 * One refusal for every cause: unknown, spent, revoked, expired, past its family's lifetime, or belonging to an
 * account that may no longer sign in.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TokenResponse> tokens = refresh.refresh(presented); // may fail with RefreshRefusedException
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class RefreshRefusedException extends BaseException {

    /** The code a refusal is reported under. */
    public static final String CODE = "refresh_refused";

    @Serial
    private static final long serialVersionUID = 6287112309582714401L;

    /** Creates the exception. */
    public RefreshRefusedException() {

        super(CODE, "The refresh token is not valid.");
    }
}
