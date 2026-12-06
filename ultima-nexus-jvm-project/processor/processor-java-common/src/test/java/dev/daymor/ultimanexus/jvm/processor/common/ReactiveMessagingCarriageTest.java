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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveMessagingCarriage}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessagingCarriageTest {

    /** The package of the sample entity. */
    private static final String PACKAGE = "com.example";

    /** The sample entity's source name. */
    private static final String NAME = "Account";

    /** The sample entity's source type. */
    private static final ClassName SOURCE = ClassName.get(PACKAGE, NAME);

    /** The sample entity's generated entity type. */
    private static final ClassName ENTITY_TYPE = ClassName.get(PACKAGE, "AccountEntity");

    /** The sample entity's id type. */
    private static final ClassName UUID = ClassName.get("java.util", "UUID");

    /** Every bulk operation the reactive messaging input can carry. */
    private static final BulkConfig ALL_BULK
        = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID),
            BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);

    @Test
    void shouldCarryPatchWhenExposedOverR2dbcAndNotNarrowedAway() {

        assertThat(ReactiveMessagingCarriage.carriesPatch(entity(CrudOperationSet.all(), reactive(Set.of())))).isTrue();
        assertThat(ReactiveMessagingCarriage
            .carriesPatch(entity(CrudOperationSet.all(), reactive(EnumSet.of(CrudOperation.PATCH_BY_ID))))).isTrue();
    }

    @Test
    void shouldNotCarryPatchWhenMessagingNarrowsItAway() {

        assertThat(ReactiveMessagingCarriage
            .carriesPatch(entity(CrudOperationSet.all(), reactive(EnumSet.of(CrudOperation.SAVE))))).isFalse();
    }

    @Test
    void shouldNotCarryPatchWhenEntityExposesNone() {

        assertThat(ReactiveMessagingCarriage
            .carriesPatch(entity(CrudOperationSet.of("SAVE", "UPDATE_BY_ID"), reactive(Set.of())))).isFalse();
    }

    @Test
    void shouldNotCarryPatchOverBlockingStore() {

        final AdapterPlan jpa = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING),
            EnumSet.of(OutputAdapterKind.JPA), Set.of(), BulkDeliverySemantic.ATOMIC, null, null);

        assertThat(ReactiveMessagingCarriage.carriesPatch(entity(CrudOperationSet.all(), jpa))).isFalse();
    }

    @Test
    void shouldCarryEveryEnabledBulkCommandTheEntityBuildsOn() {

        final EntityMetadata metadata = entity(CrudOperationSet.all(), reactive(Set.of()));

        assertThat(ReactiveMessagingCarriage.carriesSaveAll(metadata, ALL_BULK)).isTrue();
        assertThat(ReactiveMessagingCarriage.carriesUpdateAll(metadata, ALL_BULK)).isTrue();
        assertThat(ReactiveMessagingCarriage.carriesDeleteAll(metadata, ALL_BULK)).isTrue();
    }

    @Test
    void shouldCarryOnlyTheBulkCommandsTheEntityEnables() {

        final EntityMetadata metadata = entity(CrudOperationSet.all(), reactive(Set.of()));
        final BulkConfig saveOnly = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);

        assertThat(ReactiveMessagingCarriage.carriesSaveAll(metadata, saveOnly)).isTrue();
        assertThat(ReactiveMessagingCarriage.carriesUpdateAll(metadata, saveOnly)).isFalse();
        assertThat(ReactiveMessagingCarriage.carriesDeleteAll(metadata, saveOnly)).isFalse();
        assertThat(ReactiveMessagingCarriage.carriesSaveAll(metadata, BulkConfig.disabled())).isFalse();
    }

    @Test
    void shouldNotCarryBulkCommandWithoutTheSingleRowOperationItBuildsOn() {

        final EntityMetadata metadata = entity(CrudOperationSet.of("FIND_BY_ID"), reactive(Set.of()));

        assertThat(ReactiveMessagingCarriage.carriesSaveAll(metadata, ALL_BULK)).isFalse();
        assertThat(ReactiveMessagingCarriage.carriesUpdateAll(metadata, ALL_BULK)).isFalse();
        assertThat(ReactiveMessagingCarriage.carriesDeleteAll(metadata, ALL_BULK)).isFalse();
    }

    @Test
    void shouldNotCarryBulkWhenDeliveryOptsOut() {

        final AdapterPlan none = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING),
            EnumSet.of(OutputAdapterKind.R2DBC), Set.of(), BulkDeliverySemantic.NONE, null, null);
        final EntityMetadata metadata = entity(CrudOperationSet.all(), none);

        assertThat(ReactiveMessagingCarriage.carriesSaveAll(metadata, ALL_BULK)).isFalse();
    }

    private static AdapterPlan reactive(final Set<CrudOperation> narrowedTo) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC),
            narrowedTo, BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static EntityMetadata entity(final CrudOperationSet operations, final AdapterPlan plan) {

        return EntityMetadata.builder()
            .naming(PACKAGE, NAME, SOURCE, ENTITY_TYPE)
            .idTypeInfo(UUID, UUID)
            .api(operations, "/accounts")
            .persistence("account", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .adapterPlan(plan)
            .build();
    }
}
