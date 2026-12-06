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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link BulkRequestParser#parsePatchEnvelope},
 * verifying envelope shape validation, per-strategy item dispatch,
 * and {@code MERGE_DTO} rejection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkRequestParserPatchEnvelopeTest {

    /** Envelope sentinel — the deserializer is stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    /** First sample target id used by tests. */
    private static final String TARGET_ID_FIRST = "uuid-1";

    /** Second sample target id used by tests. */
    private static final String TARGET_ID_SECOND = "uuid-2";

    /** Common merge-patch field name. */
    private static final String NAME_FIELD = "name";

    /** Common merge-patch value. */
    private static final String NAME_VALUE = "Acme";

    /** JSON Pointer used in JSON-Patch operations. */
    private static final String NAME_PATH = "/name";

    /** Items envelope key. */
    private static final String ITEMS = "items";

    /** Per-item id key. */
    private static final String ID = "id";

    /** Per-item patch key. */
    private static final String PATCH = "patch";

    /** Diagnostic prefix used in many error-message assertions. */
    private static final String ITEM_PREFIX = "PATCH_ALL envelope items[";

    /** Sample client identifier reused across multiple tests. */
    private static final String CLIENT_ID_FIRST = "ref-1";

    /** {@code strategy} envelope-field key. */
    private static final String STRATEGY_KEY = "strategy";

    /** {@code clientIds} envelope-field key. */
    private static final String CLIENT_IDS_KEY = "clientIds";

    /** {@code strictHandling} envelope-field key. */
    private static final String STRICT_HANDLING_KEY = "strictHandling";

    /** Diagnostic fragment naming the quoted {@code items} field in error messages. */
    private static final String ITEMS_FIELD_NAME = "'items'";

    /** Diagnostic fragment naming the quoted {@code clientIds} field in error messages. */
    private static final String CLIENT_IDS_FIELD_NAME = "'clientIds'";

    /** Diagnostic fragment naming the quoted {@code strategy} field in error messages. */
    private static final String STRATEGY_FIELD_NAME = "'strategy'";

    /** Diagnostic fragment naming the quoted {@code strictHandling} field in error messages. */
    private static final String STRICT_HANDLING_FIELD_NAME = "'strictHandling'";

    /** Diagnostic substring asserting the deserialiser yielded the wrong shape. */
    private static final String EXPECTED_JSON_OBJECT = "JSON object";

    /** Diagnostic substring asserting that a primitive field must be a string. */
    private static final String EXPECTED_JSON_STRING = "JSON string";

    /** Diagnostic substring asserting that an array field must be a JSON array. */
    private static final String EXPECTED_JSON_ARRAY = "JSON array";

    /** Diagnostic substring asserting that a flag field must be a boolean. */
    private static final String EXPECTED_JSON_BOOLEAN = "JSON boolean";

    /** Reusable bad-shape sentinel string for envelope fields expected to be arrays. */
    private static final String NON_ARRAY_SENTINEL = "not-an-array";

    /** Magic-number-free integer used as a non-string clientIds element. */
    private static final int NON_STRING_CLIENT_ID_VALUE = 123;

    /** Magic-number-free integer used as a non-string strategy field value. */
    private static final int NON_STRING_STRATEGY_VALUE = 7;

    /** Diagnostic fragment marking the first item's patch field in error assertions. */
    private static final String FIRST_ITEM_PATCH_FRAGMENT = "0].patch";

    /** Parser under test — stateless. */
    private final BulkRequestParser parser = new BulkRequestParser();

    private static Map<String, @Nullable Object> envelope(final List<Map<String, @Nullable Object>> items) {

        final Map<String, @Nullable Object> root = new LinkedHashMap<>();
        root.put(ITEMS, items);
        return root;
    }

    private static Map<String, @Nullable Object> mergePatchItem(
        final Object id, final String fieldName, @Nullable final Object value) {

        final Map<String, @Nullable Object> item = new LinkedHashMap<>();
        item.put(ID, id);

        final Map<String, @Nullable Object> patchObject = new LinkedHashMap<>();
        patchObject.put(fieldName, value);
        item.put(PATCH, patchObject);

        return item;
    }

    private static Map<String, @Nullable Object> jsonPatchItem(final Object id, final List<?> operations) {

        final Map<String, @Nullable Object> item = new LinkedHashMap<>();
        item.put(ID, id);
        item.put(PATCH, operations);
        return item;
    }

    private static Map<String, Object> replaceOperation(final String path, final Object value) {

        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("op", "replace");
        entry.put("path", path);
        entry.put("value", value);
        return entry;
    }

    @Nested
    class HappyPathTests {

        @Test
        void shouldParseTwoMergePatchItemsInOrder() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE),
                    mergePatchItem(TARGET_ID_SECOND, NAME_FIELD, null)));

            final BodyDeserializer deserializer = StubBodyDeserializer.returning(root);

            final PatchAllEnvelope result = parser.parsePatchEnvelope(BODY, deserializer, PatchStrategy.MERGE_PATCH);

            assertThat(result.targetIds()).containsExactly(TARGET_ID_FIRST, TARGET_ID_SECOND);
            assertThat(result.request().items()).hasSize(2);
            assertThat(result.request().items().get(0)).isInstanceOfSatisfying(MergePatch.class,
                mergePatch -> assertThat(mergePatch.fields()).containsEntry(NAME_FIELD, NAME_VALUE));
            assertThat(result.request().items().get(1)).isInstanceOfSatisfying(MergePatch.class,
                mergePatch -> assertThat(mergePatch.fields()).containsEntry(NAME_FIELD, null));
        }

        @Test
        void shouldParseTwoJsonPatchItemsInOrder() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(jsonPatchItem(TARGET_ID_FIRST, List.of(replaceOperation(NAME_PATH, NAME_VALUE))),
                    jsonPatchItem(TARGET_ID_SECOND, List.of(replaceOperation(NAME_PATH, "Other")))));

            final BodyDeserializer deserializer = StubBodyDeserializer.returning(root);

            final PatchAllEnvelope result = parser.parsePatchEnvelope(BODY, deserializer, PatchStrategy.JSON_PATCH);

            assertThat(result.targetIds()).containsExactly(TARGET_ID_FIRST, TARGET_ID_SECOND);
            assertThat(result.request().items()).hasSize(2);
            assertThat(result.request().items().get(0)).isInstanceOfSatisfying(JsonPatch.class,
                jsonPatch -> assertThat(jsonPatch.operations())
                    .containsExactly(JsonPatchOperation.replace(NAME_PATH, NAME_VALUE)));
        }

        @Test
        void shouldPropagateClientIdsAndStrategy() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE)));
            root.put(CLIENT_IDS_KEY, List.of(CLIENT_ID_FIRST));
            root.put(STRATEGY_KEY, "all-or-nothing");
            root.put(STRICT_HANDLING_KEY, Boolean.TRUE);

            final BodyDeserializer deserializer = StubBodyDeserializer.returning(root);

            final PatchAllEnvelope result = parser.parsePatchEnvelope(BODY, deserializer, PatchStrategy.MERGE_PATCH);

            assertThat(result.request().clientIds()).containsExactly(CLIENT_ID_FIRST);
            assertThat(result.request().strategyOverride()).isNotNull();
            assertThat(result.request().strictHandling()).isEqualTo(Boolean.TRUE);
        }
    }

    @Nested
    class ValidationTests {

        @Test
        void shouldRejectEmptyBody() {

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> parser
                .parsePatchEnvelope(new byte[0], StubBodyDeserializer.returning(null), PatchStrategy.MERGE_PATCH))
                .withMessageContaining("Empty body");
        }

        @Test
        void shouldRejectMissingItemsField() {

            final Map<String, @Nullable Object> root = new LinkedHashMap<>();
            root.put(STRATEGY_KEY, "PARTIAL");

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEMS_FIELD_NAME);
        }

        @Test
        void shouldRejectItemMissingId() {

            final Map<String, @Nullable Object> item = new LinkedHashMap<>();
            final Map<String, @Nullable Object> patchObject = new LinkedHashMap<>();
            patchObject.put(NAME_FIELD, NAME_VALUE);
            item.put(PATCH, patchObject);

            final Map<String, @Nullable Object> root = envelope(List.of(item));

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEM_PREFIX + "0]")
                .withMessageContaining("'id'");
        }

        @Test
        void shouldRejectItemMissingPatch() {

            final Map<String, @Nullable Object> item = new LinkedHashMap<>();
            item.put(ID, TARGET_ID_FIRST);

            final Map<String, @Nullable Object> root = envelope(List.of(item));

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEM_PREFIX + "0]")
                .withMessageContaining("'patch'");
        }

        @Test
        void shouldRejectMergePatchItemThatIsArray() {

            final Map<String, @Nullable Object> item = new LinkedHashMap<>();
            item.put(ID, TARGET_ID_FIRST);
            item.put(PATCH, List.of(replaceOperation(NAME_PATH, NAME_VALUE)));

            final Map<String, @Nullable Object> root = envelope(List.of(item));

            assertThatExceptionOfType(InvalidPatchOperationException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEM_PREFIX + FIRST_ITEM_PATCH_FRAGMENT)
                .withMessageContaining("merge-patch");
        }

        @Test
        void shouldRejectJsonPatchItemThatIsObject() {

            final Map<String, @Nullable Object> item = new LinkedHashMap<>();
            item.put(ID, TARGET_ID_FIRST);
            final Map<String, @Nullable Object> patchObject = new LinkedHashMap<>();
            patchObject.put(NAME_FIELD, NAME_VALUE);
            item.put(PATCH, patchObject);

            final Map<String, @Nullable Object> root = envelope(List.of(item));

            assertThatExceptionOfType(InvalidPatchOperationException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.JSON_PATCH))
                .withMessageContaining(ITEM_PREFIX + FIRST_ITEM_PATCH_FRAGMENT)
                .withMessageContaining("json-patch");
        }
    }

    @Nested
    class StrategyTests {

        @Test
        void shouldRejectMergeDtoStrategy() {

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(null), PatchStrategy.MERGE_DTO))
                .withMessageContaining("MERGE_DTO");
        }
    }

    @Nested
    class EnvelopeShapeTests {

        @Test
        void shouldRejectEnvelopeWhenItemsFieldIsNotArray() {

            final Map<String, @Nullable Object> root = new LinkedHashMap<>();
            root.put(ITEMS, NON_ARRAY_SENTINEL);

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEMS_FIELD_NAME);
        }

        @Test
        void shouldRejectEnvelopeWhenItemElementIsNotObject() {

            final List<Object> items = new ArrayList<>();
            items.add("scalar-not-object");
            final Map<String, @Nullable Object> root = new LinkedHashMap<>();
            root.put(ITEMS, items);

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(ITEM_PREFIX + "0]")
                .withMessageContaining(EXPECTED_JSON_OBJECT);
        }

        @Test
        void shouldRejectEnvelopeWhenClientIdsIsNotArray() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE)));
            root.put(CLIENT_IDS_KEY, NON_ARRAY_SENTINEL);

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(CLIENT_IDS_FIELD_NAME)
                .withMessageContaining(EXPECTED_JSON_ARRAY);
        }

        @Test
        void shouldRejectEnvelopeWhenClientIdsElementIsNotString() {

            final List<Object> mixedClientIds = new ArrayList<>();
            mixedClientIds.add(NON_STRING_CLIENT_ID_VALUE);
            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE)));
            root.put(CLIENT_IDS_KEY, mixedClientIds);

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(CLIENT_IDS_FIELD_NAME)
                .withMessageContaining(EXPECTED_JSON_STRING);
        }

        @Test
        void shouldRejectEnvelopeWhenStrategyFieldIsNotString() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE)));
            root.put(STRATEGY_KEY, NON_STRING_STRATEGY_VALUE);

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(STRATEGY_FIELD_NAME)
                .withMessageContaining(EXPECTED_JSON_STRING);
        }

        @Test
        void shouldRejectEnvelopeWhenStrictHandlingFieldIsNotBoolean() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE)));
            root.put(STRICT_HANDLING_KEY, "yes");

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(STRICT_HANDLING_FIELD_NAME)
                .withMessageContaining(EXPECTED_JSON_BOOLEAN);
        }

        @Test
        void shouldRejectEnvelopeWhenClientIdsSizeDiffersFromItems() {

            final Map<String, @Nullable Object> root
                = envelope(List.of(mergePatchItem(TARGET_ID_FIRST, NAME_FIELD, NAME_VALUE),
                    mergePatchItem(TARGET_ID_SECOND, NAME_FIELD, NAME_VALUE)));
            root.put(CLIENT_IDS_KEY, List.of(CLIENT_ID_FIRST));

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(
                () -> parser.parsePatchEnvelope(BODY, StubBodyDeserializer.returning(root), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(CLIENT_IDS_KEY);
        }

        @Test
        void shouldRejectEnvelopeWhenDeserializerYieldsNonMap() {

            assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> parser.parsePatchEnvelope(BODY,
                StubBodyDeserializer.returning(List.of()), PatchStrategy.MERGE_PATCH))
                .withMessageContaining(EXPECTED_JSON_OBJECT);
        }

        @Test
        void shouldRejectEnvelopeWhenDeserializerThrowsIoException() {

            final BodyDeserializer throwing = new BodyDeserializer() {

                @Override
                public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {

                    throw new IOException("simulated parse failure");
                }
            };

            assertThatExceptionOfType(InvalidInputException.class)
                .isThrownBy(() -> parser.parsePatchEnvelope(BODY, throwing, PatchStrategy.MERGE_PATCH))
                .withMessageContaining("envelope body");
        }
    }
}
