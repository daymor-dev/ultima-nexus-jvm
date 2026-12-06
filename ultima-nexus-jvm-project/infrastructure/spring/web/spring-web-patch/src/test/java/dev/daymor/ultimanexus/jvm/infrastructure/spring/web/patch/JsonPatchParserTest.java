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
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation.Op;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link JsonPatchParser} verifying RFC 6902 §4
 * structural validation across every verb plus operation-count
 * cap enforcement.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonPatchParserTest {

    /** JSON object key for the operation verb. */
    private static final String OP_FIELD = "op";

    /** JSON object key for the operation target pointer. */
    private static final String PATH_FIELD = "path";

    /** JSON object key for the source pointer ({@code move} / {@code copy}). */
    private static final String FROM_FIELD = "from";

    /** JSON object key for the operand value ({@code add} / {@code replace} / {@code test}). */
    private static final String VALUE_FIELD = "value";

    /** {@code add} verb literal. */
    private static final String OP_ADD = "add";

    /** {@code remove} verb literal. */
    private static final String OP_REMOVE = "remove";

    /** {@code replace} verb literal. */
    private static final String OP_REPLACE = "replace";

    /** {@code move} verb literal. */
    private static final String OP_MOVE = "move";

    /** {@code copy} verb literal. */
    private static final String OP_COPY = "copy";

    /** Common JSON Pointer used by the tests. */
    private static final String NAME_PATH = "/name";

    /** Second pointer used by move/copy tests. */
    private static final String OLD_PATH = "/oldName";

    /** Sample value used for add/replace/test bodies. */
    private static final String NAME_VALUE = "Acme";

    /** Body sentinel — content irrelevant; the deserializer is stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    /** Cap used by {@link CapTests}. */
    private static final int OPERATION_CAP = 2;

    /** Diagnostic fragment shared across cap-violation message assertions. */
    private static final String CAP_EXCEEDED_FRAGMENT = "exceeds the cap of " + OPERATION_CAP;

    /** Sample malformed entry shared across "not an object" tests. */
    private static final String MALFORMED_ENTRY = "not-an-object";

    /** Diagnostic fragment shared across "not an object" assertions. */
    private static final String OBJECT_REQUIRED_FRAGMENT = "must be a JSON object";

    private static JsonPatchParser parser(final BodyDeserializer deserializer) {

        return new JsonPatchParser(deserializer);
    }

    private static Map<String, Object> operationMap(
        final String op, final String path, @Nullable final Object from, @Nullable final Object value) {

        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put(OP_FIELD, op);
        entry.put(PATH_FIELD, path);

        if (from != null) {

            entry.put(FROM_FIELD, from);
        }

        if (value != null) {

            entry.put(VALUE_FIELD, value);
        }

        return entry;
    }

    @Nested
    class StrategyTests {

        @Test
        void shouldExposeJsonPatchStrategy() {

            assertThat(parser(StubBodyDeserializer.returning(List.of())).strategy())
                .isEqualTo(PatchStrategy.JSON_PATCH);
        }
    }

    @Nested
    class ParseTests {

        @Test
        void shouldReturnSharedEmptyOnEmptyBody() {

            final JsonPatch patch = parser(StubBodyDeserializer.returning(List.of())).parse(new byte[0]);

            assertThat(patch.operations()).isEmpty();
        }

        @Test
        void shouldBuildAddOperation() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE))))
                    .parse(BODY);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.add(NAME_PATH, NAME_VALUE));
        }

        @Test
        void shouldBuildRemoveOperation() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap(OP_REMOVE, NAME_PATH, null, null))))
                    .parse(BODY);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.remove(NAME_PATH));
        }

        @Test
        void shouldBuildReplaceOperation() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap(OP_REPLACE, NAME_PATH, null, NAME_VALUE))))
                    .parse(BODY);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.replace(NAME_PATH, NAME_VALUE));
        }

        @Test
        void shouldBuildMoveOperationWithFromAndPath() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap(OP_MOVE, NAME_PATH, OLD_PATH, null))))
                    .parse(BODY);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.move(OLD_PATH, NAME_PATH));
        }

        @Test
        void shouldBuildCopyOperationWithFromAndPath() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap(OP_COPY, NAME_PATH, OLD_PATH, null))))
                    .parse(BODY);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.copy(OLD_PATH, NAME_PATH));
        }

        @Test
        void shouldNormaliseVerbCase() {

            final JsonPatch patch
                = parser(StubBodyDeserializer.returning(List.of(operationMap("REPLACE", NAME_PATH, null, NAME_VALUE))))
                    .parse(BODY);

            assertThat(patch.operations())
                .containsExactly(new JsonPatchOperation(Op.REPLACE, NAME_PATH, null, NAME_VALUE));
        }
    }

    @Nested
    class ValidationTests {

        @Test
        void shouldRejectBodyThatIsNotAnArray() {

            final BodyDeserializer mapDeserializer = new BodyDeserializer() {

                @Override
                public <T> T deserialize(final byte[] body, final Class<T> type) {

                    throw new ClassCastException("got an object, expected a list");
                }
            };

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(mapDeserializer).parse(BODY))
                .withMessageContaining("must be a JSON array");
        }

        @Test
        void shouldRejectNonObjectOperationElementInParse() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(MALFORMED_ENTRY))).parse(BODY))
                .withMessageContaining(OBJECT_REQUIRED_FRAGMENT);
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
                .withCauseInstanceOf(IOException.class);
        }

        @Test
        void shouldRejectNonObjectOperationElement() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(MALFORMED_ENTRY))).parse(BODY))
                .withMessageContaining(OBJECT_REQUIRED_FRAGMENT);
        }

        @Test
        void shouldRejectMissingOpField() {

            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put(PATH_FIELD, NAME_PATH);

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(entry))).parse(BODY))
                .withMessageContaining("missing required string field 'op'");
        }

        @Test
        void shouldRejectUnknownOpVerb() {

            assertThatExceptionOfType(InvalidPatchOperationException.class).isThrownBy(
                () -> parser(StubBodyDeserializer.returning(List.of(operationMap("invalid", NAME_PATH, null, null))))
                    .parse(BODY))
                .withMessageContaining("unknown 'op' verb: invalid");
        }

        @Test
        void shouldRejectMissingPathField() {

            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put(OP_FIELD, OP_REMOVE);

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(entry))).parse(BODY))
                .withMessageContaining("missing required string field 'path'");
        }

        @Test
        void shouldRejectAddWithoutValue() {

            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put(OP_FIELD, OP_ADD);
            entry.put(PATH_FIELD, NAME_PATH);

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(entry))).parse(BODY))
                .withMessageContaining("missing required field 'value'");
        }

        @Test
        void shouldRejectAddCarryingFromField() {

            assertThatExceptionOfType(InvalidPatchOperationException.class).isThrownBy(() -> parser(
                StubBodyDeserializer.returning(List.of(operationMap(OP_ADD, NAME_PATH, OLD_PATH, NAME_VALUE))))
                .parse(BODY)).withMessageContaining("must not carry a 'from' field");
        }

        @Test
        void shouldRejectRemoveCarryingValueField() {

            assertThatExceptionOfType(InvalidPatchOperationException.class).isThrownBy(() -> parser(
                StubBodyDeserializer.returning(List.of(operationMap(OP_REMOVE, NAME_PATH, null, NAME_VALUE))))
                .parse(BODY)).withMessageContaining("must not carry a 'value' field");
        }

        @Test
        void shouldRejectMoveWithoutFrom() {

            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put(OP_FIELD, OP_MOVE);
            entry.put(PATH_FIELD, NAME_PATH);

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(List.of(entry))).parse(BODY))
                .withMessageContaining("missing required string field 'from'");
        }
    }

    @Nested
    class CapTests {

        @Test
        void shouldRejectOperationCountAboveCap() {

            final List<Map<String, Object>> operations = List.of(operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE),
                operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE), operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE));

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(
                    () -> new JsonPatchParser(StubBodyDeserializer.returning(operations), OPERATION_CAP).parse(BODY))
                .withMessageContaining(CAP_EXCEEDED_FRAGMENT);
        }

        @Test
        void shouldAcceptOperationCountAtCap() {

            final List<Map<String, Object>> operations = List.of(operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE),
                operationMap(OP_REMOVE, NAME_PATH, null, null));

            final JsonPatch patch
                = new JsonPatchParser(StubBodyDeserializer.returning(operations), OPERATION_CAP).parse(BODY);

            assertThat(patch.operations()).hasSize(OPERATION_CAP);
        }
    }

    @Nested
    class FromListTests {

        @Test
        void shouldReturnSharedEmptyForEmptyList() {

            final JsonPatch patch = parser(StubBodyDeserializer.returning(null)).fromList(List.of());

            assertThat(patch.operations()).isEmpty();
        }

        @Test
        void shouldBuildPatchFromAlreadyDeserializedOperationList() {

            final List<Map<String, Object>> operations = List.of(operationMap(OP_REPLACE, NAME_PATH, null, NAME_VALUE));

            final JsonPatch patch = parser(StubBodyDeserializer.returning(null)).fromList(operations);

            assertThat(patch.operations()).containsExactly(JsonPatchOperation.replace(NAME_PATH, NAME_VALUE));
        }

        @Test
        void shouldEnforceOperationCountCapOnFromList() {

            final List<Map<String, Object>> operations = List.of(operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE),
                operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE), operationMap(OP_ADD, NAME_PATH, null, NAME_VALUE));

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(
                    () -> new JsonPatchParser(StubBodyDeserializer.returning(null), OPERATION_CAP).fromList(operations))
                .withMessageContaining(CAP_EXCEEDED_FRAGMENT);
        }

        @Test
        void shouldRejectMalformedOperationInFromList() {

            assertThatExceptionOfType(InvalidPatchOperationException.class)
                .isThrownBy(() -> parser(StubBodyDeserializer.returning(null)).fromList(List.of(MALFORMED_ENTRY)))
                .withMessageContaining(OBJECT_REQUIRED_FRAGMENT);
        }
    }
}
