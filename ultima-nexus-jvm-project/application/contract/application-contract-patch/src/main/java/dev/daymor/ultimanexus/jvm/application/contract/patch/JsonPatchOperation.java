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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One operation inside an RFC 6902 {@link JsonPatch} document.
 *
 * <p>
 * Each operation targets a JSON Pointer ({@link #path()}) within
 * the resource and carries a {@link Op} verb plus payload. The
 * payload shape varies by verb:
 * </p>
 * <ul>
 * <li>{@link Op#ADD}, {@link Op#REPLACE}, {@link Op#TEST} require
 * a {@link #value()}; {@link #from()} is unused.</li>
 * <li>{@link Op#REMOVE} requires neither {@link #value()} nor
 * {@link #from()}.</li>
 * <li>{@link Op#MOVE}, {@link Op#COPY} require a {@link #from()}
 * source pointer; {@link #value()} is unused.</li>
 * </ul>
 *
 * <p>
 * The contract layer holds operations as plain data; per-operation
 * validation per
 * <a href="https://datatracker.ietf.org/doc/html/rfc6902#section-4">RFC 6902 §4</a>
 * (matching payloads to verbs, rejecting unknown verbs, JSON
 * Pointer well-formedness) lives in the web-layer parser
 * {@code JsonPatchParser}. The framework's per-entity
 * {@link PatchApplier} then evaluates the operation against the
 * known field schema, enforcing
 * {@link dev.daymor.ultimanexus.jvm.annotation.PointerCheck} as
 * configured by {@code @Patch(pointerCheck = ...)}.
 * </p>
 *
 * {@snippet :
 *
 * JsonPatchOperation replace = JsonPatchOperation.replace("/name", "Acme Renamed");
 *
 * JsonPatchOperation remove = JsonPatchOperation.remove("/description");
 *
 * JsonPatchOperation testVersion = JsonPatchOperation.test("/version", 42);
 *
 * JsonPatchOperation move = JsonPatchOperation.move("/oldField", "/newField");
 * }
 *
 * @param  op    the operation verb.
 * @param  path  the JSON Pointer target.
 * @param  from  the JSON Pointer source ({@link Op#MOVE} /
 *               {@link Op#COPY}); {@code null} for other verbs.
 * @param  value the operand value ({@link Op#ADD},
 *               {@link Op#REPLACE}, {@link Op#TEST}); {@code null}
 *               for other verbs.
 * @author       Malcolm Rozé
 * @see          JsonPatch
 * @see          Op
 * @since        0.9.0
 */
public record JsonPatchOperation(Op op, String path, @Nullable String from, @Nullable Object value) {

    /**
     * Canonical constructor performing null validation on the two
     * non-nullable components.
     */
    public JsonPatchOperation {

        Objects.requireNonNull(op, "op");
        Objects.requireNonNull(path, "path");
    }

    /**
     * Builds an {@link Op#ADD} operation at the given path.
     *
     * @param  path  the JSON Pointer target.
     * @param  value the value to add.
     * @return       a new {@code add} operation.
     */
    public static JsonPatchOperation add(final String path, @Nullable final Object value) {

        return new JsonPatchOperation(Op.ADD, path, null, value);
    }

    /**
     * Builds a {@link Op#REMOVE} operation at the given path.
     *
     * @param  path the JSON Pointer target.
     * @return      a new {@code remove} operation.
     */
    public static JsonPatchOperation remove(final String path) {

        return new JsonPatchOperation(Op.REMOVE, path, null, null);
    }

    /**
     * Builds a {@link Op#REPLACE} operation at the given path.
     *
     * @param  path  the JSON Pointer target.
     * @param  value the replacement value.
     * @return       a new {@code replace} operation.
     */
    public static JsonPatchOperation replace(final String path, @Nullable final Object value) {

        return new JsonPatchOperation(Op.REPLACE, path, null, value);
    }

    /**
     * Builds a {@link Op#MOVE} operation from {@code from} to
     * {@code path}.
     *
     * @param  from the JSON Pointer source.
     * @param  path the JSON Pointer target.
     * @return      a new {@code move} operation.
     */
    public static JsonPatchOperation move(final String from, final String path) {

        return new JsonPatchOperation(Op.MOVE, path, from, null);
    }

    /**
     * Builds a {@link Op#COPY} operation from {@code from} to
     * {@code path}.
     *
     * @param  from the JSON Pointer source.
     * @param  path the JSON Pointer target.
     * @return      a new {@code copy} operation.
     */
    public static JsonPatchOperation copy(final String from, final String path) {

        return new JsonPatchOperation(Op.COPY, path, from, null);
    }

    /**
     * Builds a {@link Op#TEST} operation comparing the value at
     * {@code path} against {@code expected}.
     *
     * @param  path     the JSON Pointer target.
     * @param  expected the expected value.
     * @return          a new {@code test} operation.
     */
    public static JsonPatchOperation test(final String path, @Nullable final Object expected) {

        return new JsonPatchOperation(Op.TEST, path, null, expected);
    }

    /**
     * The verb of an RFC 6902 patch operation.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Op {

        /** Add a value at the target path (or insert into an array). */
        ADD,

        /** Remove the value at the target path. */
        REMOVE,

        /** Replace the value at the target path. */
        REPLACE,

        /** Move the value from {@code from} to the target path. */
        MOVE,

        /** Copy the value at {@code from} to the target path. */
        COPY,

        /**
         * Compare the value at the target path against the
         * supplied value; the patch fails if they differ. The
         * RFC 6902 mechanism for conditional updates.
         */
        TEST
    }
}
