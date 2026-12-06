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

import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the move/copy, whole-embeddable, and relationship-rejection
 * PATCH-strategy template-method overrides on a generated
 * {@code {Entity}FT}. Split out of {@link PatchStrategyAccessMethods}
 * to keep each emitter under PMD's method-count budget; all three
 * suites gate on the same patchable / SAME-mode predicate as the scalar
 * suite plus a field-shape predicate from the {@link PatchStrategyPlan}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchStrategyExtraAccessMethods {

    private PatchStrategyExtraAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the move/copy suite applies — the base PATCH
     * surface serving RFC 6902 (both operations are JSON Patch) plus an
     * embeddable with a scalar {@code String} sub-field.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved embeddable recipe
     * @return          {@code true} when the suite applies
     */
    static boolean moveCopyApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyAccessMethods.applies(metadata, flags)
            && plan.hasEmbeddable()
            && PatchAccessMethods.acceptsJsonPatch(metadata);
    }

    /**
     * Adds the move/copy template methods when the suite applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved embeddable recipe
     */
    static void addMoveCopyOps(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (!moveCopyApplies(metadata, flags, plan)) {

            return;
        }
        final String scalar = EmitterFields.firstMutableStringField(metadata);
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getMoveCopyScalarPointer", "/" + scalar));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getMoveCopyScalarJsonPath", "$." + scalar));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getMoveCopyEmbeddedPointer",
            "/" + plan.embeddableField() + "/" + plan.embeddableSub()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getMoveCopyEmbeddedJsonPath",
            "$." + plan.embeddableField() + "." + plan.embeddableSub()));
    }

    /**
     * Returns whether the whole-embeddable ops suite applies — the base
     * PATCH surface plus an embeddable with a scalar {@code String}
     * sub-field.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved embeddable recipe
     * @return          {@code true} when the suite applies
     */
    static boolean embeddableOpsApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyAccessMethods.applies(metadata, flags) && plan.hasEmbeddable();
    }

    /**
     * Adds the whole-embeddable ops template methods when the suite
     * applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved embeddable recipe
     */
    static void addEmbeddableWholeOps(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (!embeddableOpsApplies(metadata, flags, plan)) {

            return;
        }
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableOpsField", plan.embeddableField()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableOpsSubField", plan.embeddableSub()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableOpsSubJsonPath",
            "$." + plan.embeddableField() + "." + plan.embeddableSub()));
    }

    /**
     * Returns whether the nested element-collection suite applies — the
     * base PATCH surface plus an embeddable with a nested
     * {@code List<String>} element-collection sub-field.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved nested-collection recipe
     * @return          {@code true} when the suite applies
     */
    static boolean nestedCollectionApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyAccessMethods.applies(metadata, flags) && plan.hasNestedCollection();
    }

    /**
     * Adds the nested element-collection template methods when the suite
     * applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved nested-collection recipe
     */
    static void addNestedCollectionOps(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (!nestedCollectionApplies(metadata, flags, plan)) {

            return;
        }
        final PatchStrategyPlan.NestedCollectionTarget target = plan.nestedCollection();
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getNestedEmbeddableField", target.embeddableField()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getNestedListField", target.listSubField()));
    }

    /**
     * Returns whether the relationship-rejection suite applies — the
     * base PATCH surface plus a relationship collection.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved relationship recipe
     * @return          {@code true} when the suite applies
     */
    static boolean relationshipRejectionApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return PatchStrategyAccessMethods.applies(metadata, flags) && plan.hasRelationship();
    }

    /**
     * Adds the relationship-rejection template methods when the suite
     * applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved relationship recipe
     */
    static void addRelationshipRejection(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (!relationshipRejectionApplies(metadata, flags, plan)) {

            return;
        }
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getRelationshipRejectionField", plan.relationshipField()));
    }
}
