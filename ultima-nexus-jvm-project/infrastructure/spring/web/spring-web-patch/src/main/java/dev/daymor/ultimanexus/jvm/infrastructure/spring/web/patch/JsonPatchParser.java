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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatchOperation.Op;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Parser for the RFC 6902 JSON Patch wire format
 * ({@code application/json-patch+json}).
 *
 * <p>
 * Deserializes the HTTP body into a list of operation maps and
 * applies <a href="https://datatracker.ietf.org/doc/html/rfc6902#section-4">RFC 6902 §4</a>
 * structural validation to each entry before assembling the
 * {@link JsonPatch}:
 * </p>
 * <ul>
 * <li>Top-level payload must be a JSON array.</li>
 * <li>Each element must be a JSON object carrying the required
 * {@code op} and {@code path} members.</li>
 * <li>{@code op} must be a known verb ({@code add}, {@code remove},
 * {@code replace}, {@code move}, {@code copy}, {@code test} —
 * case-insensitive in deserialization, normalised to upper case
 * for the enum mapping).</li>
 * <li>{@code add}, {@code replace}, {@code test} require
 * {@code value}.</li>
 * <li>{@code move}, {@code copy} require {@code from}.</li>
 * <li>{@code remove} accepts neither {@code value} nor
 * {@code from}.</li>
 * <li>The optional global cap on operation count
 * ({@code maxOperationsPerRequest}) is enforced when greater
 * than zero.</li>
 * </ul>
 *
 * <p>
 * Per-field reachability ({@code pointerCheck = STRICT}) is
 * <strong>not</strong> the parser's concern — it requires the
 * per-entity field schema, which the generated
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier}
 * owns. The parser only enforces structural correctness that
 * holds for every entity.
 * </p>
 *
 * {@snippet :
 *
 * JsonPatch patch
 *     = parser.parse("[{\"op\":\"replace\",\"path\":\"/name\",\"value\":\"Acme\"}]".getBytes(StandardCharsets.UTF_8));
 *
 * // patch.operations() == [JsonPatchOperation(REPLACE, "/name", null, "Acme")]
 * }
 *
 * @author Malcolm Rozé
 * @see    JsonPatch
 * @see    JsonPatchOperation
 * @since  0.9.0
 */
public final class JsonPatchParser implements PatchParser<JsonPatch> {

    /** JSON object key for the operation verb. */
    private static final String FIELD_OP = "op";

    /** JSON object key for the operation target pointer. */
    private static final String FIELD_PATH = "path";

    /** JSON object key for the source pointer ({@code move} / {@code copy}). */
    private static final String FIELD_FROM = "from";

    /** JSON object key for the operand value ({@code add} / {@code replace} / {@code test}). */
    private static final String FIELD_VALUE = "value";

    /** The serializer-agnostic body deserializer. */
    private final BodyDeserializer deserializer;

    /** Strictly-positive cap on operation count, or {@code 0} / negative for "no cap". */
    private final int maxOperationsPerRequest;

    /**
     * Creates a parser backed by the given deserializer with no
     * cap on operation count.
     *
     * @param deserializer The serializer-agnostic body deserializer.
     */
    public JsonPatchParser(final BodyDeserializer deserializer) {

        this(deserializer, 0);
    }

    /**
     * Creates a parser backed by the given deserializer with the
     * given operation-count cap.
     *
     * @param deserializer            The serializer-agnostic body
     *                                deserializer.
     * @param maxOperationsPerRequest Strictly-positive cap on
     *                                operation count, or {@code 0}
     *                                / negative for "no cap".
     */
    public JsonPatchParser(final BodyDeserializer deserializer, final int maxOperationsPerRequest) {

        this.deserializer = Objects.requireNonNull(deserializer, "deserializer");
        this.maxOperationsPerRequest = maxOperationsPerRequest;
    }

    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.JSON_PATCH;
    }

    @Override
    public JsonPatch parse(final byte[] body) {

        Objects.requireNonNull(body, "body");

        if (body.length == 0) {

            return JsonPatch.empty();
        }

        return fromList(deserializeArray(body));
    }

    /**
     * Wraps an already-deserialized JSON array of operation maps
     * as a {@link JsonPatch} without re-running raw-bytes
     * deserialization.
     *
     * <p>
     * The body-driven {@code PATCH_ALL} envelope is deserialized as
     * a single tree by the bulk envelope parser; each per-target
     * patch document arrives as a JSON object (a
     * {@link java.util.Map}) or a JSON array (a {@link List}). This
     * factory adapts the JSON-array case into a {@link JsonPatch}
     * after applying the same RFC 6902 §4 structural validation and
     * operation-count cap as {@link #parse(byte[])}.
     * </p>
     *
     * @param  rawOperations The deserialized JSON array; never
     *                       {@code null}, may be empty.
     * @return               The validated {@link JsonPatch}; the
     *                       shared empty sentinel when
     *                       {@code rawOperations} is empty.
     */
    public JsonPatch fromList(final List<?> rawOperations) {

        Objects.requireNonNull(rawOperations, "rawOperations");

        if (rawOperations.isEmpty()) {

            return JsonPatch.empty();
        }

        validateCount(rawOperations.size());

        final List<JsonPatchOperation> operations = new ArrayList<>(rawOperations.size());

        for (int index = 0; index < rawOperations.size(); index++) {

            operations.add(toOperation(rawOperations.get(index), index));
        }

        return JsonPatch.of(operations);
    }

    private List<?> deserializeArray(final byte[] body) {

        try {

            return deserializer.deserialize(body, List.class);
        } catch (final IOException cause) {

            throw new InvalidPatchOperationException("Failed to parse application/json-patch+json body as a JSON array",
                cause);
        } catch (final ClassCastException cause) {

            throw new InvalidPatchOperationException("application/json-patch+json body must be a JSON array", cause);
        }
    }

    private void validateCount(final int actual) {

        if (maxOperationsPerRequest > 0 && actual > maxOperationsPerRequest) {

            throw new InvalidPatchOperationException(
                "JSON Patch operation count " + actual + " exceeds the cap of " + maxOperationsPerRequest);
        }
    }

    private static JsonPatchOperation toOperation(@Nullable final Object element, final int index) {

        if (!(element instanceof final Map<?, ?> entry)) {

            throw new InvalidPatchOperationException(untyped(index) + " must be a JSON object");
        }

        final Op op = readOp(entry, index);
        final String path = readRequiredString(entry, FIELD_PATH, op, index);

        return switch (op) {

            case ADD, REPLACE, TEST -> {

                requirePresent(entry, FIELD_VALUE, op, index);
                rejectPresent(entry, FIELD_FROM, op, index);
                yield new JsonPatchOperation(op, path, null, entry.get(FIELD_VALUE));
            }
            case REMOVE -> {

                rejectPresent(entry, FIELD_VALUE, op, index);
                rejectPresent(entry, FIELD_FROM, op, index);
                yield new JsonPatchOperation(op, path, null, null);
            }
            case MOVE, COPY -> {

                final String from = readRequiredString(entry, FIELD_FROM, op, index);
                rejectPresent(entry, FIELD_VALUE, op, index);
                yield new JsonPatchOperation(op, path, from, null);
            }
        };
    }

    private static Op readOp(final Map<?, ?> entry, final int index) {

        final Object raw = entry.get(FIELD_OP);

        if (!(raw instanceof final String verb)) {

            throw new InvalidPatchOperationException(untyped(index) + " is missing required string field 'op'");
        }

        try {

            return Op.valueOf(verb.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException cause) {

            throw new InvalidPatchOperationException(untyped(index) + " has unknown 'op' verb: " + verb, cause);
        }
    }

    private static String readRequiredString(final Map<?, ?> entry, final String field, final Op op, final int index) {

        final Object raw = entry.get(field);

        if (!(raw instanceof final String value)) {

            throw new InvalidPatchOperationException(
                typed(op, index) + " is missing required string field '" + field + "'");
        }

        return value;
    }

    private static void requirePresent(final Map<?, ?> entry, final String field, final Op op, final int index) {

        if (!entry.containsKey(field)) {

            throw new InvalidPatchOperationException(typed(op, index) + " is missing required field '" + field + "'");
        }
    }

    private static void rejectPresent(final Map<?, ?> entry, final String field, final Op op, final int index) {

        if (entry.containsKey(field)) {

            throw new InvalidPatchOperationException(typed(op, index) + " must not carry a '" + field + "' field");
        }
    }

    private static String untyped(final int index) {

        return "JSON Patch operation at index " + index;
    }

    private static String typed(final Op op, final int index) {

        return "JSON Patch '" + op.name().toLowerCase(Locale.ROOT) + "' operation at index " + index;
    }
}
