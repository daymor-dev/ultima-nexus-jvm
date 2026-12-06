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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;

/**
 * Reads the fields of a request body, refusing a missing or over-long one.
 *
 * <p>
 * The limits are generous for any person and small for an attacker: a password the policy would refuse for its
 * length is never hashed, and no field can carry a book into a hash or a log.
 * </p>
 *
 * {@snippet :
 *
 * String username = Fields.text(body.username(), "username", Fields.NAME);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class Fields {

    /** The longest username or code read. */
    public static final int NAME = 256;

    /** The longest address read (RFC 5321 allows 254). */
    public static final int EMAIL = 320;

    /** The longest password read; the policy's own maximum is lower. */
    public static final int PASSWORD = 1024;

    /** Opens the refusal of a field. */
    private static final String FIELD = "The field '";

    private Fields() {

        // Not instantiable
    }

    /**
     * A required field.
     *
     * @param  value the submitted value.
     * @param  name  the field's name, for the refusal.
     * @param  max   the longest accepted length.
     * @return       the value.
     */
    public static String text(final @Nullable String value, final String name, final int max) {

        if (value == null || value.isEmpty()) {

            throw new InvalidAccountRequestException(List.of(FIELD + name + "' is required."));
        }

        if (value.length() > max) {

            throw new InvalidAccountRequestException(List.of(FIELD + name + "' is too long."));
        }
        return value;
    }

    /**
     * An optional field.
     *
     * @param  value the submitted value, or {@code null}.
     * @param  name  the field's name, for the refusal.
     * @param  max   the longest accepted length.
     * @return       the value, or {@code null} when absent or empty.
     */
    public static @Nullable String optional(final @Nullable String value, final String name, final int max) {

        if (value == null || value.isEmpty()) {

            return null;
        }
        return text(value, name, max);
    }
}
