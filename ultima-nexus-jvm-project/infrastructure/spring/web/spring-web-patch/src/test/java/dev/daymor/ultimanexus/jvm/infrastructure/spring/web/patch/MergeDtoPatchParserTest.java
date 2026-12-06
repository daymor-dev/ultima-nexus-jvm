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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link MergeDtoPatchParser} verifying typed-DTO
 * dispatch, empty-body rejection, and IO-error wrapping.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MergeDtoPatchParserTest {

    /** Sample partial-DTO instance used as the deserialization target. */
    private static final SamplePartial PARTIAL = new SamplePartial("Acme Renamed");

    /** Empty body sentinel reused across tests. */
    private static final byte[] EMPTY_BODY = new byte[0];

    /** Non-empty body sentinel — content irrelevant; the deserializer is stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    private static MergeDtoPatchParser<SamplePartial> parser(final BodyDeserializer deserializer) {

        return new MergeDtoPatchParser<>(deserializer, SamplePartial.class);
    }

    @Nested
    class StrategyTests {

        @Test
        void shouldExposeMergeDtoStrategy() {

            assertThat(parser(StubBodyDeserializer.returning(PARTIAL)).strategy()).isEqualTo(PatchStrategy.MERGE_DTO);
        }
    }

    @Nested
    class ParseTests {

        @Test
        void shouldWrapDeserializedPartialInMergeDtoPatch() {

            final MergeDtoPatch<SamplePartial> patch = parser(StubBodyDeserializer.returning(PARTIAL)).parse(BODY);

            assertThat(patch.partial()).isSameAs(PARTIAL);
        }

        @Test
        void shouldRejectEmptyBody() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(PARTIAL)).parse(EMPTY_BODY))
                .withMessageContaining("Empty");
        }

        @Test
        void shouldWrapDeserializerIoExceptions() {

            final BodyDeserializer failing = new BodyDeserializer() {

                @Override
                public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {

                    throw new IOException("malformed JSON");
                }
            };

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(failing).parse(BODY))
                .withMessageContaining("Failed to parse partial-DTO")
                .withCauseInstanceOf(IOException.class);
        }
    }

    /**
     * Minimal partial-DTO record used as the deserialization target.
     *
     * @param name the {@code name} component.
     */
    record SamplePartial(String name) {}
}
