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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * How the framework handles RFC 6902 JSON Patch operations whose
 * JSON Pointer is the root pointer ({@code ""}).
 *
 * <p>
 * Applies only to {@link PatchStrategy#JSON_PATCH}. The root
 * pointer addresses the resource as a whole; an
 * {@code add} / {@code replace} / {@code remove} at {@code ""}
 * therefore touches every field at once. RFC 6902 §4.3 explicitly
 * permits this — the framework's default is RFC-conformant — but
 * some teams prefer to redirect whole-resource replacement to
 * {@code PUT /entities/\{id}} so the per-attribute validation that
 * {@code PUT} runs is preserved. This enum picks between the two
 * coherent answers.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Patch#rootPointer()
 * @see    PatchStrategy#JSON_PATCH
 * @since  0.9.0
 */
public enum RootPointerPolicy {

    /**
     * Accept root-pointer operations and run the entity's
     * deep-merge logic against the wire payload — the framework
     * default and RFC 6902 §4.3-conformant.
     *
     * <p>
     * {@code replace ""} replaces every field with the wire
     * payload (absent fields become null per RFC 7396); {@code add ""}
     * is treated as {@code replace ""}; {@code remove ""} is
     * rejected because removing the resource is what
     * {@code DELETE /\{id}} is for.
     * </p>
     */
    MERGE,

    /**
     * Reject every root-pointer operation with HTTP 400 and a
     * diagnostic pointing the client to {@code PUT /entities/\{id}}
     * for whole-resource replacement.
     *
     * <p>
     * Pick this when the team wants every full-resource swap to
     * flow through {@code PUT}'s validation pipeline — for example
     * when {@code PUT} runs domain checks that the per-field PATCH
     * applier does not.
     * </p>
     */
    REJECT
}
