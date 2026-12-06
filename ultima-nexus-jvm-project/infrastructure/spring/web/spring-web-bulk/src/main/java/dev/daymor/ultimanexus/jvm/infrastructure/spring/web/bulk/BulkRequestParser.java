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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser;

/**
 * Normalises the fields a controller already deserialized from the
 * {@code {"items":[…]}} / {@code {"ids":[…]}} bulk envelope into
 * the layer-neutral {@link BulkRequest}, and parses the per-target
 * {@code PATCH_ALL} envelope into a {@link PatchAllEnvelope}.
 *
 * <p>
 * The typed envelopes for {@code SAVE_ALL} / {@code UPDATE_ALL} /
 * {@code DELETE_ALL} are deserialized by Spring's
 * {@code HttpMessageConverter} into the generated
 * {@code {Entity}BulkRequest} record — a concrete type Jackson /
 * DSL-JSON handle without a generic-type hint — so the
 * {@link #toBulkRequest} entry-point never touches raw bytes; it only
 * normalises the deserialized fields: parsing the {@code strategy}
 * string into a {@link BulkStrategy} (case-insensitive,
 * hyphen-tolerant) and delegating the {@code clientIds}-size check
 * to {@link BulkRequest}'s canonical constructor, rewriting its
 * {@link IllegalArgumentException} into the framework's
 * {@link InvalidInputException} so the exception handler renders
 * HTTP 400 {@code application/problem+json}.
 * </p>
 *
 * <p>
 * The body-driven {@code PATCH_ALL} envelope is structurally distinct
 * because each item carries its own patch document — a per-item
 * JSON object (merge-patch) or JSON array (json-patch) — so a
 * generated typed record cannot encode it without losing the
 * raw-JSON content. {@link #parsePatchEnvelope} reads the body as
 * a tree and dispatches each item's {@code patch} field through
 * the strategy-specific factories ({@link MergePatchParser#fromMap}
 * or {@link JsonPatchParser#fromList}). The wire-format strategy is
 * resolved once from the request {@code Content-Type} (handled by
 * {@code PatchPayloadParser} in {@code spring-web-patch}); this parser
 * trusts the resolved strategy and only validates per-item shape
 * against it.
 * </p>
 *
 * {@snippet :
 *
 * BulkRequestParser parser = new BulkRequestParser();
 *
 * BulkRequest<CompanyInput> create
 *     = parser.toBulkRequest(deserializedItems, deserializedClientIds, "ALL_OR_NOTHING", Boolean.TRUE);
 *
 * PatchAllEnvelope envelope
 *     = parser.parsePatchEnvelope(httpBody, jacksonDeserializer, PatchStrategy.MERGE_PATCH, null);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkRequest
 * @see    PatchAllEnvelope
 * @since  0.9.0
 */
public final class BulkRequestParser {

    /** Envelope field carrying the per-item patch payloads. */
    private static final String ITEMS_FIELD = "items";

    /** Per-item field naming the target row's identifier. */
    private static final String ID_FIELD = "id";

    /** Per-item field carrying the merge-patch object or JSON-Patch array. */
    private static final String PATCH_FIELD = "patch";

    /** Envelope field carrying per-item client identifiers. */
    private static final String CLIENT_IDS_FIELD = "clientIds";

    /** Envelope field carrying the transaction-strategy override. */
    private static final String STRATEGY_FIELD = "strategy";

    /** Envelope field carrying the strict-handling flag. */
    private static final String STRICT_HANDLING_FIELD = "strictHandling";

    /** Diagnostic prefix shared across envelope-level error messages. */
    private static final String ENVELOPE_PREFIX = "PATCH_ALL envelope ";

    /** Diagnostic prefix shared across per-item error messages. */
    private static final String ITEM_PREFIX = ENVELOPE_PREFIX + "items[";

    /** Suffix shared by "missing required field" diagnostics. */
    private static final String MISSING_FIELD_SUFFIX = "] missing required field '";

    /** Suffix shared by "field is the wrong shape" diagnostics. */
    private static final String FIELD_PREFIX = ENVELOPE_PREFIX + "field '";

    /**
     * Normalises the deserialized envelope fields into a
     * {@link BulkRequest}.
     *
     * @param  <T>                   the item type — an input DTO
     *                               for create / replace, an
     *                               identifier value for
     *                               delete-by-IDs, or a typed
     *                               partial-DTO for the
     *                               {@code MERGE_DTO} bulk-PATCH
     *                               form.
     * @param  items                 the deserialized payload items;
     *                               never {@code null}, may be
     *                               empty.
     * @param  clientIds             the deserialized per-item stable
     *                               identifiers, or {@code null};
     *                               when non-null, must have the
     *                               same size as {@code items}.
     * @param  strategy              the {@code strategy} envelope
     *                               field — a {@link BulkStrategy}
     *                               name, or {@code null} to use the
     *                               configured default.
     * @param  strictHandling        the {@code strictHandling}
     *                               envelope field, or {@code null}.
     * @return                       the assembled request.
     * @throws InvalidInputException when {@code strategy} is not a
     *                               recognised {@link BulkStrategy}
     *                               name, or when {@code clientIds}
     *                               has a different size from
     *                               {@code items}.
     */
    public <T> BulkRequest<T> toBulkRequest(
        final List<T> items, @Nullable final List<String> clientIds, @Nullable final String strategy,
        @Nullable final Boolean strictHandling) {

        try {

            return new BulkRequest<>(items, clientIds, parseStrategy(strategy), strictHandling);
        } catch (final IllegalArgumentException cause) {

            throw new InvalidInputException(cause.getMessage(), cause);
        }
    }

    /**
     * Parses the body-driven {@code PATCH_ALL} envelope into a
     * {@link PatchAllEnvelope}: deserialises the body as a JSON
     * object, validates the envelope shape, then dispatches each
     * {@code items[i].patch} member through the strategy-specific
     * factory ({@link MergePatchParser#fromMap} for object-shaped
     * patches, {@link JsonPatchParser#fromList} for array-shaped
     * patches) selected from the resolved {@code Content-Type}.
     *
     * <p>
     * The envelope shape is:
     * </p>
     *
     * <pre>{@code
     * {
     *   "items": [
     *     {"id": "<target-id>", "patch": <merge-patch-object-or-json-patch-array>},
     *     ...
     *   ],
     *   "clientIds": [...optional, parallel-indexed],
     *   "strategy": "ALL_OR_NOTHING" | "PARTIAL" | "BEST_EFFORT" (optional),
     *   "strictHandling": true | false (optional)
     * }
     * }</pre>
     *
     * @param  body                              the raw HTTP body
     *                                           bytes; never empty.
     * @param  deserializer                      the serializer-agnostic
     *                                           body deserializer.
     * @param  resolvedStrategy                  the wire-format strategy
     *                                           resolved by the
     *                                           caller from the
     *                                           {@code Content-Type}
     *                                           header.
     * @return                                   the parsed envelope.
     * @throws InvalidInputException             when the envelope is
     *                                           malformed (missing
     *                                           items, mismatched
     *                                           lengths, …).
     * @throws InvalidPatchOperationException    when a per-item patch
     *                                           document violates its
     *                                           strategy's structural
     *                                           contract.
     * @throws UnsupportedPatchStrategyException when
     *                                           {@code resolvedStrategy}
     *                                           is {@link PatchStrategy#MERGE_DTO}
     *                                           — the typed
     *                                           partial-DTO bulk
     *                                           envelope shape is
     *                                           not yet generated by
     *                                           the code generator,
     *                                           so this wire format
     *                                           is rejected with
     *                                           HTTP 415 under
     *                                           {@code PATCH_ALL}.
     *                                           The framework's
     *                                           single-row PATCH
     *                                           surface continues to
     *                                           accept
     *                                           {@code MERGE_DTO}.
     */
    public PatchAllEnvelope parsePatchEnvelope(
        final byte[] body, final BodyDeserializer deserializer, final PatchStrategy resolvedStrategy) {

        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(deserializer, "deserializer");
        Objects.requireNonNull(resolvedStrategy, "resolvedStrategy");

        if (resolvedStrategy == PatchStrategy.MERGE_DTO) {

            throw new UnsupportedPatchStrategyException(
                "Bulk PATCH does not accept application/json (MERGE_DTO) wire format yet — use"
                    + " application/merge-patch+json or application/json-patch+json under PATCH_ALL");
        }

        if (body.length == 0) {

            throw new InvalidInputException("Empty body for PATCH_ALL — envelope must carry an 'items' array");
        }

        final Map<String, @Nullable Object> envelope = deserializeEnvelope(body, deserializer);

        final List<?> rawItems = readRequiredArray(envelope, ITEMS_FIELD);
        final List<String> clientIds = readOptionalStringArray(envelope, CLIENT_IDS_FIELD).orElse(null);
        final String strategy = readOptionalString(envelope, STRATEGY_FIELD);
        final Boolean strictHandling = readOptionalBoolean(envelope, STRICT_HANDLING_FIELD).orElse(null);

        final List<Patch> patches = new ArrayList<>(rawItems.size());
        final List<Object> targetIds = new ArrayList<>(rawItems.size());

        final MergePatchParser mergePatchParser = new MergePatchParser(deserializer);
        final JsonPatchParser jsonPatchParser = new JsonPatchParser(deserializer);

        for (int index = 0; index < rawItems.size(); index++) {

            final Map<String, @Nullable Object> itemObject = requireItemObject(rawItems.get(index), index);
            targetIds.add(requireItemId(itemObject, index));
            patches.add(parseItemPatch(itemObject, index, resolvedStrategy, mergePatchParser, jsonPatchParser));
        }

        final BulkRequest<Patch> request = toBulkRequest(patches, clientIds, strategy, strictHandling);
        return new PatchAllEnvelope(request, targetIds);
    }

    @Nullable
    private static BulkStrategy parseStrategy(@Nullable final String strategy) {

        if (strategy == null || strategy.isBlank()) {

            return null;
        }
        final String normalised = strategy.trim().toUpperCase(Locale.ROOT).replace('-', '_');

        try {

            return BulkStrategy.valueOf(normalised);
        } catch (final IllegalArgumentException cause) {

            throw new InvalidInputException(
                "Unknown bulk strategy '" + strategy + "' (expected one of ALL_OR_NOTHING, PARTIAL, BEST_EFFORT)",
                cause);
        }
    }

    @SuppressWarnings("unchecked")
    private static
        Map<String, @Nullable Object> deserializeEnvelope(final byte[] body, final BodyDeserializer deserializer) {

        try {

            return (Map<String, @Nullable Object>) deserializer.deserialize(body, LinkedHashMap.class);
        } catch (final IOException cause) {

            throw new InvalidInputException("Failed to parse PATCH_ALL envelope body as a JSON object", cause);
        } catch (final ClassCastException cause) {

            throw new InvalidInputException("PATCH_ALL envelope must be a JSON object with string keys", cause);
        }
    }

    private static List<?> readRequiredArray(final Map<String, @Nullable Object> envelope, final String field) {

        final Object raw = envelope.get(field);

        if (!(raw instanceof final List<?> list)) {

            throw new InvalidInputException(ENVELOPE_PREFIX + "missing required array field '" + field + "'");
        }

        return list;
    }

    private static Optional<List<String>> readOptionalStringArray(
        final Map<String, @Nullable Object> envelope, final String field) {

        final Object raw = envelope.get(field);

        if (raw == null) {

            return Optional.empty();
        }

        if (!(raw instanceof final List<?> list)) {

            throw new InvalidInputException(FIELD_PREFIX + field + "' must be a JSON array");
        }

        final List<String> typed = new ArrayList<>(list.size());

        for (int index = 0; index < list.size(); index++) {

            final Object element = list.get(index);

            if (!(element instanceof final String value)) {

                throw new InvalidInputException(
                    FIELD_PREFIX + field + "' element at index " + index + " must be a JSON string");
            }
            typed.add(value);
        }

        return Optional.of(typed);
    }

    @Nullable
    private static String readOptionalString(final Map<String, @Nullable Object> envelope, final String field) {

        final Object raw = envelope.get(field);

        if (raw == null) {

            return null;
        }

        if (!(raw instanceof final String value)) {

            throw new InvalidInputException(FIELD_PREFIX + field + "' must be a JSON string");
        }

        return value;
    }

    private static
        Optional<Boolean> readOptionalBoolean(final Map<String, @Nullable Object> envelope, final String field) {

        final Object raw = envelope.get(field);

        if (raw == null) {

            return Optional.empty();
        }

        if (!(raw instanceof final Boolean value)) {

            throw new InvalidInputException(FIELD_PREFIX + field + "' must be a JSON boolean");
        }

        return Optional.of(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, @Nullable Object> requireItemObject(@Nullable final Object element, final int index) {

        if (!(element instanceof final Map<?, ?> object)) {

            throw new InvalidInputException(ITEM_PREFIX + index + "] must be a JSON object");
        }

        return (Map<String, @Nullable Object>) object;
    }

    private static Object requireItemId(final Map<String, @Nullable Object> itemObject, final int index) {

        final Object raw = itemObject.get(ID_FIELD);

        if (raw == null) {

            throw new InvalidInputException(ITEM_PREFIX + index + MISSING_FIELD_SUFFIX + ID_FIELD + "'");
        }

        return raw;
    }

    private static Patch parseItemPatch(
        final Map<String, @Nullable Object> itemObject, final int index, final PatchStrategy resolvedStrategy,
        final MergePatchParser mergePatchParser, final JsonPatchParser jsonPatchParser) {

        final Object rawPatch = itemObject.get(PATCH_FIELD);

        if (rawPatch == null) {

            throw new InvalidInputException(ITEM_PREFIX + index + MISSING_FIELD_SUFFIX + PATCH_FIELD + "'");
        }

        return switch (resolvedStrategy) {

            case MERGE_PATCH -> parseMergePatchItem(rawPatch, index, mergePatchParser);
            case JSON_PATCH -> parseJsonPatchItem(rawPatch, index, jsonPatchParser);
            case MERGE_DTO -> throw new UnsupportedPatchStrategyException(
                "PATCH_ALL does not yet support MERGE_DTO at " + ITEM_PREFIX + index + "]");
        };
    }

    @SuppressWarnings("unchecked")
    private static
        Patch parseMergePatchItem(final Object rawPatch, final int index, final MergePatchParser mergePatchParser) {

        if (!(rawPatch instanceof final Map<?, ?> object)) {

            throw new InvalidPatchOperationException(
                ITEM_PREFIX + index + "]." + PATCH_FIELD + " must be a JSON object for application/merge-patch+json");
        }

        return mergePatchParser.fromMap((Map<String, @Nullable Object>) object);
    }

    private static
        Patch parseJsonPatchItem(final Object rawPatch, final int index, final JsonPatchParser jsonPatchParser) {

        if (!(rawPatch instanceof final List<?> list)) {

            throw new InvalidPatchOperationException(
                ITEM_PREFIX + index + "]." + PATCH_FIELD + " must be a JSON array for application/json-patch+json");
        }

        return jsonPatchParser.fromList(list);
    }
}
