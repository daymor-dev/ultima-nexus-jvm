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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqTestFields#addTo(TypeSpec.Builder, boolean, ClassName)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqTestFieldsTest {

    /** The field the seed is mapped through. */
    private static final String SEED_MAPPER = "seedEntityMapper";

    /** The entity mapper the seed crosses. */
    private static final ClassName MAPPER = ClassName.get("test.model", "MooringEntityMapper");

    private static List<String> fieldNames(final boolean jooq, @Nullable final ClassName mapper) {

        final TypeSpec.Builder type = TypeSpec.classBuilder("MooringFT");
        JooqTestFields.addTo(type, jooq, mapper);
        return type.build().fieldSpecs.stream().map(field -> field.name).toList();
    }

    @Test
    @DisplayName("Should add the DSL context and the seed mapper for a jOOQ entity with a distinct model")
    void shouldAddDslAndMapperWhenJooqWithMapper() {

        assertThat(fieldNames(true, MAPPER)).containsExactly("dsl", SEED_MAPPER);
    }

    @Test
    @DisplayName("Should add only the seed mapper for a JDBC entity with a distinct model")
    void shouldAddOnlyMapperWhenNotJooqWithMapper() {

        assertThat(fieldNames(false, MAPPER)).containsExactly(SEED_MAPPER);
    }

    @Test
    @DisplayName("Should add nothing when the store is not jOOQ and the model is the entity")
    void shouldAddNothingWhenNotJooqAndNoMapper() {

        assertThat(fieldNames(false, null)).isEmpty();
    }
}
