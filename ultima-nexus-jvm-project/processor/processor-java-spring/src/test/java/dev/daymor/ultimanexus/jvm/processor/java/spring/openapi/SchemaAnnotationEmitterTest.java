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

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SchemaAnnotationEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaAnnotationEmitterTest {

    /** Source description fixture reused across the description-bearing tests. */
    private static final String DESCRIPTION = "Free-form label.";

    /** Source example payload fixture reused across the example-bearing tests. */
    private static final String EXAMPLE = "marketing";

    /** Rendered fragment matched against the {@code @Schema(description=...)} payload. */
    private static final String RENDERED_DESCRIPTION = "description = \"" + DESCRIPTION + '"';

    /** Rendered fragment matched against the {@code @Schema(example=...)} payload. */
    private static final String RENDERED_EXAMPLE = "example = \"" + EXAMPLE + '"';

    @Test
    void shouldReturnNullWhenBothInputsAreNull() {

        assertThat(SchemaAnnotationEmitter.build(null, null)).isNull();
    }

    @Test
    void shouldReturnNullWhenBothInputsAreBlank() {

        assertThat(SchemaAnnotationEmitter.build("  ", "\n\t")).isNull();
    }

    @Test
    void shouldEmitDescriptionOnlyWhenExampleAbsent() {

        final AnnotationSpec spec = SchemaAnnotationEmitter.build(DESCRIPTION, null);

        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains(RENDERED_DESCRIPTION);
        assertThat(rendered).doesNotContain("example");
    }

    @Test
    void shouldEmitExampleOnlyWhenDescriptionAbsent() {

        final AnnotationSpec spec = SchemaAnnotationEmitter.build("", EXAMPLE);

        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains(RENDERED_EXAMPLE);
        assertThat(rendered).doesNotContain("description");
    }

    @Test
    void shouldEmitBothDescriptionAndExampleWhenBothProvided() {

        final AnnotationSpec spec = SchemaAnnotationEmitter.build(DESCRIPTION, EXAMPLE);

        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains(RENDERED_DESCRIPTION);
        assertThat(rendered).contains(RENDERED_EXAMPLE);
    }

    @Test
    void shouldReferenceSwaggerSchemaType() {

        final AnnotationSpec spec = SchemaAnnotationEmitter.build("text", null);

        assertThat(spec).isNotNull();
        assertThat(spec.type).isEqualTo(SpringOpenApiClassNames.SCHEMA);
    }
}
