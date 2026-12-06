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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Relaxes write-gated {@code @RestrictedField} properties on a request DTO
 * so its contract is consistent with its own authorization rules.
 *
 * <p>
 * A field whose {@code @RestrictedField} applies on write ({@code onWrite},
 * which defaults to {@code true}) may only be supplied by a principal
 * holding the field's roles; any other caller is rejected with HTTP 403 if
 * it populates the field. A request record that also declares such a field
 * non-null (through {@code @NotNull} / {@code @NotBlank} / {@code @NotEmpty},
 * or by the absence of {@code @Nullable}) is therefore self-contradictory:
 * an unprivileged caller can neither supply the field nor omit it, so no
 * valid request exists for it.
 * </p>
 *
 * <p>
 * The resolution is to make the field optional on the request shape. It
 * becomes {@code @Nullable} and its default-group presence constraints are
 * dropped; value constraints ({@code @Positive}, {@code @Size}, ...) are kept,
 * since they still hold when the field <em>is</em> supplied. A privileged
 * caller supplies it as before; an unprivileged caller omits it, and the
 * update path retains the stored value because the mapper ignores null
 * properties.
 * </p>
 *
 * <p>
 * A presence constraint scoped to a validation group — such as
 * {@code @NotNull(groups = RequiredOnCreate.class)} on a field the row cannot
 * be stored without — is kept: only the endpoints validating that group hold
 * the request to it, so a create leaving the field out is refused naming it
 * rather than reaching the database, while a replacement may still omit it.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> requestProperties
 *     = WriteGatedRequestFields.relax(properties, securityConfig.restrictedFields());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class WriteGatedRequestFields {

    /** The presence constraints stripped from a relaxed request component when in the default group. */
    private static final Set<String> PRESENCE_CONSTRAINTS = Set.of(ProcessorClassNames.NOT_NULL.simpleName(),
        ProcessorClassNames.NOT_BLANK.simpleName(), ProcessorClassNames.NOT_EMPTY.simpleName());

    /** The constraint member scoping a presence constraint to validation groups. */
    private static final String GROUPS_MEMBER = "groups";

    private WriteGatedRequestFields() {

        // Not instantiable
    }

    /**
     * Returns the properties with every write-gated {@code @RestrictedField}
     * relaxed to an optional request component.
     *
     * @param  properties       the request-side properties
     * @param  restrictedFields the resolved {@code @RestrictedField} config
     *                          keyed by field name
     * @return                  the properties, with write-gated fields relaxed;
     *                          the same list when none apply
     */
    public static List<PropertyDescriptor> relax(
        final List<PropertyDescriptor> properties, final Map<String, RestrictedFieldConfig> restrictedFields) {

        if (restrictedFields.isEmpty()) {

            return properties;
        }
        final List<PropertyDescriptor> relaxed = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            final RestrictedFieldConfig config = restrictedFields.get(property.fieldName());

            if (config != null && config.onWrite()) {

                relaxed.add(relaxProperty(property));
            } else {

                relaxed.add(property);
            }
        }
        return relaxed;
    }

    private static PropertyDescriptor relaxProperty(final PropertyDescriptor property) {

        final List<AnnotationSpec> annotations = new ArrayList<>();

        for (final AnnotationSpec annotation: property.annotations()) {

            if (!isDefaultGroupPresence(annotation)) {

                annotations.add(annotation);
            }
        }

        if (!AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NULLABLE)) {

            annotations.add(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
        }
        return new PropertyDescriptor(property.fieldName(), property.type(), annotations, property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }

    private static boolean isDefaultGroupPresence(final AnnotationSpec annotation) {

        return annotation.type instanceof final ClassName className
            && PRESENCE_CONSTRAINTS.contains(className.simpleName())
            && !annotation.members.containsKey(GROUPS_MEMBER);
    }
}
