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

import io.grpc.Status;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Unit tests for {@link GrpcBusinessKeyCodec}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcBusinessKeyCodecTest {

    /** The request field every case decodes. */
    private static final String FIELD = "tenant_ref";

    @Test
    void shouldDecodeTheCarriedText() {

        final UUID expected = UUID.randomUUID();

        assertThat(GrpcBusinessKeyCodec.parse(FIELD, expected.toString(), UUID::fromString)).isEqualTo(expected);
    }

    @Test
    void shouldRefuseUnsetFieldNamingIt() {

        assertThatThrownBy(() -> GrpcBusinessKeyCodec.parse(FIELD, "", UUID::fromString))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(FIELD);
    }

    @Test
    void shouldRefuseMalformedValueNamingFieldAndKeepingCause() {

        assertThatThrownBy(() -> GrpcBusinessKeyCodec.parse(FIELD, "not-a-uuid", UUID::fromString))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(FIELD)
            .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldClassifyMalformedValueAsInvalidArgument() {

        final Throwable failure = catchThrowable(() -> GrpcBusinessKeyCodec.parse(FIELD, "x", UUID::fromString));

        // INVALID_ARGUMENT, not the opaque INTERNAL an unclassified exception would report.
        assertThat(GrpcErrorMapper.toStatusException(failure).getStatus().getCode())
            .isEqualTo(Status.Code.INVALID_ARGUMENT);
    }
}
