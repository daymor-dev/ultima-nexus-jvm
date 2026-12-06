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
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the restore, patch and bulk suites {@link EntityReactiveMessagingFunctionalTestEmitter} mixes into a
 * reactive
 * message-driven entity's functional test: each is emitted exactly when the generator emits the function it drives.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityReactiveMessagingPatchBulkEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String TELEMETRY = "Telemetry";

    /** The patch suite's interface name. */
    private static final String PATCH_SUITE = "FTReactiveMessagingPatchTest";

    /** The restore suite's interface name. */
    private static final String RESTORE_SUITE = "FTReactiveMessagingRestoreTest";

    /** The body of the remaining-row-count override of a soft-deleting entity. */
    private static final String VISIBLE_COUNT = "return visibleRowCount()";

    /** The bulk suite's interface name. */
    private static final String BULK_SUITE = "FTReactiveMessagingBulkTest";

    /** The bulk update suite's interface name. */
    private static final String BULK_UPDATE_SUITE = "FTReactiveMessagingBulkUpdateTest";

    /** The text column the patch and update suites change. */
    private static final String METRIC = "metric";

    /** The save body the entity's save function receives, as it appears in generated source. */
    private static final String SAVE_BODY = "{\\\"metric\\\":\\\"Sample Metric\\\"}";

    /** The patched value the suites look for. */
    private static final String PATCHED_VALUE = "Sample Metric patched";

    /** The patch function bean the function definition names. */
    private static final String PATCH_FUNCTION = "telemetryPatch";

    /** The assertion label of an emitted suite. */
    private static final String SUITE_MIXED_IN = "suite mixed in";

    /** The assertion label of a suite that must not be emitted. */
    private static final String NO_SUITE = "suite not mixed in";

    @Test
    void shouldEmitPatchSuiteWhenGeneratorCarriesThePatchFunction() {

        final String emitted = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.ATOMIC), none()));

        assertThat(emitted).as(SUITE_MIXED_IN).contains(PATCH_SUITE);
        assertThat(emitted).as("patch function bound")
            .contains(
                "spring.cloud.function.definition=telemetrySave;telemetryUpdate;telemetryDelete;telemetryPatch\"");
        assertThat(emitted).as("patch body changes the text column")
            .contains("getMessagingPatchBody()")
            .contains("{\\\"metric\\\":\\\"" + PATCHED_VALUE + "\\\"}");
        assertThat(emitted).as("mutated value").contains("return \"" + PATCHED_VALUE + "\"");
    }

    @Test
    void shouldNotEmitPatchSuiteWhenMessagingInputDoesNotCarryThePatch() {

        final String emitted
            = String.valueOf(emit(entity(true, EnumSet.of(CrudOperation.SAVE), BulkDeliverySemantic.ATOMIC), none()));

        assertThat(emitted).as(NO_SUITE).doesNotContain(PATCH_SUITE).doesNotContain(PATCH_FUNCTION);
    }

    @Test
    void shouldNotEmitPatchSuiteWhenEntityHasNoTextColumnToChange() {

        final String emitted = String.valueOf(emit(entity(false, Set.of(), BulkDeliverySemantic.ATOMIC), none()));

        assertThat(emitted).as(NO_SUITE).doesNotContain(PATCH_SUITE).doesNotContain(PATCH_FUNCTION);
    }

    @Test
    void shouldEmitBulkSuiteWhenGeneratorCarriesSaveAllAndDeleteAll() {

        final String emitted = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.ATOMIC),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID)));

        assertThat(emitted).as(SUITE_MIXED_IN).contains(BULK_SUITE);
        assertThat(emitted).as("bulk functions bound").contains("telemetrySaveAll;telemetryDeleteAll\"");
        assertThat(emitted).as("batch payload")
            .contains("getMessagingBulkSavePayload()")
            .contains("[" + SAVE_BODY + "," + SAVE_BODY + "," + SAVE_BODY + "]");
        assertThat(emitted).as("batch size").contains("getMessagingBulkSize()").contains("return 3");
        assertThat(emitted).as("no update suite without update-all").doesNotContain(BULK_UPDATE_SUITE);
    }

    @Test
    void shouldEmitBulkSuiteEvenWhenEntityHasNoTextColumn() {

        final String emitted = String.valueOf(emit(entity(false, Set.of(), BulkDeliverySemantic.ATOMIC),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID)));

        assertThat(emitted).as(SUITE_MIXED_IN).contains(BULK_SUITE);
    }

    @Test
    void shouldEmitBulkUpdateSuiteWhenGeneratorCarriesUpdateAll() {

        final String emitted
            = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.ATOMIC), bulk(BulkOperation.UPDATE_ALL)));

        assertThat(emitted).as(SUITE_MIXED_IN).contains(BULK_UPDATE_SUITE);
        assertThat(emitted).as("update-all function bound").contains("telemetryUpdateAll\"");
        assertThat(emitted).as("replacement item carries the id and the changed column")
            .contains("getMessagingBulkUpdatePayload(final String id)")
            .contains(PATCHED_VALUE);
        assertThat(emitted).as("changed value").contains("getMessagingBulkUpdatedValue()");
        assertThat(emitted).as("no save-all and delete-all suite").doesNotContain(BULK_SUITE);
    }

    @Test
    void shouldNotEmitBulkSuitesWhenEntityEnablesNoBulkOperation() {

        final String emitted = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.ATOMIC), none()));

        assertThat(emitted).as(NO_SUITE).doesNotContain(BULK_SUITE).doesNotContain(BULK_UPDATE_SUITE);
    }

    @Test
    void shouldNotEmitBulkSuitesWhenEntityOptsOutOfBulkDelivery() {

        final String emitted = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.NONE),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID)));

        assertThat(emitted).as(NO_SUITE).doesNotContain(BULK_SUITE).doesNotContain(BULK_UPDATE_SUITE);
    }

    @Test
    void shouldEmitNoRestoreSuiteWhenEntityDoesNotSoftDelete() {

        final String emitted = String.valueOf(emit(entity(true, Set.of(), BulkDeliverySemantic.ATOMIC),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID)));

        assertThat(emitted).as(NO_SUITE).doesNotContain("Restore").doesNotContain("remainingRowCount");
    }

    @Test
    void shouldEmitRestoreSuiteWhenGeneratorCarriesTheRestoreFunction() {

        final String emitted = String.valueOf(emit(softDeleting(true), none()));

        assertThat(emitted).as(SUITE_MIXED_IN).contains(RESTORE_SUITE);
        assertThat(emitted).as("restore function bound")
            .contains(
                "spring.cloud.function.definition=telemetrySave;telemetryUpdate;telemetryDelete;telemetryRestore;");
        assertThat(emitted).as("the write suite counts the rows a default read still sees")
            .contains("public long remainingRowCount()")
            .contains(VISIBLE_COUNT);
    }

    @Test
    void shouldNotEmitRestoreSuiteWhenSoftDeletingEntityIsNotRestorable() {

        final String emitted = String.valueOf(emit(softDeleting(false), none()));

        assertThat(emitted).as(NO_SUITE).doesNotContain(RESTORE_SUITE).doesNotContain("telemetryRestore");
        assertThat(emitted).as("the delete assertion still counts visible rows, because a soft delete keeps the row")
            .contains(VISIBLE_COUNT);
    }

    private static JavaFile emit(final EntityMetadata metadata, final BulkConfig bulk) {

        return EntityReactiveMessagingFunctionalTestEmitter.emit(metadata, bulk, "processor",
            GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static BulkConfig none() {

        return BulkConfig.disabled();
    }

    private static BulkConfig bulk(final BulkOperation... operations) {

        return new BulkConfig(EnumSet.copyOf(List.of(operations)), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static EntityMetadata softDeleting(final boolean restorable) {

        return entity(true, Set.of(), BulkDeliverySemantic.ATOMIC,
            new PersistenceFlags(false, false, true, TenantScope.NONE, OwnershipConfig.none()), new PersistenceConfig(
                false, false, false, List.of(), List.of(), restorable, PersistenceConfig.EMPTY.tableShape()));
    }

    private static EntityMetadata entity(
        final boolean withTextColumn, final Set<CrudOperation> messagingOperations,
        final BulkDeliverySemantic delivery) {

        return entity(withTextColumn, messagingOperations, delivery, PersistenceFlags.NONE, PersistenceConfig.EMPTY);
    }

    private static EntityMetadata entity(
        final boolean withTextColumn, final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic delivery,
        final PersistenceFlags flags, final PersistenceConfig config) {

        final TypeName uuid = ClassName.get(UUID.class);
        final List<PropertyDescriptor> columns;

        if (withTextColumn) {

            columns = List
                .of(new PropertyDescriptor(METRIC, ClassName.get(String.class), List.of(), false, false, false, null));
        } else {

            columns = List.of();
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, TELEMETRY, ClassName.get(PACKAGE, TELEMETRY), ClassName.get(PACKAGE, TELEMETRY + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(columns, List.of())
            .api(CrudOperationSet.all(), "/telemetry")
            .persistence("telemetry", SourceKind.RECORD, flags, InheritanceInfo.NONE, config)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING),
                EnumSet.of(OutputAdapterKind.R2DBC), messagingOperations, delivery, null, null))
            .build();
    }
}
