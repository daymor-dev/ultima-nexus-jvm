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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Decides, from facts the generator already holds, which PATCH suites a
 * generated functional test mixes in.
 *
 * <p>
 * A test that can never run for an entity is not emitted: the entity carries
 * no enum field, or no embeddable, or does not serve the strategy the test
 * sends, or is not idempotent. Each decision here replaces a JUnit assumption
 * that used to skip the same test at run time with a stated reason, which
 * reported as an unexplained gap and hid real coverage loss.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchSuiteGates {

    private PatchSuiteGates() {

        // Not instantiable
    }

    /**
     * Whether the scalar JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity is patchable on a scalar and serves RFC 6902
     */
    static boolean scalarJsonPatch(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return PatchStrategyAccessMethods.applies(metadata, flags) && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Whether the scalar Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity is patchable on a scalar and serves RFC 7396
     */
    static boolean scalarMergePatch(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return PatchStrategyAccessMethods.applies(metadata, flags) && PatchAccessMethods.acceptsMergePatch(metadata);
    }

    /**
     * Whether the enum JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved enum / embeddable seed recipe
     * @return          {@code true} when the entity has a patchable enum field and serves RFC 6902
     */
    static boolean enumJsonPatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasEnum() && scalarJsonPatch(metadata, flags);
    }

    /**
     * Whether the enum Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved enum / embeddable seed recipe
     * @return          {@code true} when the entity has a patchable enum field and serves RFC 7396
     */
    static boolean enumMergePatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasEnum() && scalarMergePatch(metadata, flags);
    }

    /**
     * Whether the embeddable Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved enum / embeddable seed recipe
     * @return          {@code true} when the entity has a patchable embeddable and serves RFC 7396
     */
    static boolean embeddableMergePatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasEmbeddable() && scalarMergePatch(metadata, flags);
    }

    /**
     * Whether the {@code op:test} precondition suite applies; every test in it is a JSON Patch.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity serves RFC 6902
     */
    static boolean preconditionJsonPatch(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return scalarJsonPatch(metadata, flags);
    }

    /**
     * Whether the enum {@code op:test} precondition suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved enum / embeddable seed recipe
     * @return          {@code true} when the entity has a patchable enum field and serves RFC 6902
     */
    static boolean preconditionEnum(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasEnum() && preconditionJsonPatch(metadata, flags);
    }

    /**
     * Whether the by-id JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the PATCH surface exists and serves RFC 6902
     */
    static boolean byIdJsonPatch(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return PatchAccessMethods.applies(metadata, flags) && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Whether the by-id Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the PATCH surface exists and serves RFC 7396
     */
    static boolean byIdMergePatch(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return PatchAccessMethods.applies(metadata, flags) && PatchAccessMethods.acceptsMergePatch(metadata);
    }

    /**
     * Whether the PATCH {@code Idempotency-Key} collision suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity replays idempotent writes and serves RFC 7396, the strategy the
     *                  probe sends
     */
    static boolean idempotencyKey(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.behaviour().isIdempotent() && byIdMergePatch(metadata, flags);
    }
}
