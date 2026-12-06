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
 * The journey needs a confirmed email address and the account has none.
 *
 * <p>
 * An account created by a federated sign-in whose provider gave no verified address is emailless. Every journey that
 * depends on mail refuses it with this exception until the owner adds and confirms an address. An adapter answers
 * {@code 409}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> sent = passwordChanges.requestCode(accountId, locale); // may fail with this exception
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class EmailRequiredException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "email_required";

    @Serial
    private static final long serialVersionUID = 4620418551302671984L;

    /** Creates the exception. */
    public EmailRequiredException() {

        super(CODE, "This account has no email address: add and confirm one first.");
    }
}
