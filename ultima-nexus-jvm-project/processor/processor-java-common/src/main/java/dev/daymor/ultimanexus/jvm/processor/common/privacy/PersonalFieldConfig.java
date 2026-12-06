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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.Objects;

/**
 * The neutral reading of one field's {@code @PersonalData} annotation.
 *
 * <p>
 * Names the field, what an anonymizing erasure writes in its place, and
 * whether it is stored encrypted under the subject's key. The generators
 * consult it twice: once to decide what an access export returns, and once
 * to decide what an erasure writes.
 * </p>
 *
 * {@snippet :
 *
 * for (PersonalFieldConfig field: config.fields()) {
 *
 *     if (field.encrypted()) {
 *
 *         // reachable by a crypto-shred
 *     }
 * }
 * }
 *
 * @param  name         the field name, never {@code null} or blank.
 * @param  anonymizedAs the literal an anonymizing erasure writes, or the
 *                      empty string to clear the field to {@code null}.
 * @param  encrypted    whether the field is stored under the subject's
 *                      encryption key, and so reachable by a crypto-shred.
 * @author              Malcolm Rozé
 * @see                 PersonalDataConfig
 * @since               0.9.0
 */
public record PersonalFieldConfig(String name, String anonymizedAs, boolean encrypted) {

    /**
     * Creates a field configuration, rejecting a {@code null} or blank
     * name.
     *
     * @param name         the field name.
     * @param anonymizedAs the anonymized replacement literal.
     * @param encrypted    whether the field is encrypted at rest.
     */
    public PersonalFieldConfig {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(anonymizedAs, "anonymizedAs");

        if (name.isBlank()) {

            throw new IllegalArgumentException("name must not be blank");
        }
    }

    /**
     * Returns whether an anonymizing erasure clears the field rather than
     * writing a replacement.
     *
     * @return {@code true} when the field is cleared to {@code null}.
     */
    public boolean clearsToNull() {

        return anonymizedAs.isEmpty();
    }
}
