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
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @PersonalData} annotations off a language-neutral
 * declaration.
 *
 * <p>
 * A declaration marked as a data subject that names no personal field is
 * reported, because an access export would return nothing for it and an
 * erasure would clear nothing — a silent no-op that is far harder to notice
 * than a compile-time diagnostic.
 * </p>
 *
 * {@snippet :
 *
 * PersonalDataConfig config = SourcePersonalDataConfigReader.read(sourceType, environment);
 *
 * for (PersonalFieldConfig field: config.fields()) {
 *
 *     // emit the erasure for field.name()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersonalDataConfig
 * @since  0.9.0
 */
public final class SourcePersonalDataConfigReader {

    /** The fully-qualified name of the {@code @PersonalData} annotation. */
    private static final String PERSONAL_DATA_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersonalData";

    /** The {@code subject} attribute marking the data-subject entity. */
    private static final String SUBJECT_ATTR = "subject";

    /** The {@code anonymizedAs} attribute carrying the replacement literal. */
    private static final String ANONYMIZED_AS_ATTR = "anonymizedAs";

    /** The {@code encrypted} attribute marking a crypto-shreddable field. */
    private static final String ENCRYPTED_ATTR = "encrypted";

    /** The fully-qualified name of the {@code @SubjectId} annotation. */
    private static final String SUBJECT_ID_FQN = "dev.daymor.ultimanexus.jvm.annotation.SubjectId";

    /** The {@code accessRoles} attribute naming the roles admitted besides the subject. */
    private static final String ACCESS_ROLES_ATTR = "accessRoles";

    /** How many fields may carry {@code @SubjectId}. */
    private static final int SINGLE = 1;

    private SourcePersonalDataConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the personal-data configuration from a language-neutral
     * declaration.
     *
     * {@snippet :
     *
     * PersonalDataConfig config = SourcePersonalDataConfigReader.read(sourceType, environment);
     * }
     *
     * @param  sourceType  the annotated declaration.
     * @param  environment the diagnostic sink used to report a subject that
     *                     declares no personal fields.
     * @return             the resolved configuration — never {@code null}.
     */
    public static PersonalDataConfig read(final SourceType sourceType, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> typeLevel = sourceType.annotation(PERSONAL_DATA_FQN);
        final boolean subject = typeLevel.flatMap(annotation -> annotation.booleanValue(SUBJECT_ATTR)).orElse(false);
        final List<String> accessRoles
            = typeLevel.map(annotation -> annotation.stringArrayValue(ACCESS_ROLES_ATTR)).orElseGet(List::of);
        final List<PersonalFieldConfig> fields = readFields(sourceType);
        final String subjectIdField = readSubjectIdField(sourceType, fields, environment);

        if (subject && !accessRoles.isEmpty() && accessRoles.stream().anyMatch(String::isBlank)) {

            environment.error("@PersonalData(accessRoles = ...) names a blank role, which no caller can hold and "
                + "which would read as an empty rule. Name each role or remove the attribute.", sourceType);
        }

        if (subject && fields.isEmpty()) {

            final String message
                = "@PersonalData(subject = true) declares no personal-data fields on this entity, so an access export "
                    + "returns nothing for it and an erasure clears nothing. Mark the fields that identify the "
                    + "subject with @PersonalData.";
            environment.note(message, sourceType);
        }
        return new PersonalDataConfig(subject, fields, accessRoles, subjectIdField);
    }

    private static @Nullable String readSubjectIdField(
        final SourceType sourceType, final List<PersonalFieldConfig> fields, final SourceEnvironment environment) {

        final List<SourceProperty> marked = sourceType.properties()
            .stream()
            .filter(property -> property.annotation(SUBJECT_ID_FQN).isPresent())
            .toList();

        if (marked.isEmpty()) {

            return null;
        }

        if (marked.size() > SINGLE) {

            environment.error("This entity marks more than one field @SubjectId. A row belongs to one data subject, so "
                + "exactly one field may hold the subject's identifier.", sourceType);
            return null;
        }

        if (fields.isEmpty()) {

            environment.error(
                "This entity marks a field @SubjectId but declares no @PersonalData field, so an "
                    + "erasure would have nothing to clear in its rows. Mark the fields that hold personal data.",
                sourceType);
        }
        return marked.getFirst().simpleName();
    }

    /**
     * Walks the declaration's properties and returns the
     * {@code @PersonalData} configuration of each, in declaration order.
     *
     * {@snippet :
     *
     * List<PersonalFieldConfig> fields = SourcePersonalDataConfigReader.readFields(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the personal-data fields, empty when the declaration
     *                    names none.
     */
    public static List<PersonalFieldConfig> readFields(final SourceType sourceType) {

        final List<PersonalFieldConfig> fields = new ArrayList<>();

        for (final SourceProperty property: sourceType.properties()) {

            final Optional<SourceAnnotation> personal = property.annotation(PERSONAL_DATA_FQN);

            if (personal.isEmpty()) {

                continue;
            }
            final SourceAnnotation annotation = personal.get();
            fields.add(
                new PersonalFieldConfig(property.simpleName(), annotation.stringValue(ANONYMIZED_AS_ATTR).orElse(""),
                    annotation.booleanValue(ENCRYPTED_ATTR).orElse(false)));
        }
        return fields;
    }
}
