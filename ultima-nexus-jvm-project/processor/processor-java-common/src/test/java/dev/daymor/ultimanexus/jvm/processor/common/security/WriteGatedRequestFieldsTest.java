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

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WriteGatedRequestFields}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WriteGatedRequestFieldsTest {

    /** A value-only constraint that must survive relaxation. */
    private static final ClassName POSITIVE = ClassName.get("jakarta.validation.constraints", "Positive");

    /** The write-gated field's name. */
    private static final String GATED = "basePay";

    /** A field with no restriction, used to prove untouched pass-through. */
    private static final String PLAIN = "employeeName";

    private static PropertyDescriptor property(final String name, final List<AnnotationSpec> annotations) {

        return new PropertyDescriptor(name, TypeName.get(String.class), annotations, false, false, false, null);
    }

    private static AnnotationSpec annotation(final ClassName type) {

        return AnnotationSpec.builder(type).build();
    }

    private static AnnotationSpec requiredOnCreate() {

        return AnnotationSpec.builder(ProcessorClassNames.NOT_NULL)
            .addMember("groups", "$T.class", ProcessorClassNames.REQUIRED_ON_CREATE)
            .build();
    }

    private static boolean hasAnnotation(final PropertyDescriptor property, final ClassName type) {

        return property.annotations()
            .stream()
            .anyMatch(spec -> spec.type instanceof final ClassName className && className.equals(type));
    }

    private static PropertyDescriptor byName(final List<PropertyDescriptor> properties, final String name) {

        return properties.stream().filter(property -> property.fieldName().equals(name)).findFirst().orElseThrow();
    }

    private static Map<String, RestrictedFieldConfig> writeGated(final String field) {

        return Map.of(field, new RestrictedFieldConfig(List.of("PAYROLL"), false, true, MaskStrategy.EXCLUDE));
    }

    @Test
    @DisplayName("A write-gated field loses its presence constraint and gains @Nullable")
    void shouldRelaxWriteGatedField() {

        final List<PropertyDescriptor> properties
            = List.of(property(GATED, List.of(annotation(ProcessorClassNames.NOT_BLANK), annotation(POSITIVE))));

        final PropertyDescriptor relaxed = byName(WriteGatedRequestFields.relax(properties, writeGated(GATED)), GATED);

        assertThat(hasAnnotation(relaxed, ProcessorClassNames.NULLABLE)).isTrue();
        assertThat(hasAnnotation(relaxed, ProcessorClassNames.NOT_BLANK)).isFalse();
        assertThat(hasAnnotation(relaxed, POSITIVE)).as("value constraints survive").isTrue();
    }

    @Test
    @DisplayName("A write-gated field keeps a presence constraint scoped to a validation group")
    void shouldKeepGroupScopedPresenceConstraint() {

        final AnnotationSpec requiredOnCreate = requiredOnCreate();
        final List<PropertyDescriptor> properties = List.of(property(GATED, List.of(requiredOnCreate)));

        final PropertyDescriptor relaxed = byName(WriteGatedRequestFields.relax(properties, writeGated(GATED)), GATED);

        assertThat(relaxed.annotations()).contains(requiredOnCreate);
    }

    @Test
    @DisplayName("A write-gated field loses a default-group presence constraint beside a group-scoped one")
    void shouldDropDefaultGroupPresenceBesideGroupScopedOne() {

        final AnnotationSpec requiredOnCreate = requiredOnCreate();
        final AnnotationSpec defaultGroup = annotation(ProcessorClassNames.NOT_NULL);
        final List<PropertyDescriptor> properties = List.of(property(GATED, List.of(defaultGroup, requiredOnCreate)));

        final PropertyDescriptor relaxed = byName(WriteGatedRequestFields.relax(properties, writeGated(GATED)), GATED);

        assertThat(relaxed.annotations()).doesNotContain(defaultGroup);
    }

    @Test
    @DisplayName("A read-only restriction (onWrite = false) leaves the field writable")
    void shouldLeaveReadOnlyRestrictionUntouched() {

        final List<PropertyDescriptor> properties
            = List.of(property(GATED, List.of(annotation(ProcessorClassNames.NOT_BLANK))));
        final Map<String, RestrictedFieldConfig> readGated
            = Map.of(GATED, new RestrictedFieldConfig(List.of("FINANCE"), true, false, MaskStrategy.LAST_FOUR));

        final PropertyDescriptor unchanged = byName(WriteGatedRequestFields.relax(properties, readGated), GATED);

        assertThat(hasAnnotation(unchanged, ProcessorClassNames.NOT_BLANK)).isTrue();
        assertThat(hasAnnotation(unchanged, ProcessorClassNames.NULLABLE)).isFalse();
    }

    @Test
    @DisplayName("An unrestricted field is passed through unchanged")
    void shouldLeaveUnrestrictedFieldUntouched() {

        final List<PropertyDescriptor> properties
            = List.of(property(PLAIN, List.of(annotation(ProcessorClassNames.NOT_BLANK))));

        final PropertyDescriptor unchanged
            = byName(WriteGatedRequestFields.relax(properties, writeGated(GATED)), PLAIN);

        assertThat(hasAnnotation(unchanged, ProcessorClassNames.NOT_BLANK)).isTrue();
        assertThat(hasAnnotation(unchanged, ProcessorClassNames.NULLABLE)).isFalse();
    }

    @Test
    @DisplayName("An empty restriction map returns the same list instance")
    void shouldReturnSameListWhenNoRestrictions() {

        final List<PropertyDescriptor> properties
            = List.of(property(PLAIN, List.of(annotation(ProcessorClassNames.NOT_BLANK))));

        assertThat(WriteGatedRequestFields.relax(properties, Map.of())).isSameAs(properties);
    }

    @Test
    @DisplayName("An already-nullable write-gated field is not double-annotated")
    void shouldNotDuplicateNullable() {

        final List<PropertyDescriptor> properties
            = List.of(property(GATED, List.of(annotation(ProcessorClassNames.NULLABLE))));

        final PropertyDescriptor relaxed = byName(WriteGatedRequestFields.relax(properties, writeGated(GATED)), GATED);

        final long nullableCount = relaxed.annotations()
            .stream()
            .filter(spec -> spec.type instanceof final ClassName className
                && className.equals(ProcessorClassNames.NULLABLE))
            .count();
        assertThat(nullableCount).isEqualTo(1);
    }
}
