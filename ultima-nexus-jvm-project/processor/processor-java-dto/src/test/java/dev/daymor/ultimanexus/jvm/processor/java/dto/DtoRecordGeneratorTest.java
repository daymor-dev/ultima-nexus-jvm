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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtoRecordGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoRecordGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example.dto";

    /** Test generated-record simple name. */
    private static final String GENERATED_NAME = "CompanyDto";

    /** Test processor name embedded in {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** {@code id} field name. */
    private static final String ID_FIELD = "id";

    /** {@code name} field name. */
    private static final String NAME_FIELD = "name";

    /** {@code password} field name. */
    private static final String PASSWORD_FIELD = "password";

    /** {@code description} field name. */
    private static final String DESCRIPTION_FIELD = "description";

    /** {@code public record CompanyDto} literal reused across assertions. */
    private static final String RECORD_HEADER = "public record " + GENERATED_NAME;

    /** Jakarta validation-constraints package, reused across assertions. */
    private static final String JAKARTA_CONSTRAINTS = "jakarta.validation.constraints";

    /** {@code NotBlank} annotation simple name. */
    private static final String NOT_BLANK = "NotBlank";

    /** {@code @NotBlank} marker rendered on record components. */
    private static final String AT_NOT_BLANK = "@" + NOT_BLANK;

    /** {@code String } literal used in field-type assertions. */
    private static final String STRING_TYPE = "String ";

    /** Reused {@code Size#max} attribute value. */
    private static final int SIZE_MAX = 255;

    /** Sample {@code minStrength} attribute value for the custom-constraint propagation test. */
    private static final int CUSTOM_CONSTRAINT_MIN_STRENGTH = 3;

    /** {@code import } keyword prefix reused across import-line assertions. */
    private static final String IMPORT_PREFIX = "import ";

    /** Empty-record body suffix reused across assertions. */
    private static final String EMPTY_RECORD_SUFFIX = "() {}";

    /** Framework annotation-jvm package, reused across masking assertions. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    private static PropertyDescriptor property(final String name, final Class<?> type) {

        return new PropertyDescriptor(name, TypeName.get(type), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor propertyWithAnnotations(
        final String name, final Class<?> type, final List<AnnotationSpec> annotations) {

        return new PropertyDescriptor(name, TypeName.get(type), annotations, false, false, false, null);
    }

    private static DtoMembership membership(final Map<String, Set<DtoTarget>> raw) {

        return new DtoMembership(new LinkedHashMap<>(raw));
    }

    private static
        DtoRecordGenerator generator(final List<PropertyDescriptor> properties, final DtoMembership members) {

        return generator(properties, members, List.of());
    }

    private static DtoRecordGenerator generator(
        final List<PropertyDescriptor> properties, final DtoMembership members,
        final List<AnnotationSpec> typeLevelAnnotations) {

        return new DtoRecordGenerator(PACKAGE_NAME, GENERATED_NAME, properties, members, DtoTarget.SINGLE,
            PROCESSOR_NAME, typeLevelAnnotations);
    }

    @Nested
    class HappyPath {

        @Test
        void shouldDeclarePackageAtTopOfFile() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).startsWith("package " + PACKAGE_NAME + ";");
        }

        @Test
        void shouldEmitPublicRecordWithGeneratedMarker() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains(RECORD_HEADER).contains("@Generated").contains(PROCESSOR_NAME);
        }

        @Test
        void shouldExposeGeneratedClassName() {

            final ClassName generated = generator(List.of(), membership(Map.of())).generatedClassName();

            assertThat(generated.packageName()).isEqualTo(PACKAGE_NAME);
            assertThat(generated.simpleName()).isEqualTo(GENERATED_NAME);
        }
    }

    @Nested
    class MembershipFiltering {

        @Test
        void shouldIncludeOnlyComponentsWhereMembershipContainsTarget() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class),
                property(NAME_FIELD, String.class), property(PASSWORD_FIELD, String.class));
            final Map<String, Set<DtoTarget>> map = new LinkedHashMap<>();
            map.put(ID_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(NAME_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(PASSWORD_FIELD, Set.of(DtoTarget.REQUEST));

            final String code = generator(props, membership(map)).renderSource();

            assertThat(code).contains("UUID " + ID_FIELD)
                .contains(STRING_TYPE + NAME_FIELD)
                .doesNotContain(PASSWORD_FIELD);
        }

        @Test
        void shouldEmitEmptyRecordWhenNoPropertyMembersTarget() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.REQUEST)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains(RECORD_HEADER + EMPTY_RECORD_SUFFIX);
        }

        @Test
        void shouldPreserveSourceOrderOfRetainedComponents() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class),
                property(NAME_FIELD, String.class), property(DESCRIPTION_FIELD, String.class));
            final Map<String, Set<DtoTarget>> map = new LinkedHashMap<>();
            map.put(ID_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(NAME_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(DESCRIPTION_FIELD, Set.of(DtoTarget.SINGLE));

            final String code = generator(props, membership(map)).renderSource();

            final int idIndex = code.indexOf(' ' + ID_FIELD);
            final int nameIndex = code.indexOf(' ' + NAME_FIELD);
            final int descIndex = code.indexOf(' ' + DESCRIPTION_FIELD);

            assertThat(idIndex).isLessThan(nameIndex);
            assertThat(nameIndex).isLessThan(descIndex);
        }
    }

    @Nested
    class AnnotationPropagation {

        @Test
        void shouldPropagatePropertyAnnotationsOntoRecordComponent() {

            final AnnotationSpec notBlank
                = AnnotationSpec.builder(ClassName.get(JAKARTA_CONSTRAINTS, NOT_BLANK)).build();
            final List<PropertyDescriptor> props
                = List.of(propertyWithAnnotations(NAME_FIELD, String.class, List.of(notBlank)));
            final DtoMembership members = membership(Map.of(NAME_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains(IMPORT_PREFIX + JAKARTA_CONSTRAINTS + '.' + NOT_BLANK + ';')
                .contains(AT_NOT_BLANK)
                .contains(STRING_TYPE + NAME_FIELD);
        }

        @Test
        void shouldPropagateMultipleAnnotationsInDeclarationOrder() {

            final AnnotationSpec notBlank
                = AnnotationSpec.builder(ClassName.get(JAKARTA_CONSTRAINTS, NOT_BLANK)).build();
            final AnnotationSpec size = AnnotationSpec.builder(ClassName.get(JAKARTA_CONSTRAINTS, "Size"))
                .addMember("max", "$L", SIZE_MAX)
                .build();
            final List<PropertyDescriptor> props
                = List.of(propertyWithAnnotations(NAME_FIELD, String.class, List.of(notBlank, size)));
            final DtoMembership members = membership(Map.of(NAME_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains(AT_NOT_BLANK).contains("@Size(max = " + SIZE_MAX + ')');
            assertThat(code.indexOf(AT_NOT_BLANK)).isLessThan(code.indexOf("@Size"));
        }

        @Test
        void shouldPropagateCustomConstraintMetaAnnotatedAnnotationVerbatim() {

            final AnnotationSpec strongPassword
                = AnnotationSpec.builder(ClassName.get("com.example.constraints", "StrongPassword"))
                    .addMember("minStrength", "$L", CUSTOM_CONSTRAINT_MIN_STRENGTH)
                    .build();
            final List<PropertyDescriptor> props
                = List.of(propertyWithAnnotations(PASSWORD_FIELD, String.class, List.of(strongPassword)));
            final DtoMembership members = membership(Map.of(PASSWORD_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains("import com.example.constraints.StrongPassword;")
                .contains("@StrongPassword(minStrength = " + CUSTOM_CONSTRAINT_MIN_STRENGTH + ')');
        }

        @Test
        void shouldCarryValidationGroupReferencesThroughVerbatim() {

            final ClassName groupClass = ClassName.get("com.example.groups", "OnCreate");
            final AnnotationSpec notBlankWithGroup
                = AnnotationSpec.builder(ClassName.get(JAKARTA_CONSTRAINTS, NOT_BLANK))
                    .addMember("groups", "$T.class", groupClass)
                    .build();
            final List<PropertyDescriptor> props
                = List.of(propertyWithAnnotations(NAME_FIELD, String.class, List.of(notBlankWithGroup)));
            final DtoMembership members = membership(Map.of(NAME_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains("import com.example.groups.OnCreate;")
                .contains("@NotBlank(groups = OnCreate.class)");
        }
    }

    @Nested
    class TypeLevelAnnotationPropagation {

        /** {@code @ProblemType} simple name. */
        private static final String PROBLEM_TYPE = "ProblemType";

        /** Sample slug used in the type-level annotation propagation assertions. */
        private static final String WIDGET_VALIDATION_SLUG = "widget-validation";

        @Test
        void shouldEmitTypeLevelAnnotationsAboveRecordDeclaration() {

            final AnnotationSpec problemType = AnnotationSpec.builder(ClassName.get(ANNOTATION_PACKAGE, PROBLEM_TYPE))
                .addMember("value", "$S", WIDGET_VALIDATION_SLUG)
                .build();
            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members, List.of(problemType)).renderSource();

            assertThat(code).contains(IMPORT_PREFIX + ANNOTATION_PACKAGE + '.' + PROBLEM_TYPE + ';')
                .contains("@" + PROBLEM_TYPE + "(value = \"" + WIDGET_VALIDATION_SLUG + "\")");
            assertThat(code.indexOf('@' + PROBLEM_TYPE)).isLessThan(code.indexOf(RECORD_HEADER));
        }

        @Test
        void shouldEmitNoExtraTypeLevelAnnotationsWhenListIsEmpty() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members, List.of()).renderSource();

            assertThat(code).doesNotContain('@' + PROBLEM_TYPE);
        }
    }

    @Nested
    class ToStringRendering {

        /** {@code @Masked} annotation type. */
        private static final ClassName MASKED = ClassName.get(ANNOTATION_PACKAGE, "Masked");

        /** {@code MaskStrategy} type for typed strategy members. */
        private static final ClassName MASK_STRATEGY = ClassName.get(ANNOTATION_PACKAGE, "MaskStrategy");

        @Test
        void shouldEmitSafeToStringWriterOverrideForNonEmptyRecord() {

            final List<PropertyDescriptor> props
                = List.of(property(ID_FIELD, UUID.class), property(NAME_FIELD, String.class));
            final Map<String, Set<DtoTarget>> map = new LinkedHashMap<>();
            map.put(ID_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(NAME_FIELD, Set.of(DtoTarget.SINGLE));

            final String code = generator(props, membership(map)).renderSource();

            assertThat(code).contains("public String toString()")
                .contains("SafeToStringWriter.of(\"" + GENERATED_NAME + "\")")
                .contains(".field(\"name\", name)")
                .contains("import dev.daymor.ultimanexus.jvm.application.tostring.SafeToStringWriter;");
        }

        @Test
        void shouldRenderMaskedComponentViaStrategy() {

            final AnnotationSpec masked
                = AnnotationSpec.builder(MASKED).addMember("strategy", "$T.LAST_FOUR", MASK_STRATEGY).build();
            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class),
                propertyWithAnnotations(PASSWORD_FIELD, String.class, List.of(masked)));
            final Map<String, Set<DtoTarget>> map = new LinkedHashMap<>();
            map.put(ID_FIELD, Set.of(DtoTarget.SINGLE));
            map.put(PASSWORD_FIELD, Set.of(DtoTarget.SINGLE));

            final String code = generator(props, membership(map)).renderSource();

            assertThat(code).contains(".maskedField(\"password\", password, MaskStrategy.LAST_FOUR)")
                .contains("import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;");
        }

        @Test
        void shouldKeepEmptyRecordWithoutToStringOverride() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.REQUEST)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains(RECORD_HEADER + EMPTY_RECORD_SUFFIX).doesNotContain("toString");
        }
    }

    @Nested
    class CompiledJsonInterop {

        @Test
        void shouldIgnoreIdAccessorWhenCompiledJsonIsEmitted() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));
            final AnnotationSpec compiledJson = AnnotationSpec.builder(DtoClassNames.COMPILED_JSON).build();

            final String code = generator(props, members, List.of(compiledJson)).renderSource();

            assertThat(code).contains("@JsonAttribute(ignore = true)")
                .contains("import com.dslplatform.json.JsonAttribute;");
        }

        @Test
        void shouldNotIgnoreIdAccessorWhenCompiledJsonIsAbsent() {

            final List<PropertyDescriptor> props = List.of(property(ID_FIELD, UUID.class));
            final DtoMembership members = membership(Map.of(ID_FIELD, Set.of(DtoTarget.SINGLE)));

            final String code = generator(props, members).renderSource();

            assertThat(code).contains("getId()").doesNotContain("JsonAttribute");
        }
    }
}
