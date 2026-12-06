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
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * The application refused to delete an account, for a reason of its own such as "this is the last administrator".
 *
 * <p>
 * An {@link AccountDeletionListener#beforeDelete} guard fails with it before anything is changed, so the person
 * stays signed in and the account is untouched. The web layer answers it {@code 409} under the guard's own
 * {@linkplain #getCode() code}, which is stable and meant for a client to branch on. The message is shown to the
 * caller: it must say why the deletion is refused and nothing about any other account.
 * </p>
 *
 * {@snippet :
 *
 * throw new AccountDeletionRefusedException("last_administrator", "The last administrator cannot be deleted.");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class AccountDeletionRefusedException extends BaseException {

    @Serial
    private static final long serialVersionUID = 6410278331915840027L;

    /**
     * Creates the refusal.
     *
     * @param  code                     the stable code the refusal is reported under, not blank.
     * @param  message                  what the caller is told, not blank.
     * @throws IllegalArgumentException when the code or the message is blank.
     */
    public AccountDeletionRefusedException(final String code, final String message) {

        super(requireText(code, "code"), requireText(message, "message"));
    }

    private static String requireText(final String value, final String name) {

        if (Objects.requireNonNull(value, name).isBlank()) {

            throw new IllegalArgumentException("the " + name + " of a refusal must not be blank");
        }
        return value;
    }
}
