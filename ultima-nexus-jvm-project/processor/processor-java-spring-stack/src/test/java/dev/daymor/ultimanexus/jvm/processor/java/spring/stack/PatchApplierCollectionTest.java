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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the wholesale replacement of a {@code patchable} collection {@link PatchApplierGenerator} emits for a
 * store without an entity manager: the members are id-only stubs of the related type, because the adapter rewrites the
 * stored membership from their ids, and no JPA reconciliation is emitted.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchApplierCollectionTest {

    /** The id-only stub a patched member becomes, under Merge Patch and JSON Patch alike. */
    private static final String STUB = "resolved.add(TrackEntity.builder().id(loadReferenceByPatchId("
        + "TrackEntity.class, wireRef.get(\"id\")).getId()).build());";

    /** The field only the JPA applier holds. */
    private static final String ENTITY_MANAGER = "entityManager";

    @Test
    void shouldAddIdOnlyStubsUnderMergePatchOnJdbc() {

        final String code = applier(OutputAdapterKind.JDBC, RelationshipDescriptor.Type.MANY_TO_MANY);

        assertThat(code).contains(STUB)
            .doesNotContain("resolved.add(loadReferenceByPatchId(")
            .doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldAddIdOnlyStubsUnderJsonPatchOnR2dbc() {

        final String code = applier(OutputAdapterKind.R2DBC, RelationshipDescriptor.Type.MANY_TO_MANY);

        assertThat(code).contains(STUB).doesNotContain(ENTITY_MANAGER);
    }

    @Test
    void shouldNotReconcileAnInverseOneToManyThroughAnEntityManagerOnJooq() {

        final String code = applier(OutputAdapterKind.JOOQ, RelationshipDescriptor.Type.ONE_TO_MANY);

        assertThat(code).contains(STUB).doesNotContain(ENTITY_MANAGER).doesNotContain("merge(");
    }

    @Test
    void shouldKeepReconcilingAnInverseOneToManyThroughTheEntityManagerOnJpa() {

        final String code = new PatchApplierGenerator(CollectionAdapterFixtures.playlist(OutputAdapterKind.JPA,
            RelationshipDescriptor.Type.ONE_TO_MANY, true, false, false, true),
            CollectionAdapterFixtures.PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("entityManager.merge(child.toBuilder().playlist(target).build())");
    }

    @Test
    void shouldNotReconcileInverseOneToManyOnStoreWithoutEntityManager() {

        final String code = new PatchApplierGenerator(CollectionAdapterFixtures.playlist(OutputAdapterKind.R2DBC,
            RelationshipDescriptor.Type.ONE_TO_MANY, true, false, false, true),
            CollectionAdapterFixtures.PROCESSOR_NAME).generate().toString();

        assertThat(code).doesNotContain(ENTITY_MANAGER).contains(STUB);
    }

    private static String applier(final OutputAdapterKind store, final RelationshipDescriptor.Type kind) {

        return new PatchApplierGenerator(CollectionAdapterFixtures.playlist(store, kind, true, false, false),
            CollectionAdapterFixtures.PROCESSOR_NAME).generate().toString();
    }
}
