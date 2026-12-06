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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the bulk services {@link ServiceClassGenerator} wires on an
 * entity declaring row ownership.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceClassGeneratorOwnedBulkTest {

    /** The four body-driven bulk operations. */
    private static final Set<BulkOperation> ENVELOPE_OPS = EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL,
        BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID);

    private static String generateOwned(final CrudOperationSet ops) {

        final BulkConfig bulk
            = new BulkConfig(ENVELOPE_OPS, BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
        return new ServiceClassGenerator(GeneratorTestHelper.ownedSplitMetadata(ops),
            GeneratorTestHelper.PROCESSOR_NAME, false, false, false, bulk).generate().toString();
    }

    @Test
    void shouldImplementOwnerDecidingBulkServicesWhenEntityIsOwned() {

        final String code = generateOwned(CrudOperationSet.all());

        assertThat(code).contains("ServiceSaveAllOwned<UUID, ")
            .contains("ServiceUpdateAllOwned<UUID, ")
            .contains("ServicePatchAllOwned<UUID, ")
            .contains("ServiceDeleteAllByIdOwned<UUID, ")
            .doesNotContain("ServiceSaveAll<")
            .doesNotContain("ServiceDeleteAllById<");
    }

    @Test
    void shouldSupplyOwnershipAccessorsWhenOnlyBulkOperationsWrite() {

        // A read-only single-row surface still writes rows in bulk, so the owned bulk services need the owner
        // accessors, the caller's scope and the narrowed lookup.
        final String code = generateOwned(CrudOperationSet.of("FIND_ALL"));

        assertThat(code).contains("public Object ownerOf(final ")
            .contains(" withOwner(final ")
            .contains("public OwnershipScope ownershipScope()")
            .contains("public String getModelName()")
            .contains("getOutputPortFindById()");
    }
}
