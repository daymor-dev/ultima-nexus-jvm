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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Masking strategy applied to a {@link RestrictedField} when an
 * unauthorized principal reads the response.
 *
 * <p>
 * {@link #EXCLUDE} (the default) drops the field from the
 * response body entirely — the generated response record carries a
 * {@code @JsonInclude(JsonInclude.Include.NON_NULL)} class-level
 * marker so a {@code null} value never serializes. The other
 * strategies preserve the field's presence and rewrite its value,
 * which is sometimes preferred in audit-trail / log-correlation
 * scenarios where a downstream consumer needs to know the field
 * exists without being told the secret.
 * </p>
 *
 * <p>
 * The strategies operate on the materialised {@code String} value
 * after the source-to-DTO mapping step; non-string types are
 * stringified via {@code Object::toString} before masking and
 * the masked value re-typed to the original field type when
 * possible (string-typed fields keep the masked string; other
 * types fall back to {@link #EXCLUDE} with a compile-time warning).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(readRoles = "USER", fieldAccess = true)
 * public record Employee(
 *     @Nullable UUID id, String name, @RestrictedField(roles = "ADMIN", mask = MaskStrategy.LAST_FOUR) String taxId,
 *     @RestrictedField(roles = "ADMIN", mask = MaskStrategy.DOMAIN_ONLY) String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedField#mask()
 * @since  0.9.0
 */
public enum MaskStrategy implements MaskFunction {

    /**
     * Field is omitted from the response body entirely (default).
     *
     * <p>
     * The generated response DTO carries
     * {@code @JsonInclude(JsonInclude.Include.NON_NULL)} so a
     * {@code null} value (the masking guard's output for
     * unauthorized reads) never serializes.
     * </p>
     */
    EXCLUDE {

        @Override
        public String mask(final String value) {

            return null;
        }
    },

    /**
     * Field value is replaced by a fixed asterisk sequence
     * ({@code "***"}).
     *
     * <p>
     * Useful when the consumer needs to know the field is present
     * but the entire value is sensitive (e.g. an encryption key
     * placeholder).
     * </p>
     */
    FULL {

        @Override
        public String mask(final String value) {

            return FULL_MASK;
        }
    },

    /**
     * Field value is partially redacted, keeping only the last
     * four characters of the original ({@code "***1234"}).
     *
     * <p>
     * Typical for account numbers, card numbers, or government
     * identifiers where the trailing digits are a reasonable
     * recognition cue without exposing the full value.
     * </p>
     */
    LAST_FOUR {

        @Override
        public String mask(final String value) {

            if (value.length() <= LAST_FOUR_TAIL) {

                return FULL_MASK;
            }
            return FULL_MASK + value.substring(value.length() - LAST_FOUR_TAIL);
        }
    },

    /**
     * Email-shaped value: the local part is redacted, the
     * {@code @domain} suffix is preserved
     * ({@code "***@example.com"}).
     *
     * <p>
     * When the value contains no {@code @}, the strategy falls
     * back to {@link #FULL}.
     * </p>
     */
    DOMAIN_ONLY {

        @Override
        public String mask(final String value) {

            final int at = value.indexOf(AT_SIGN);

            if (at < 0) {

                return FULL_MASK;
            }
            return FULL_MASK + value.substring(at);
        }
    },

    /**
     * Field value is replaced by a sequence of asterisks whose
     * length matches the original value's length.
     *
     * <p>
     * Useful when the consumer needs an at-a-glance sense of the
     * value's magnitude (e.g. a short PIN vs. a long passphrase)
     * without seeing the value itself.
     * </p>
     */
    LENGTH_ONLY {

        @Override
        public String mask(final String value) {

            final char[] buffer = new char[value.length()];

            for (int i = 0; i < buffer.length; i++) {

                buffer[i] = MASK_CHAR;
            }
            return new String(buffer);
        }
    };

    /** Fixed asterisk sentinel returned by {@link #FULL} and fallback paths. */
    static final String FULL_MASK = "***";

    /** Number of trailing characters preserved by {@link #LAST_FOUR}. */
    static final int LAST_FOUR_TAIL = 4;

    /** Single ASCII asterisk used to build the {@link #LENGTH_ONLY} output. */
    static final char MASK_CHAR = '*';

    /** Email local-part / domain separator inspected by {@link #DOMAIN_ONLY}. */
    static final char AT_SIGN = '@';
}
