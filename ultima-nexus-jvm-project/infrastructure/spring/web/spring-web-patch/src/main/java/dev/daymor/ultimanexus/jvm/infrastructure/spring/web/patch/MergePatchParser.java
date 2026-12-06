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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;

/**
 * Parser for the RFC 7396 JSON Merge Patch wire format
 * ({@code application/merge-patch+json}).
 *
 * <p>
 * Deserializes the HTTP body into a generic
 * {@link LinkedHashMap} (preserving the field-arrival order so
 * downstream apply logic is deterministic), then wraps the tree
 * in a {@link MergePatch}. Top-level non-object payloads
 * ({@code null}, arrays, scalars) are rejected per
 * <a href="https://www.rfc-editor.org/rfc/rfc7396#section-2">RFC
 * 7396 §2</a> — the framework patches structured records, not
 * whole-document replacements.
 * </p>
 *
 * {@snippet :
 *
 * MergePatch patch = parser.parse("{\"description\": null}".getBytes(StandardCharsets.UTF_8));
 *
 * // patch.fields() == { "description" -> null }
 * }
 *
 * @author Malcolm Rozé
 * @see    MergePatch
 * @since  0.9.0
 */
public final class MergePatchParser implements PatchParser<MergePatch> {

    /** The serializer-agnostic body deserializer. */
    private final BodyDeserializer deserializer;

    /**
     * Creates a parser backed by the given serializer-agnostic
     * body deserializer.
     *
     * @param deserializer The serializer-agnostic body deserializer.
     */
    public MergePatchParser(final BodyDeserializer deserializer) {

        this.deserializer = Objects.requireNonNull(deserializer, "deserializer");
    }

    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.MERGE_PATCH;
    }

    @Override
    public MergePatch parse(final byte[] body) {

        Objects.requireNonNull(body, "body");

        if (body.length == 0) {

            return MergePatch.empty();
        }

        return MergePatch.of(deserializeTree(body));
    }

    /**
     * Wraps an already-deserialized JSON object tree as a
     * {@link MergePatch} without re-running raw-bytes deserialization.
     *
     * <p>
     * The body-driven {@code PATCH_ALL} envelope is deserialized as
     * a single tree by the bulk envelope parser; each per-target
     * patch document arrives as a JSON object (a
     * {@link Map}) or a JSON array (a {@link java.util.List}).
     * This factory adapts the JSON-object case into a
     * {@link MergePatch} reusing the same defensive-copy +
     * order-preserving semantics as {@link MergePatch#of(Map)} —
     * matching the invariants {@link #parse(byte[])} would have
     * established had the same tree arrived as raw bytes.
     * </p>
     *
     * @param  fields The deserialized JSON object representing the
     *                merge-patch document; never {@code null}, may be
     *                empty.
     * @return        The wrapped {@link MergePatch}; the shared empty
     *                sentinel when {@code fields} is empty.
     */
    public MergePatch fromMap(final Map<String, @Nullable Object> fields) {

        Objects.requireNonNull(fields, "fields");

        if (fields.isEmpty()) {

            return MergePatch.empty();
        }

        return MergePatch.of(fields);
    }

    @SuppressWarnings("unchecked")
    private Map<String, @Nullable Object> deserializeTree(final byte[] body) {

        try {

            return (Map<String, @Nullable Object>) deserializer.deserialize(body, LinkedHashMap.class);
        } catch (final IOException cause) {

            throw new InvalidPatchOperationException(
                "Failed to parse application/merge-patch+json body as a JSON object", cause);
        } catch (final ClassCastException cause) {

            throw new InvalidPatchOperationException(
                "application/merge-patch+json body must be a JSON object with string keys", cause);
        }
    }
}
