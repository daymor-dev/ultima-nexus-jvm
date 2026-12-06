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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

/**
 * RFC 7396 JSON Merge Patch carrier. Wire format:
 * {@code application/merge-patch+json}.
 *
 * <p>
 * Wraps a partial JSON document as an insertion-ordered map of
 * field paths to values. A {@code null} value at a leaf signals
 * deletion (set the column to {@code NULL}); any field absent
 * from the map signals "leave alone". Nested objects are
 * represented as nested {@code Map<String, Object>} entries —
 * arrays are wholesale replacements (RFC 7396 has no element-wise
 * array operations).
 * </p>
 *
 * <p>
 * Iteration order is preserved via the canonical-constructor copy
 * into a {@link LinkedHashMap}: the framework treats the document
 * order as significant for downstream codegen and deterministic
 * SQL emission. Using {@link Map#copyOf(Map)} would silently
 * randomise the order — see the framework Code Style decision
 * table for why
 * {@link Collections#unmodifiableMap(Map)} of a fresh
 * {@link LinkedHashMap} is preferred whenever the source order
 * matters.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> tree = new LinkedHashMap<>();
 * tree.put("name", "Acme Renamed");
 * tree.put("description", null); // delete
 * MergePatch patch = MergePatch.of(tree);
 * }
 *
 * @param  fields the partial JSON tree, preserving insertion
 *                order. Values may be {@code null} (deletion) or
 *                nested {@link Map} objects.
 * @author        Malcolm Rozé
 * @see           Patch
 * @see           PatchApplier#applyMergePatch(Object, MergePatch)
 * @since         0.9.0
 */
public record MergePatch(Map<String, @Nullable Object> fields) implements Patch {

    /** Shared empty patch used as a sentinel by callers. */
    private static final MergePatch EMPTY = new MergePatch(Collections.emptyMap());

    /**
     * Canonical constructor defensively copying {@code fields}
     * while preserving insertion order — the
     * {@link Map#copyOf(Map)} idiom is intentionally avoided here
     * because the JDK explicitly documents its iteration order as
     * unspecified, and {@code MergePatch} treats document order as
     * significant.
     */
    public MergePatch {

        Objects.requireNonNull(fields, "fields");
        fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    /**
     * Returns the shared empty patch — useful as a non-null
     * sentinel for code paths that build a patch up incrementally.
     *
     * @return the shared empty {@code MergePatch}.
     */
    public static MergePatch empty() {

        return EMPTY;
    }

    /**
     * Wraps the given field tree in a {@code MergePatch}.
     *
     * @param  fields the partial JSON tree.
     * @return        a new {@code MergePatch} preserving the
     *                insertion order of the input map.
     */
    public static MergePatch of(final Map<String, @Nullable Object> fields) {

        return new MergePatch(fields);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Always returns {@link PatchStrategy#MERGE_PATCH}.
     * </p>
     */
    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.MERGE_PATCH;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns {@code true} when no fields are present — caller can
     * skip the apply pipeline entirely.
     * </p>
     */
    @Override
    public boolean isEmpty() {

        return fields.isEmpty();
    }
}
