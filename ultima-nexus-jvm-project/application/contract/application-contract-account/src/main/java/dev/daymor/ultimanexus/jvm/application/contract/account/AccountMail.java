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

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * What a mail is about, handed to the {@link AccountMailComposer} to word.
 *
 * <p>
 * The code does not appear in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * AccountMail mail = new AccountMail(AccountMailType.RESET_PASSWORD, "m@example.org", "malcolm", code,
 *     Duration.ofMinutes(30), Locale.ENGLISH);
 * }
 *
 * @param  type     which mail.
 * @param  address  the recipient's address.
 * @param  username the recipient's username, or {@code null} when the mail does not name one.
 * @param  code     the one-time code the mail carries, or {@code null} for a notice.
 * @param  validFor how long the code works, or {@code null} for a notice.
 * @param  locale   the language the recipient asked in.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record AccountMail(
    AccountMailType type, String address, @Nullable String username, @Nullable String code, @Nullable Duration validFor,
    Locale locale) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param type     which mail.
     * @param address  the recipient's address.
     * @param username the recipient's username, if the mail names one.
     * @param code     the one-time code, if the mail carries one.
     * @param validFor how long the code works, if there is one.
     * @param locale   the recipient's language.
     */
    public AccountMail {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(locale, "locale");
    }

    @Override
    public String toString() {

        return "AccountMail[type=" + type + "]";
    }
}
