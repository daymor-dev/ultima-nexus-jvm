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
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link MergePatchParser} verifying RFC 7396
 * structural enforcement, empty-body handling, and order
 * preservation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MergePatchParserTest {

    /** Field name used to verify single-key payloads. */
    private static final String NAME_FIELD = "name";

    /** Second field used to verify insertion order. */
    private static final String DESCRIPTION_FIELD = "description";

    /** Sample value paired with {@link #NAME_FIELD}. */
    private static final String NAME_VALUE = "Acme";

    /** Body sentinel — content irrelevant; the deserializer is stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    private static MergePatchParser parser(final BodyDeserializer deserializer) {

        return new MergePatchParser(deserializer);
    }

    @Nested
    class StrategyTests {

        @Test
        void shouldExposeMergePatchStrategy() {

            assertThat(parser(StubBodyDeserializer.returning(new LinkedHashMap<>())).strategy())
                .isEqualTo(PatchStrategy.MERGE_PATCH);
        }
    }

    @Nested
    class ParseTests {

        @Test
        void shouldReturnSharedEmptyOnEmptyBody() {

            final MergePatch patch = parser(StubBodyDeserializer.returning(new LinkedHashMap<>())).parse(new byte[0]);

            assertThat(patch).isSameAs(MergePatch.empty());
        }

        @Test
        void shouldWrapDeserializedTreeInMergePatch() {

            final Map<String, @Nullable Object> tree = new LinkedHashMap<>();
            tree.put(DESCRIPTION_FIELD, null);
            tree.put(NAME_FIELD, NAME_VALUE);

            final MergePatch patch = parser(StubBodyDeserializer.returning(tree)).parse(BODY);

            assertThat(patch.fields()).containsEntry(DESCRIPTION_FIELD, null).containsEntry(NAME_FIELD, NAME_VALUE);
            assertThat(patch.fields().keySet()).containsExactly(DESCRIPTION_FIELD, NAME_FIELD);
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
                .withMessageContaining("application/merge-patch+json")
                .withCauseInstanceOf(IOException.class);
        }
    }

    @Nested
    class FromMapTests {

        @Test
        void shouldReturnSharedEmptyForEmptyMap() {

            final MergePatch patch = parser(StubBodyDeserializer.returning(null)).fromMap(new LinkedHashMap<>());

            assertThat(patch).isSameAs(MergePatch.empty());
        }

        @Test
        void shouldWrapAlreadyDeserializedTreePreservingOrder() {

            final Map<String, @Nullable Object> tree = new LinkedHashMap<>();
            tree.put(DESCRIPTION_FIELD, null);
            tree.put(NAME_FIELD, NAME_VALUE);

            final MergePatch patch = parser(StubBodyDeserializer.returning(null)).fromMap(tree);

            assertThat(patch.fields().keySet()).containsExactly(DESCRIPTION_FIELD, NAME_FIELD);
            assertThat(patch.fields()).containsEntry(DESCRIPTION_FIELD, null).containsEntry(NAME_FIELD, NAME_VALUE);
        }
    }
}
