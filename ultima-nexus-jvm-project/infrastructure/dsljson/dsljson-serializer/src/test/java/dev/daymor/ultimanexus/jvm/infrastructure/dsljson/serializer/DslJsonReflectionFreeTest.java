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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import com.dslplatform.json.CompiledJson;
import com.dslplatform.json.JsonWriter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a type carrying {@code @CompiledJson} is encoded by the
 * converter DSL-JSON's annotation processor generated at compile time,
 * rather than by reflective runtime analysis.
 *
 * <p>
 * The distinction cannot be observed from the JSON output: DSL-JSON
 * serialises a type with no generated converter just as correctly, by
 * silently falling back to reflection. Nothing fails, so a regression
 * that loses the generated converters — dropping the annotation
 * processor from a build, or dropping {@code includeServiceLoader()}
 * from the serializer — would be invisible in every other test. The only
 * observable difference is which writer DSL-JSON resolves, so that is
 * what these tests assert.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DslJsonSerializer
 * @since  0.9.0
 */
class DslJsonReflectionFreeTest {

    /** Package of DSL-JSON's reflective runtime analyzers. */
    private static final String RUNTIME_PACKAGE = "com.dslplatform.json.runtime";

    /** Arbitrary name component used by the round-trip assertion. */
    private static final String NAME = "parcel";

    /** Arbitrary quantity component used by the round-trip assertion. */
    private static final int QUANTITY = 7;

    @Test
    @DisplayName("An annotated type resolves to a generated converter, not a reflective runtime writer")
    void shouldResolveGeneratedConverterWhenTypeIsAnnotated() {

        final DslJsonSerializer serializer = new DslJsonSerializer();

        final JsonWriter.WriteObject<AnnotatedPayload> writer
            = serializer.getDslJson().tryFindWriter(AnnotatedPayload.class);

        assertThat(writer).isNotNull();
        assertThat(writer.getClass().getName()).doesNotStartWith(RUNTIME_PACKAGE)
            .contains("AnnotatedPayload_DslJsonConverter");
    }

    @Test
    @DisplayName("The generated converter round-trips the annotated type")
    void shouldRoundTripWhenTypeIsAnnotated() {

        final DslJsonSerializer serializer = new DslJsonSerializer();
        final AnnotatedPayload payload = new AnnotatedPayload(NAME, QUANTITY);

        final AnnotatedPayload result = serializer.deserialize(serializer.serialize(payload), AnnotatedPayload.class);

        assertThat(result).isNotNull();
        assertThat(result.name()).isEqualTo(NAME);
        assertThat(result.quantity()).isEqualTo(QUANTITY);
    }

    /**
     * A record standing in for a generated DTO — the framework's DTO
     * generator emits {@code @CompiledJson} on exactly this shape when
     * DSL-JSON is on the application's compile classpath.
     *
     * @param name     an arbitrary string component
     * @param quantity an arbitrary numeric component
     */
    @CompiledJson
    public record AnnotatedPayload(String name, int quantity) {

    }
}
