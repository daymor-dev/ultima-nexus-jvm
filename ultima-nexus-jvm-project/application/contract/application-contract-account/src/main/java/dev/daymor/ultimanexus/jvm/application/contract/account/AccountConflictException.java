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
 * The account cannot be created because its username or address belongs to another account.
 *
 * <p>
 * The message names neither the value nor which of the two clashed: an unauthenticated caller must not learn who is
 * registered.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Account> created = directory.create(newAccount); // may fail with AccountConflictException
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class AccountConflictException extends BaseException {

    /** The code a conflict is reported under. */
    public static final String CODE = "account_conflict";

    /** What a caller is told. */
    private static final String MESSAGE = "An account with these details already exists.";

    @Serial
    private static final long serialVersionUID = 4630110846592133271L;

    /** Creates the exception. */
    public AccountConflictException() {

        super(CODE, MESSAGE);
    }

    /**
     * Creates the exception, keeping what the store reported.
     *
     * @param cause the store's failure, kept for the log and never shown to a caller.
     */
    public AccountConflictException(final Throwable cause) {

        super(CODE, MESSAGE, cause);
    }
}
