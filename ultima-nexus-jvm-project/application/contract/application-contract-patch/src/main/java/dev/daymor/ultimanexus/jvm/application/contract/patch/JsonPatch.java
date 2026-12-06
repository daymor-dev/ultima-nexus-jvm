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

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

/**
 * RFC 6902 JSON Patch carrier. Wire format:
 * {@code application/json-patch+json}.
 *
 * <p>
 * Wraps an ordered list of {@link JsonPatchOperation} entries —
 * order is significant per
 * <a href="https://datatracker.ietf.org/doc/html/rfc6902#section-3">RFC 6902 §3</a>:
 * each operation is applied to the result of the previous one,
 * so a {@code test} early in the list short-circuits the entire
 * patch on failure, and a {@code remove} followed by an
 * {@code add} on the same path is a deliberate clear-then-set.
 * </p>
 *
 * <p>
 * The list is defensively copied via {@link List#copyOf(java.util.Collection)}
 * — operations themselves contain no nullable list members, so
 * the simpler null-rejecting copy applies. Per the framework Code
 * Style decision table, this is the right idiom when the source
 * has no nulls and order is preserved by the JDK.
 * </p>
 *
 * {@snippet :
 *
 * JsonPatch patch = JsonPatch.of(JsonPatchOperation.test("/version", 42),
 *     JsonPatchOperation.replace("/name", "Acme Inc"), JsonPatchOperation.add("/tags/-", "premium"));
 * }
 *
 * @param  operations the ordered patch operations.
 * @author            Malcolm Rozé
 * @see               Patch
 * @see               JsonPatchOperation
 * @see               PatchApplier#applyJsonPatch(Object, JsonPatch)
 * @since             0.9.0
 */
public record JsonPatch(List<JsonPatchOperation> operations) implements Patch {

    /** Shared empty patch sentinel. */
    private static final JsonPatch EMPTY = new JsonPatch(List.of());

    /**
     * Canonical constructor defensively copying {@code operations}.
     */
    public JsonPatch {

        Objects.requireNonNull(operations, "operations");
        operations = List.copyOf(operations);
    }

    /**
     * Returns the shared empty patch.
     *
     * @return a {@code JsonPatch} with no operations.
     */
    public static JsonPatch empty() {

        return EMPTY;
    }

    /**
     * Builds a patch from the given operations, in order.
     *
     * @param  operations the operations to include.
     * @return            a new {@code JsonPatch}.
     */
    public static JsonPatch of(final JsonPatchOperation... operations) {

        return new JsonPatch(List.of(operations));
    }

    /**
     * Builds a patch from the given operations, in order.
     *
     * @param  operations the operations to include.
     * @return            a new {@code JsonPatch}.
     */
    public static JsonPatch of(final List<JsonPatchOperation> operations) {

        return new JsonPatch(operations);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Always returns {@link PatchStrategy#JSON_PATCH}.
     * </p>
     */
    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.JSON_PATCH;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns {@code true} when the operation list is empty.
     * </p>
     */
    @Override
    public boolean isEmpty() {

        return operations.isEmpty();
    }
}
