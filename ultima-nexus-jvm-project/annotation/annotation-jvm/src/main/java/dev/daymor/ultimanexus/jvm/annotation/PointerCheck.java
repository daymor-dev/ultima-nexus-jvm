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
 * How strictly the framework validates JSON Pointer paths in
 * incoming RFC 6902 JSON Patch operations.
 *
 * <p>
 * Applies only to {@link PatchStrategy#JSON_PATCH}. The framework's
 * generated {@code PatchApplier} knows the entity's field names at
 * compile time; this knob decides whether a path that does not
 * resolve against the known field set is rejected at parse time
 * (cheap, predictable) or evaluated at apply time per the RFC's
 * permissive rules (slightly slower, lets every legal RFC 6902
 * payload through).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Patch#pointerCheck()
 * @see    PatchStrategy#JSON_PATCH
 * @since  0.9.0
 */
public enum PointerCheck {

    /**
     * Reject any operation whose JSON Pointer references a field
     * the entity does not declare. The default, and the right
     * policy for every public API — fail fast at the controller
     * boundary instead of erroring deep inside the persistence
     * layer.
     *
     * <p>
     * The framework returns HTTP 400 with an
     * {@code application/problem+json} body naming the unknown
     * path and the entity's accepted field set.
     * </p>
     */
    STRICT,

    /**
     * Follow RFC 6902 to the letter. Operations referencing
     * unknown paths parse successfully and are evaluated at apply
     * time; some succeed (e.g. {@code add} can create a new field
     * if the target shape permits) and some fail (e.g.
     * {@code replace} on a non-existent path raises an error).
     * Choose this when integrating with a client that emits
     * extension fields the framework does not know about, or when
     * the entity is intentionally schema-flexible.
     */
    LENIENT
}
