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
 * Emits the scalar, enum, embeddable and precondition PATCH-strategy
 * template-method overrides on a generated {@code {Entity}FT} for a
 * patchable SAME-mode entity that carries a writable plain {@code String}
 * field.
 *
 * <p>
 * The suites drive the RFC 6902 / RFC 7396 operation matrix on the scalar,
 * enum and embeddable fields and read the patched state back over HTTP.
 * Which suite an entity gets is decided by {@link PatchSuiteGates}; the
 * overrides here are emitted under the same gates, because each carries
 * {@code @Override} and so must name a method of a mixed-in suite.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchStrategyAccessMethods {

    /** Sample patched value suffix appended to the anchor field name. */
    private static final String PATCHED_SUFFIX = " patched";

    private PatchStrategyAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the scalar-ops suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.writes().hasPatchById()
            && EmitterFields.firstMutableStringField(metadata) != null
            && (PatchAccessMethods.acceptsJsonPatch(metadata) || PatchAccessMethods.acceptsMergePatch(metadata));
    }

    /**
     * Adds the scalar-, enum- and embeddable-ops template methods to
     * the FT builder when the suite applies; otherwise leaves the
     * builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved enum / embeddable seed recipe
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (PatchSuiteGates.scalarJsonPatch(metadata, flags) || PatchSuiteGates.scalarMergePatch(metadata, flags)) {

            final String field = EmitterFields.firstMutableStringField(metadata);
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getScalarPointer", "/" + field));
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getScalarJsonPath", "$." + field));
            typeBuilder
                .addMethod(FtOverrideMethods.stringReturn("getScalarPatchedValue", "Sample " + field + PATCHED_SUFFIX));
        }

        if (PatchSuiteGates.enumJsonPatch(metadata, flags, plan)
            || PatchSuiteGates.enumMergePatch(metadata, flags, plan)) {

            addEnumOps(typeBuilder, plan);
        }

        if (PatchSuiteGates.embeddableMergePatch(metadata, flags, plan)) {

            addEmbeddableOps(typeBuilder, plan);
        }
    }

    /**
     * Returns whether the ordered-list collection suite applies — the
     * entity is patchable, SAME-mode, and carries an ordered
     * {@code List<String>} scalar collection field.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved collection-field recipe
     * @return          {@code true} when the suite applies
     */
    static boolean orderedApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasList() && patchableSameMode(metadata, flags);
    }

    /**
     * Returns whether the unordered-set collection suite applies — the
     * entity is patchable, SAME-mode, and carries an unordered
     * {@code Set<String>} scalar collection field.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plan     the resolved collection-field recipe
     * @return          {@code true} when the suite applies
     */
    static boolean unorderedApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final PatchStrategyPlan plan) {

        return plan.hasSet() && patchableSameMode(metadata, flags);
    }

    private static boolean patchableSameMode(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.writes().hasPatchById() && metadata.naming().dtoTypology().isSame();
    }

    /**
     * Adds the collection-ops template methods of the list and set suites
     * the entity is given; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved collection-field recipe
     */
    static void addCollectionOps(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (orderedApplies(metadata, flags, plan)) {

            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getListField", plan.listField()));
        }

        if (unorderedApplies(metadata, flags, plan)) {

            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getSetField", plan.setField()));
        }
    }

    /**
     * Adds the {@code op:test} precondition template methods to the FT
     * builder when the suite applies; otherwise leaves it untouched.
     * The scalar pointer / JSON path are always emitted; the enum trio
     * is emitted only when the entity carries a patchable enum field.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved enum seed recipe
     */
    static void addPreconditionOps(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final PatchStrategyPlan plan) {

        if (!PatchSuiteGates.preconditionJsonPatch(metadata, flags)) {

            return;
        }
        final String field = EmitterFields.firstMutableStringField(metadata);
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getPreconditionPointer", "/" + field));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getPreconditionJsonPath", "$." + field));

        if (PatchSuiteGates.preconditionEnum(metadata, flags, plan)) {

            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getPreconditionEnumPointer", "/" + plan.enumField()));
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getPreconditionEnumValue", plan.enumValue()));
        }
    }

    private static void addEnumOps(final TypeSpec.Builder typeBuilder, final PatchStrategyPlan plan) {

        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEnumPointer", "/" + plan.enumField()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEnumJsonPath", "$." + plan.enumField()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEnumAlternateValue", plan.enumValue()));
    }

    private static void addEmbeddableOps(final TypeSpec.Builder typeBuilder, final PatchStrategyPlan plan) {

        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableSubPointer",
            "/" + plan.embeddableField() + "/" + plan.embeddableSub()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableSubJsonPath",
            "$." + plan.embeddableField() + "." + plan.embeddableSub()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getEmbeddableSubPatchedValue", plan.embeddableValue()));

        if (plan.hasEnum()) {

            // The embeddable merge rebuilds the whole entity, so a non-null enum the minimal seed leaves unset
            // must be given a value first.
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getRequiredEnumPointer", "/" + plan.enumField()));
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("getRequiredEnumValue", plan.enumValue()));
        }
    }
}
