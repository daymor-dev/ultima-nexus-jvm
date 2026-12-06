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
 * Unit tests for {@link IdempotencyKeyParameterEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdempotencyKeyParameterEmitterTest {

    @Test
    void shouldEmitHeaderInParameterDocumentingIdempotencyKey() {

        final AnnotationSpec spec = IdempotencyKeyParameterEmitter.build();

        final String rendered = spec.toString();
        assertThat(rendered).contains("name = \"Idempotency-Key\"");
        assertThat(rendered).contains("ParameterIn.HEADER");
        assertThat(rendered).contains("required = false");
        assertThat(rendered).contains("draft-ietf-httpapi-idempotency-key-header-07");
    }
}
