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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that an identifier survives the round trip through the text a
 * protobuf message carries it as, whatever the entity's key type.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcIdCodecTest {

    /** The numeric identifier the long-keyed case round-trips. */
    private static final long NUMERIC_ID = 42L;

    /** The identifier of an entity keyed by free text. */
    private static final String TEXT_ID = "order-7";

    /** Text that parses as no supported identifier type. */
    private static final String MALFORMED = "not-a-uuid";

    @Test
    void shouldDecodeTheUuidWhenTheEntityIsKeyedByOne() {

        final UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

        final UUID decoded = GrpcIdCodec.decode(id.toString(), UUID.class);

        assertThat(decoded).isEqualTo(id);
    }

    @Test
    void shouldDecodeTheLongWhenTheEntityIsKeyedByOne() {

        final Long decoded = GrpcIdCodec.decode(String.valueOf(NUMERIC_ID), Long.class);

        assertThat(decoded).isEqualTo(NUMERIC_ID);
    }

    @Test
    void shouldKeepTheTextWhenTheEntityIsKeyedByFreeText() {

        final String decoded = GrpcIdCodec.decode(TEXT_ID, String.class);

        assertThat(decoded).isEqualTo(TEXT_ID);
    }

    @Test
    void shouldRejectAsInvalidInputWhenTheTextDoesNotParse() {

        assertThatThrownBy(() -> GrpcIdCodec.decode(MALFORMED, UUID.class)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(MALFORMED);
    }

    @Test
    void shouldRejectAsInvalidInputWhenTheIdentifierIsAbsent() {

        assertThatThrownBy(() -> GrpcIdCodec.decode("", UUID.class)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldEncodeAnAbsentIdentifierAsEmptyWhenProtobufHasNoNull() {

        assertThat(GrpcIdCodec.encode(null)).isEmpty();
    }

    @Test
    void shouldEncodeAnIdentifierAsItsCanonicalTextWhenPresent() {

        final UUID id = UUID.randomUUID();

        assertThat(GrpcIdCodec.encode(id)).isEqualTo(id.toString());
    }
}
