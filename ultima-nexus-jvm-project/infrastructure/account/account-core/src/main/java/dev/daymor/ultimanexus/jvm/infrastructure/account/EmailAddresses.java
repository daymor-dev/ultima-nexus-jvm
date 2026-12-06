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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.regex.Pattern;

/**
 * Judges whether a submitted text can be an email address, by shape only.
 *
 * <p>
 * The shape is the plain {@code local@domain.tld} of the address specification: one {@code @}, no space or control
 * character, a dotted domain. Whether the mailbox exists is for the mail to prove. The length is checked before
 * the pattern, which has no nested repetition.
 * </p>
 *
 * {@snippet :
 *
 * boolean plausible = EmailAddresses.isPlausible("malcolm@example.org");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EmailAddresses {

    /** The longest address, as in RFC 5321. */
    static final int MAX_LENGTH = 254;

    /** The message shown for a text that is not an address. */
    static final String MESSAGE = "The email address is not valid.";

    /** The shape. */
    private static final Pattern SHAPE = Pattern
        .compile("[\\p{L}\\p{N}.!#$%&'*+/=?^_`{|}~-]{1,64}@[\\p{L}\\p{N}-]{1,63}(?:\\.[\\p{L}\\p{N}-]{1,63})+");

    private EmailAddresses() {

        // Not instantiable
    }

    static boolean isPlausible(final String text) {

        return text.length() <= MAX_LENGTH && SHAPE.matcher(text).matches();
    }
}
