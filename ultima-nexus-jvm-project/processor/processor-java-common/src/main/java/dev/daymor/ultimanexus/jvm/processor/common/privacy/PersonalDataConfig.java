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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The neutral reading of an entity's {@code @PersonalData} annotations.
 *
 * <p>
 * Records whether the entity is the data subject itself and which of its
 * fields carry personal data. An entity with neither is not part of a
 * privacy request at all; an entity with personal fields but no subject
 * flag participates through whatever relationship reaches the subject.
 * </p>
 *
 * {@snippet :
 * PersonalDataConfig config = SourcePersonalDataConfigReader.resolve(typeElement, messager);
 *
 * if (config.subject()) {
 *
 *     // emit the privacy endpoints for this entity
 * }
 * }
 *
 * @param  subject        whether the entity is the data subject a request is
 *                        answered about.
 * @param  fields         the entity's personal-data fields, in declaration order —
 *                        unmodifiable, empty when it carries none.
 * @param  accessRoles    the roles besides the subject themself that may export and erase the subject's data —
 *                        unmodifiable, empty when none are named; meaningful on the subject entity only.
 * @param  subjectIdField the name of the field marked {@code @SubjectId}, which holds the subject's identifier
 *                        without a relationship, or {@code null} when the entity reaches the subject some other way.
 * @author                Malcolm Rozé
 * @see                   SourcePersonalDataConfigReader
 * @since                 0.9.0
 */
public record PersonalDataConfig(
    boolean subject, List<PersonalFieldConfig> fields, List<String> accessRoles, @Nullable String subjectIdField) {

    /**
     * Creates a configuration, defensively copying the fields in
     * declaration order.
     *
     * @param subject        whether the entity is the data subject.
     * @param fields         the personal-data fields.
     * @param accessRoles    the roles admitted besides the subject.
     * @param subjectIdField the {@code @SubjectId} field name, or {@code null}.
     */
    public PersonalDataConfig {

        Objects.requireNonNull(fields, "fields");
        Objects.requireNonNull(accessRoles, "accessRoles");
        accessRoles = List.copyOf(accessRoles);
        // Declaration order is what the export renders and what the erasure statement lists, so it must survive the
        // copy — List.copyOf preserves it, but the explicit ArrayList wrap keeps this consistent with the ordered
        // collections elsewhere in the processor.
        fields = Collections.unmodifiableList(new ArrayList<>(fields));
    }

    /**
     * Creates a configuration with no access roles and no {@code @SubjectId} field.
     *
     * @param subject whether the entity is the data subject.
     * @param fields  the personal-data fields.
     */
    public PersonalDataConfig(final boolean subject, final List<PersonalFieldConfig> fields) {

        this(subject, fields, List.of(), null);
    }

    /**
     * The configuration of an entity holding no personal data — the
     * reading of a type carrying no {@code @PersonalData}.
     *
     * @return the disabled configuration.
     */
    public static PersonalDataConfig disabled() {

        return new PersonalDataConfig(false, List.of());
    }

    /**
     * Returns whether the entity takes any part in a privacy request.
     *
     * <p>
     * An entity participates when it is the subject or when it holds
     * personal fields. A subject entity with no personal fields of its own
     * still participates: it is the anchor the reference graph is
     * traversed from.
     * </p>
     *
     * @return {@code true} when the entity participates.
     */
    public boolean participates() {

        return subject || !fields.isEmpty();
    }

    /**
     * Returns whether any personal field is stored encrypted, and so
     * reachable by a crypto-shred.
     *
     * @return {@code true} when at least one field is encrypted.
     */
    public boolean hasEncryptedFields() {

        return fields.stream().anyMatch(PersonalFieldConfig::encrypted);
    }
}
