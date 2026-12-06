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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JavadocSchemaEnricher}.
 *
 * <p>
 * The enricher reads documentation through the neutral environment, so a
 * property's declaration shape — record component, field, or accessor — is the
 * backend's concern and not visible here. These tests therefore cover the
 * resolution ORDER (own doc over type-level {@code @param}) and the tag
 * parsing, which is what the enricher itself decides.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavadocSchemaEnricherTest {

    /** Rendered fragment matched against the {@code @Schema(example=marketing)} payload. */
    private static final String EXAMPLE_MARKETING = "example = \"marketing\"";

    /** Source-record component name reused across record-based fixtures. */
    private static final String LABEL_FIELD = "label";

    /** Generic property name used by the no-Javadoc fixtures. */
    private static final String NAME_FIELD = "name";

    /** Reused {@code @param}-derived description literal. */
    private static final String AUTHORITATIVE_DESCRIPTION = "Authoritative description.";

    /** Source-type Javadoc body shared by the type-level fallback tests. */
    private static final String WIDGET_LABEL_DOC = "A widget.\n\n@param label The widget label.";

    /** Rendered fragment matched against the {@code @Schema(description=The widget label.)} payload. */
    private static final String WIDGET_LABEL_DESCRIPTION = "description = \"The widget label.\"";

    /** Qualified name of the fixture source type. */
    private static final String WIDGET_TYPE = "com.example.Widget";

    @Test
    void shouldReturnSameListWhenSourceHasNoPropertiesAndNoTypeJavadoc() {

        final List<PropertyDescriptor> properties = List.of(stringProperty(NAME_FIELD));
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(), List.of());

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(properties, sourceType, new FakeSourceEnvironment());

        assertThat(enriched).isSameAs(properties);
    }

    @Test
    void shouldFallBackToTypeLevelAtParamWhenPropertyHasNoDirectJavadoc() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withDocComment(sourceType, WIDGET_LABEL_DOC).build();

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(stringProperty(LABEL_FIELD)), sourceType, environment);

        assertThat(enriched.get(0).annotations().get(0).toString()).contains(WIDGET_LABEL_DESCRIPTION);
    }

    @Test
    void shouldReadPerPropertyAtExampleDotPropertyTagFromTypeLevelJavadoc() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withDocComment(sourceType, WIDGET_LABEL_DOC + "\n@example.label marketing")
            .build();

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(stringProperty(LABEL_FIELD)), sourceType, environment);

        final String rendered = enriched.get(0).annotations().get(0).toString();
        assertThat(rendered).contains(WIDGET_LABEL_DESCRIPTION);
        assertThat(rendered).contains(EXAMPLE_MARKETING);
    }

    @Test
    void shouldAttachSchemaFromPropertyJavadocSummary() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withDocComment(component, "Free-form label attached to the resource.")
            .build();

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(stringProperty(LABEL_FIELD)), sourceType, environment);

        assertThat(enriched).hasSize(1);
        final PropertyDescriptor only = enriched.get(0);
        assertThat(only.annotations()).hasSize(1);
        final AnnotationSpec schema = only.annotations().get(0);
        assertThat(schema.type).isEqualTo(SpringOpenApiClassNames.SCHEMA);
        assertThat(schema.toString()).contains("description = \"Free-form label attached to the resource.\"");
    }

    @Test
    void shouldAttachSchemaWithExamplePayloadFromAtExampleTag() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withDocComment(component, "Free-form label.\n\n@example marketing")
            .build();

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(stringProperty(LABEL_FIELD)), sourceType, environment);

        final String rendered = enriched.get(0).annotations().get(0).toString();
        assertThat(rendered).contains("description = \"Free-form label.\"");
        assertThat(rendered).contains(EXAMPLE_MARKETING);
    }

    @Test
    void shouldLeaveDescriptorUnchangedWhenSourceJavadocAbsent() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final List<PropertyDescriptor> properties = List.of(stringProperty(LABEL_FIELD));

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(properties, sourceType, new FakeSourceEnvironment());

        assertThat(enriched).isSameAs(properties);
    }

    @Test
    void shouldSkipPropertyAlreadyCarryingSchemaAnnotation() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withDocComment(sourceType, "Resource.\n\n@param label Resource label.")
            .build();
        final AnnotationSpec preExisting = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember("description", "$S", "User-supplied")
            .build();
        final PropertyDescriptor property = new PropertyDescriptor(LABEL_FIELD, ClassName.get(String.class),
            List.of(preExisting), false, false, false, null);

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(property), sourceType, environment);

        assertThat(enriched.get(0).annotations()).containsExactly(preExisting);
    }

    @Test
    void shouldPreferPropertyJavadocOverTypeLevelAtParam() {

        final SourceProperty component = FakeSourceProperty.of(LABEL_FIELD, String.class.getName());
        final FakeSourceType sourceType
            = FakeSourceType.withProperties(WIDGET_TYPE, SourceShape.RECORD, List.of(component), List.of());
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withDocComment(sourceType, WIDGET_LABEL_DOC)
            .withDocComment(component, AUTHORITATIVE_DESCRIPTION)
            .build();

        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(List.of(stringProperty(LABEL_FIELD)), sourceType, environment);

        assertThat(enriched.get(0).annotations().get(0).toString()).contains(AUTHORITATIVE_DESCRIPTION);
    }

    private static PropertyDescriptor stringProperty(final String fieldName) {

        return new PropertyDescriptor(fieldName, ClassName.get(String.class), List.of(), false, false, false, null);
    }
}
