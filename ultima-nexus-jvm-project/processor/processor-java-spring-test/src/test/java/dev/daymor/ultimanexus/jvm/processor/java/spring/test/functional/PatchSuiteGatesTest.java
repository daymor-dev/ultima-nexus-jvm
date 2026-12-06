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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.annotation.RootPointerPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the PATCH suites an entity is given follow the facts the generator
 * holds: a test that could never run for the entity is not selected.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchSuiteGatesTest {

    /** The probe's package. */
    private static final String PACKAGE = "com.example";

    /** The probe's simple name. */
    private static final String SIMPLE_NAME = "Note";

    /** Largest request size the probe accepts; unbounded. */
    private static final int UNBOUNDED = -1;

    /** The embeddable field of the probe plans. */
    private static final String ADDRESS = "address";

    /** A plan with no enum and no embeddable. */
    private static final PatchStrategyPlan NO_EXTRAS
        = new PatchStrategyPlan(null, "", null, "", "", null, null, null, null);

    /** A plan with an enum field only. */
    private static final PatchStrategyPlan ENUM_ONLY
        = new PatchStrategyPlan("status", "DONE", null, "", "", null, null, null, null);

    /** A plan with an embeddable field only. */
    private static final PatchStrategyPlan EMBEDDABLE_ONLY
        = new PatchStrategyPlan(null, "", ADDRESS, "city", "Paris", null, null, null, null);

    /** A plan with a nested element-collection only. */
    private static final PatchStrategyPlan NESTED_ONLY = new PatchStrategyPlan(null, "", null, "", "", null, null, null,
        new PatchStrategyPlan.NestedCollectionTarget(ADDRESS, "phoneNumbers"));

    /** A plan with a relationship collection only. */
    private static final PatchStrategyPlan RELATIONSHIP_ONLY
        = new PatchStrategyPlan(null, "", null, "", "", null, null, "tags", null);

    @Test
    @DisplayName("Should select no enum suite when the entity carries no patchable enum field")
    void shouldSelectNoEnumSuiteWhenEntityHasNoEnumField() {

        final EntityMetadata metadata = metadata(EnumSet.allOf(PatchStrategy.class));

        assertThat(PatchSuiteGates.enumJsonPatch(metadata, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchSuiteGates.enumMergePatch(metadata, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchSuiteGates.preconditionEnum(metadata, patchable(false), NO_EXTRAS)).isFalse();
    }

    @Test
    @DisplayName("Should select the enum suites of the strategies served when the entity has an enum field")
    void shouldSelectEnumSuitesWhenEntityHasEnumField() {

        final EntityMetadata metadata = metadata(EnumSet.allOf(PatchStrategy.class));

        assertThat(PatchSuiteGates.enumJsonPatch(metadata, patchable(false), ENUM_ONLY)).isTrue();
        assertThat(PatchSuiteGates.enumMergePatch(metadata, patchable(false), ENUM_ONLY)).isTrue();
        assertThat(PatchSuiteGates.preconditionEnum(metadata, patchable(false), ENUM_ONLY)).isTrue();
    }

    @Test
    @DisplayName("Should select no enum suite for a strategy the entity does not serve")
    void shouldSelectNoEnumSuiteForStrategyNotServed() {

        final EntityMetadata mergeOnly = metadata(EnumSet.of(PatchStrategy.MERGE_PATCH));

        assertThat(PatchSuiteGates.enumJsonPatch(mergeOnly, patchable(false), ENUM_ONLY)).isFalse();
        assertThat(PatchSuiteGates.preconditionEnum(mergeOnly, patchable(false), ENUM_ONLY)).isFalse();
        assertThat(PatchSuiteGates.enumMergePatch(mergeOnly, patchable(false), ENUM_ONLY)).isTrue();
    }

    @Test
    @DisplayName("Should select the embeddable suite only for an entity with an embeddable that serves Merge Patch")
    void shouldSelectEmbeddableSuiteOnlyWhenEmbeddableAndMergePatch() {

        final EntityMetadata all = metadata(EnumSet.allOf(PatchStrategy.class));
        final EntityMetadata jsonOnly = metadata(EnumSet.of(PatchStrategy.JSON_PATCH));

        assertThat(PatchSuiteGates.embeddableMergePatch(all, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchSuiteGates.embeddableMergePatch(all, patchable(false), EMBEDDABLE_ONLY)).isTrue();
        assertThat(PatchSuiteGates.embeddableMergePatch(jsonOnly, patchable(false), EMBEDDABLE_ONLY)).isFalse();
    }

    @Test
    @DisplayName("Should select the idempotency-key suite only for an idempotent entity serving Merge Patch")
    void shouldSelectIdempotencySuiteOnlyWhenIdempotent() {

        final EntityMetadata all = metadata(EnumSet.allOf(PatchStrategy.class));
        final EntityMetadata jsonOnly = metadata(EnumSet.of(PatchStrategy.JSON_PATCH));

        assertThat(PatchSuiteGates.idempotencyKey(all, patchable(false))).isFalse();
        assertThat(PatchSuiteGates.idempotencyKey(all, patchable(true))).isTrue();
        assertThat(PatchSuiteGates.idempotencyKey(jsonOnly, patchable(true))).isFalse();
    }

    @Test
    @DisplayName("Should select the by-id and scalar suites of exactly the strategies served")
    void shouldSelectStrategySuitesOfServedStrategiesOnly() {

        final EntityMetadata jsonOnly = metadata(EnumSet.of(PatchStrategy.JSON_PATCH));

        assertThat(PatchSuiteGates.byIdJsonPatch(jsonOnly, patchable(false))).isTrue();
        assertThat(PatchSuiteGates.byIdMergePatch(jsonOnly, patchable(false))).isFalse();
        assertThat(PatchSuiteGates.scalarJsonPatch(jsonOnly, patchable(false))).isTrue();
        assertThat(PatchSuiteGates.scalarMergePatch(jsonOnly, patchable(false))).isFalse();
        assertThat(PatchSuiteGates.preconditionJsonPatch(jsonOnly, patchable(false))).isTrue();
    }

    @Test
    @DisplayName("Should select no precondition suite for an entity that does not serve JSON Patch")
    void shouldSelectNoPreconditionSuiteWhenJsonPatchNotServed() {

        final EntityMetadata mergeOnly = metadata(EnumSet.of(PatchStrategy.MERGE_PATCH));

        assertThat(PatchSuiteGates.preconditionJsonPatch(mergeOnly, patchable(false))).isFalse();
    }

    @Test
    @DisplayName("Should select the move/copy suite only for an entity serving JSON Patch, whose operations both are")
    void shouldSelectMoveCopySuiteOnlyWhenJsonPatchServed() {

        final EntityMetadata all = metadata(EnumSet.allOf(PatchStrategy.class));
        final EntityMetadata mergeOnly = metadata(EnumSet.of(PatchStrategy.MERGE_PATCH));

        assertThat(PatchExtraSuiteGates.moveCopy(all, patchable(false), EMBEDDABLE_ONLY)).isTrue();
        assertThat(PatchExtraSuiteGates.moveCopy(mergeOnly, patchable(false), EMBEDDABLE_ONLY)).isFalse();
        assertThat(PatchExtraSuiteGates.moveCopy(all, patchable(false), NO_EXTRAS)).isFalse();
    }

    @Test
    @DisplayName("Should select the embeddable, nested-collection and relationship suites of the served strategies")
    void shouldSelectExtraSuitesOfServedStrategiesOnly() {

        final EntityMetadata all = metadata(EnumSet.allOf(PatchStrategy.class));
        final EntityMetadata jsonOnly = metadata(EnumSet.of(PatchStrategy.JSON_PATCH));
        final EntityMetadata mergeOnly = metadata(EnumSet.of(PatchStrategy.MERGE_PATCH));

        assertThat(PatchExtraSuiteGates.embeddableOpsJsonPatch(all, patchable(false), EMBEDDABLE_ONLY)).isTrue();
        assertThat(PatchExtraSuiteGates.embeddableOpsMergePatch(all, patchable(false), EMBEDDABLE_ONLY)).isTrue();
        assertThat(PatchExtraSuiteGates.embeddableOpsMergePatch(jsonOnly, patchable(false), EMBEDDABLE_ONLY)).isFalse();
        assertThat(PatchExtraSuiteGates.embeddableOpsJsonPatch(mergeOnly, patchable(false), EMBEDDABLE_ONLY)).isFalse();
        assertThat(PatchExtraSuiteGates.nestedCollectionJsonPatch(jsonOnly, patchable(false), NESTED_ONLY)).isTrue();
        assertThat(PatchExtraSuiteGates.nestedCollectionMergePatch(jsonOnly, patchable(false), NESTED_ONLY)).isFalse();
        assertThat(PatchExtraSuiteGates.nestedCollectionMergePatch(mergeOnly, patchable(false), NESTED_ONLY)).isTrue();
        assertThat(PatchExtraSuiteGates.relationshipRejectionJsonPatch(jsonOnly, patchable(false), RELATIONSHIP_ONLY))
            .isTrue();
        assertThat(PatchExtraSuiteGates.relationshipRejectionMergePatch(jsonOnly, patchable(false), RELATIONSHIP_ONLY))
            .isFalse();
    }

    @Test
    @DisplayName("Should select none of the extra suites for an entity without the field shape they need")
    void shouldSelectNoExtraSuiteWithoutTheFieldShape() {

        final EntityMetadata all = metadata(EnumSet.allOf(PatchStrategy.class));

        assertThat(PatchExtraSuiteGates.embeddableOpsJsonPatch(all, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchExtraSuiteGates.nestedCollectionJsonPatch(all, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchExtraSuiteGates.nestedCollectionMergePatch(all, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchExtraSuiteGates.relationshipRejectionJsonPatch(all, patchable(false), NO_EXTRAS)).isFalse();
        assertThat(PatchExtraSuiteGates.relationshipRejectionMergePatch(all, patchable(false), NO_EXTRAS)).isFalse();
    }

    private static ControllerSurfaceFlags patchable(final boolean idempotent) {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE, ControllerSurfaceFlags.Queries.NONE,
            new ControllerSurfaceFlags.Writes(false, false, true, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, idempotent, false, false, false),
            ControllerSurfaceFlags.Classpath.NONE);
    }

    private static EntityMetadata metadata(final Set<PatchStrategy> allowed) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName note = ClassName.get(PACKAGE, SIMPLE_NAME);
        final PatchInfo patch = new PatchInfo(allowed.iterator().next(), allowed, MergeNullSemantic.DELETE,
            PointerCheck.STRICT, RootPointerPolicy.MERGE, UNBOUNDED, UNBOUNDED);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, note, note)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor("text", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/notes", patch)
            .persistence("note", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }
}
