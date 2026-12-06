/*
 * Copyright (C) 2026 daymor.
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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityReactiveMessagingFunctionalTestEmitter}: the reactive messaging action suite is emitted
 * exactly for a reactive message-driven entity over R2DBC that carries a messaging action it can assert.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityReactiveMessagingFunctionalTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String TELEMETRY = "Telemetry";

    /** The probe action's verb. */
    private static final String RENAME = "rename";

    /** The probe action's {@code String} parameter. */
    private static final String NEW_METRIC = "newMetric";

    /** The action suite's interface name. */
    private static final String ACTION_SUITE = "FTReactiveMessagingActionTest";

    /** The write suite's interface name. */
    private static final String WRITE_SUITE = "FTReactiveMessagingWriteTest";

    /** The events suite's interface name. */
    private static final String EVENTS_SUITE = "FTReactiveMessagingEventsTest";

    /** Assertion label for the write suite being emitted. */
    private static final String WRITE_MIXED_IN = "write suite mixed in";

    /** Assertion label for the write suite staying alongside another suite. */
    private static final String WRITE_STAYS = "write suite stays";

    /** The save operation name. */
    private static final String SAVE_OP = "SAVE";

    /** The update-by-id operation name. */
    private static final String UPDATE_OP = "UPDATE_BY_ID";

    /** The find-by-id operation name. */
    private static final String FIND_OP = "FIND_BY_ID";

    /** An {@code @Events} block publishing nothing. */
    private static final EventsConfig NO_EVENTS = EventsConfig.disabled();

    /** An {@code @Events} block publishing every lifecycle event. */
    private static final EventsConfig ALL_EVENTS = eventsOf(EventOperation.values());

    @Test
    void shouldEmitActionSuiteWhenReactiveMessagingEntityCarriesStringAction() {

        final String emitted = String.valueOf(emit(reactiveEntity(ActionShape.SELF_MUTATION)));

        assertThat(emitted).as("class").contains("class TelemetryMessagingFT");
        assertThat(emitted).as("action suite mixed in").contains(ACTION_SUITE);
        assertThat(emitted).as("function definition names the seed, the lifecycle and the action")
            .contains("spring.cloud.function.definition=telemetrySave;telemetryUpdate;telemetryDelete;telemetryRename");
        assertThat(emitted).as("reactive client injected").contains("DatabaseClient databaseClient");
        assertThat(emitted).as("table").contains("return \"telemetry\"");
        assertThat(emitted).as("action invocation").contains("MessagingActionInvocation(\"Rename\"");
        assertThat(emitted).as("test binder imported").contains("TestChannelBinderConfiguration.class");
        assertThat(emitted).as("no blocking data source").doesNotContain("DataSource");
    }

    @Test
    void shouldEmitWriteSuiteWhenReactiveEntityExposesSaveUpdateAndDelete() {

        final String emitted = String.valueOf(emit(reactiveEntity(ActionShape.SELF_MUTATION)));

        assertThat(emitted).as(WRITE_MIXED_IN).contains(WRITE_SUITE);
        assertThat(emitted).as("update payload hook").contains("getUpdatePayload(final String id)");
        assertThat(emitted).as("no events suite without @Events").doesNotContain(EVENTS_SUITE);
        assertThat(emitted).as("no recorder without @Events").doesNotContain("FTEventRecorder");
    }

    @Test
    void shouldEmitWriteSuiteAloneWhenEntityDeclaresNoAction() {

        final String emitted = String.valueOf(emit(entityOf(List.of(), CrudOperationSet.all(), NO_EVENTS)));

        assertThat(emitted).as(WRITE_MIXED_IN).contains(WRITE_SUITE);
        assertThat(emitted).as("no action suite").doesNotContain(ACTION_SUITE);
        assertThat(emitted).as("no action invocations").doesNotContain("messagingActionInvocations");
        assertThat(emitted).as("function definition names only the lifecycle")
            .contains("spring.cloud.function.definition=telemetrySave;telemetryUpdate;telemetryDelete\"");
    }

    @Test
    void shouldEmitEventsSuiteWhenReactiveEntityPublishesEveryLifecycleEvent() {

        final String emitted = String.valueOf(emit(entityOf(List.of(), CrudOperationSet.all(), ALL_EVENTS)));

        assertThat(emitted).as("events suite mixed in").contains(EVENTS_SUITE);
        assertThat(emitted).as("recorder configuration imported").contains("EventRecorderTestConfig.class");
        assertThat(emitted).as("recorder injected").contains("FTEventRecorder eventRecorder");
        assertThat(emitted).as("recorder accessor").contains("getEventRecorder()");
    }

    @Test
    void shouldNotEmitEventsSuiteWhenEntityPublishesOnlyCreated() {

        final String emitted
            = String.valueOf(emit(entityOf(List.of(), CrudOperationSet.all(), eventsOf(EventOperation.CREATED))));

        assertThat(emitted).as(WRITE_STAYS).contains(WRITE_SUITE);
        assertThat(emitted).as("events need all three events").doesNotContain(EVENTS_SUITE);
    }

    @Test
    void shouldNotEmitEventsSuiteWhenDeleteEventHasNoSnapshotSurface() {

        final CrudOperationSet withoutFind = CrudOperationSet.of(SAVE_OP, UPDATE_OP, "DELETE_BY_ID");

        final String emitted = String.valueOf(emit(entityOf(List.of(), withoutFind, ALL_EVENTS)));

        assertThat(emitted).as(WRITE_STAYS).contains(WRITE_SUITE);
        assertThat(emitted).as("the delete event cannot be built").doesNotContain(EVENTS_SUITE);
    }

    @Test
    void shouldEmitOnlyActionSuiteWhenUpdateAndDeleteAreNotExposed() {

        final CrudOperationSet saveOnly = CrudOperationSet.of(SAVE_OP, FIND_OP);

        final String emitted = String.valueOf(emit(entityOf(List.of(selfMutation()), saveOnly, NO_EVENTS)));

        assertThat(emitted).as("no write suite").doesNotContain(WRITE_SUITE);
        assertThat(emitted).as("action suite").contains(ACTION_SUITE);
        assertThat(emitted).as("function definition names the seed and the action only")
            .contains("spring.cloud.function.definition=telemetrySave;telemetryRename\"");
    }

    @Test
    void shouldNotEmitActionSuiteWhenEntityDeclaresNoStringAction() {

        final String emitted = String.valueOf(emit(reactiveEntity(ActionShape.QUERY)));

        assertThat(emitted).as("a read action is not driven over messaging")
            .doesNotContain(ACTION_SUITE)
            .doesNotContain("telemetryRename");
    }

    @Test
    void shouldNotEmitAnySuiteWhenEntityDeclaresNoActionAndNoWriteSurface() {

        final CrudOperationSet readOnly = CrudOperationSet.of(FIND_OP);

        assertThat(emit(entityOf(List.of(), readOnly, NO_EVENTS))).as("nothing to drive").isNull();
    }

    @Test
    void shouldNotEmitActionSuiteWhenEntityIsNotPersistedReactively() {

        assertThat(emit(entity(ActionShape.SELF_MUTATION, EnumSet.of(OutputAdapterKind.MESSAGING_REACTIVE))))
            .as("a store-free entity has no table to assert")
            .isNull();
    }

    @Test
    void shouldNotEmitActionSuiteWhenSaveFunctionCannotSeedRow() {

        final CrudOperationSet withoutSave = CrudOperationSet.of(FIND_OP, UPDATE_OP);

        assertThat(emit(entity(ActionShape.SELF_MUTATION, Set.of(OutputAdapterKind.R2DBC), withoutSave)))
            .as("no save function, no seeded row")
            .isNull();
    }

    private static JavaFile emit(final EntityMetadata metadata) {

        return EntityReactiveMessagingFunctionalTestEmitter.emit(metadata, BulkConfig.disabled(), "processor",
            GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata reactiveEntity(final ActionShape shape) {

        return entity(shape, EnumSet.of(OutputAdapterKind.R2DBC));
    }

    private static EntityMetadata entity(final ActionShape shape, final Set<OutputAdapterKind> outputs) {

        return entity(shape, outputs, CrudOperationSet.all());
    }

    private static EntityMetadata entity(
        final ActionShape shape, final Set<OutputAdapterKind> outputs, final CrudOperationSet operations) {

        return build(List.of(action(shape)), outputs, operations, NO_EVENTS);
    }

    private static EntityMetadata entityOf(
        final List<ActionDescriptor> actions, final CrudOperationSet operations, final EventsConfig events) {

        return build(actions, EnumSet.of(OutputAdapterKind.R2DBC), operations, events);
    }

    private static ActionDescriptor selfMutation() {

        return action(ActionShape.SELF_MUTATION);
    }

    private static EventsConfig eventsOf(final EventOperation... operations) {

        return new EventsConfig(true, EnumSet.copyOf(List.of(operations)), EventDeliveryPhase.AFTER_COMMIT, false,
            false);
    }

    private static ActionDescriptor action(final ActionShape shape) {

        final ActionEndpoint endpoint = new ActionEndpoint(RENAME, "POST", "", List.of(), false, "", "");
        return ActionDescriptor.of(RENAME, shape,
            List.of(new ActionDescriptor.Parameter(NEW_METRIC, ClassName.get(String.class))),
            TypeName.get(String.class), endpoint);
    }

    private static EntityMetadata build(
        final List<ActionDescriptor> actions, final Set<OutputAdapterKind> outputs, final CrudOperationSet operations,
        final EventsConfig events) {

        final TypeName uuid = ClassName.get(UUID.class);
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), events);
        return EntityMetadata.builder()
            .naming(PACKAGE, TELEMETRY, ClassName.get(PACKAGE, TELEMETRY), ClassName.get(PACKAGE, TELEMETRY + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(operations, "/telemetry")
            .persistence("telemetry", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.copyOf(outputs)))
            .actions(ActionCatalog.of(actions))
            .build();
    }
}
