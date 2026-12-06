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
 * How the framework interprets {@code null} field values under
 * {@link PatchStrategy#MERGE_DTO}.
 *
 * <p>
 * The choice resolves the well-known "null paradox" of partial-DTO
 * PATCH: in Java, a field omitted from the request body and a
 * field explicitly set to {@code null} both materialise as
 * {@code null} on the deserialised DTO, with no built-in way to
 * tell them apart. Each value of this enum picks one of the three
 * coherent answers.
 * </p>
 *
 * <p>
 * This knob applies only to {@link PatchStrategy#MERGE_DTO}.
 * {@link PatchStrategy#MERGE_PATCH} (RFC 7396) hard-codes
 * delete-on-null at the wire-format level;
 * {@link PatchStrategy#JSON_PATCH} (RFC 6902) requires explicit
 * {@code remove} operations.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Patch#mergeNullSemantic()
 * @see    PatchStrategy#MERGE_DTO
 * @since  0.9.0
 */
public enum MergeNullSemantic {

    /**
     * Treat {@code null} as "delete this field" — RFC 7396
     * semantics over the plain {@code application/json} wire
     * format. The default.
     *
     * <p>
     * Aligns the {@link PatchStrategy#MERGE_DTO} wire format with
     * RFC 7396 {@link PatchStrategy#MERGE_PATCH} so that a single
     * client can switch {@code Content-Type} without observing a
     * different null-handling policy. Equivalent to
     * {@link PatchStrategy#MERGE_PATCH} except for the wire-format
     * declaration.
     * </p>
     *
     * <p>
     * The trade-off is the same as {@link PatchStrategy#MERGE_PATCH}:
     * {@code null} cannot be a meaningful stored value. Pair with
     * {@code JsonNullable<T>} DTO wrappers if a column
     * legitimately stores NULL.
     * </p>
     */
    DELETE,

    /**
     * Treat {@code null} as "leave the field alone" — the request's
     * {@code null} is silently ignored on the named field.
     *
     * <p>
     * Use when the entity has nullable columns whose stored
     * {@code NULL} state must be reachable from the partial-DTO
     * wire format. The trade-off is that a client cannot tell
     * "absent" from "explicit null" because both materialise as
     * {@code null} on the deserialised DTO. Clients wanting to
     * clear a field must use {@link PatchStrategy#MERGE_PATCH} or
     * {@link PatchStrategy#JSON_PATCH} alongside this strategy.
     * </p>
     */
    IGNORE,

    /**
     * Reject the request with HTTP 400 if any field arrives as
     * {@code null}.
     *
     * <p>
     * The strictest semantic — useful when the entity's DTO uses
     * {@code JsonNullable<T>} wrappers so that
     * "absent" and "present-with-null" are encoded distinctly at
     * the wire level. Under this policy, a bare {@code null} on
     * the wire is unambiguously a client error.
     * </p>
     */
    REJECT
}
