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
 * Decides which strategy-specific suites of the move/copy, whole-embeddable, nested-collection and
 * relationship-rejection PATCH matrices a generated functional test mixes in.
 *
 * <p>
 * Each of these matrices sends RFC 6902 JSON Patch bodies, RFC 7396 Merge Patch bodies, or both. An entity that
 * serves only one of the two strategies answers the other with {@code 415}, so a suite is generated only for
 * a strategy the entity serves, on top of the field shape its matrix needs.
 * </p>
 *
 * {@snippet :
 *
 * boolean json = PatchExtraSuiteGates.embeddableOpsJsonPatch(metadata, flags, plan);
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchStrategyExtraAccessMethods
 * @since  0.9.0
 */
final class PatchExtraSuiteGates {

    private PatchExtraSuiteGates() {

        // Not instantiable
    }

    /**
     * Whether the move/copy suite applies; both operations are RFC 6902.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved embeddable recipe
     * @return          {@code true} when the entity has the field pair and serves JSON Patch
     */
    static boolean moveCopy(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.moveCopyApplies(metadata, flags, plan);
    }

    /**
     * Whether the whole-embeddable JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved embeddable recipe
     * @return          {@code true} when the entity has a patchable embeddable and serves JSON Patch
     */
    static boolean embeddableOpsJsonPatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.embeddableOpsApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Whether the whole-embeddable Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved embeddable recipe
     * @return          {@code true} when the entity has a patchable embeddable and serves Merge Patch
     */
    static boolean embeddableOpsMergePatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.embeddableOpsApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsMergePatch(metadata);
    }

    /**
     * Whether the nested element-collection JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved nested-collection recipe
     * @return          {@code true} when the entity has the nested collection and serves JSON Patch
     */
    static boolean nestedCollectionJsonPatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.nestedCollectionApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Whether the nested element-collection Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved nested-collection recipe
     * @return          {@code true} when the entity has the nested collection and serves Merge Patch
     */
    static boolean nestedCollectionMergePatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.nestedCollectionApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsMergePatch(metadata);
    }

    /**
     * Whether the relationship-rejection JSON Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved relationship recipe
     * @return          {@code true} when the entity has a relationship collection and serves JSON Patch
     */
    static boolean relationshipRejectionJsonPatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.relationshipRejectionApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Whether the relationship-rejection Merge Patch suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved relationship recipe
     * @return          {@code true} when the entity has a relationship collection and serves Merge Patch
     */
    static boolean relationshipRejectionMergePatch(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyExtraAccessMethods.relationshipRejectionApplies(metadata, flags, plan)
            && PatchAccessMethods.acceptsMergePatch(metadata);
    }
}
