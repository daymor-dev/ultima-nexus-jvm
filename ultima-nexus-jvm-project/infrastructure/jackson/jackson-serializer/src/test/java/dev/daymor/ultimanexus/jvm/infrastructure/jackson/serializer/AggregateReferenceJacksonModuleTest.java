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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AggregateReferenceJacksonModule}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateReferenceJacksonModuleTest {

    /** The JSON of a holder whose reference carries the id given to {@code formatted}. */
    private static final String HOLDER_JSON = "{\"reference\":{\"id\":\"%s\"}}";

    /** The id the numeric reference carries. */
    private static final long NUMERIC_ID = 7L;

    /** A mapper with the module under test. */
    private final JsonMapper mapper = JsonMapper.builder().addModule(new AggregateReferenceJacksonModule()).build();

    @Test
    void shouldWriteReferenceAsObjectCarryingItsId() {

        final UUID id = UUID.randomUUID();

        assertThat(mapper.writeValueAsString(new Holder(AggregateReference.to(id))))
            .isEqualTo(HOLDER_JSON.formatted(id));
    }

    @Test
    void shouldReadReferenceIdIntoTheDeclaredIdType() {

        final UUID id = UUID.randomUUID();

        final Holder read = mapper.readValue(HOLDER_JSON.formatted(id), Holder.class);

        assertThat(read.reference()).isEqualTo(AggregateReference.to(id));
        assertThat(read.reference().getId()).isEqualTo(id);
    }

    @Test
    void shouldReadNumericIdIntoLong() {

        final LongHolder read = mapper.readValue("{\"reference\":{\"id\":7}}", LongHolder.class);

        assertThat(read.reference().getId()).isEqualTo(NUMERIC_ID);
    }

    @Test
    void shouldReadAbsentReferenceAsNull() {

        assertThat(mapper.readValue("{\"reference\":null}", Holder.class).reference()).isNull();
        assertThat(mapper.readValue("{}", Holder.class).reference()).isNull();
    }

    @Test
    void shouldRefuseReferenceWithoutId() {

        assertThatThrownBy(() -> mapper.readValue("{\"reference\":{}}", Holder.class))
            .isInstanceOf(MismatchedInputException.class);
    }

    /**
     * A bean holding a UUID reference.
     *
     * @param reference the reference.
     */
    record Holder(AggregateReference<Object, UUID> reference) {}

    /**
     * A bean holding a Long reference.
     *
     * @param reference the reference.
     */
    record LongHolder(AggregateReference<Object, Long> reference) {}
}
