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
 * The account deletion could not start because another deletion held the lock for longer than the bound.
 *
 * <p>
 * Deletions are serialized so that a guard sees the result of the deletion before it. Waiting for that lock is
 * bounded; a caller that is refused here changed nothing and may try again. The web layer answers it {@code 503}.
 * </p>
 *
 * {@snippet :
 *
 * throw new AccountDeletionBusyException(timeoutFromTheStore);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class AccountDeletionBusyException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "account_deletion_busy";

    @Serial
    private static final long serialVersionUID = 1893327150246639561L;

    /**
     * Creates the exception.
     *
     * @param cause the store's failure, kept for the log and never shown to a caller.
     */
    public AccountDeletionBusyException(final Throwable cause) {

        super(CODE, "The account could not be deleted right now. Try again later.", cause);
    }
}
