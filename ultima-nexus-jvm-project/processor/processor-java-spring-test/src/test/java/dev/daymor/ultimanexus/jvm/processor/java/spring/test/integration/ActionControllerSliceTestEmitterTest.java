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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionControllerSliceTestEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionControllerSliceTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The probe action's name and path segment. */
    private static final String RETITLE = "retitle";

    /** The bulk probe action's name. */
    private static final String ARCHIVE = "archive";

    /** The verb every probe action is declared with unless a test says otherwise. */
    private static final String POST = "POST";

    /** The plan of an entity served by the reactive REST stack. */
    private static final AdapterPlan REACTIVE
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    @Test
    void shouldEmitMockMvcSliceWhenActionEntityIsServedByBlockingStack() {

        final JavaFile file
            = emit(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)));

        assertThat(String.valueOf(file)).contains("TicketActionControllerIT").contains("WebMvcTest(");
    }

    @Test
    void shouldEmitWebFluxSliceWhenActionEntityIsServedByReactiveStack() {

        final String source = String.valueOf(emit(REACTIVE));

        assertThat(source).contains("class TicketActionControllerIT")
            .contains("WebFluxTest(")
            .contains("controllers = TicketActionController.class")
            .contains("private WebTestClient webTestClient")
            .doesNotContain("MockMvc")
            .doesNotContain("WebMvcTest");
    }

    @Test
    void shouldMockEveryUseCaseTheReactiveControllerIsConstructedFrom() {

        final String source = String.valueOf(emit(REACTIVE, action(RETITLE, ActionShape.SELF_MUTATION, POST, false),
            action(ARCHIVE, ActionShape.BULK_MUTATION, POST, false)));

        assertThat(source).contains("@MockitoBean\n    private TicketRetitleUseCase ticketRetitleUseCase;")
            .contains("@MockitoBean\n    private TicketArchiveUseCase ticketArchiveUseCase;");
    }

    @Test
    void shouldAssertTheCommandTheReactiveRequestBindsInsteadOfOnlyTheRoute() {

        final String source = String.valueOf(emit(REACTIVE));

        assertThat(source)
            .contains("new TicketRetitleCommand(UUID.fromString(\"00000000-0000-0000-0000-000000000000\"))")
            .contains("ticketRetitleUseCase.invoke(BDDMockito.any())")
            .contains(".uri(\"/tickets/00000000-0000-0000-0000-000000000000/retitle\")")
            .contains("BDDMockito.then(ticketRetitleUseCase).should().invoke(expected)");
    }

    @Test
    void shouldExpectNoContentFromReactiveVoidAction() {

        final String source = String.valueOf(emit(REACTIVE, action("close", ActionShape.VOID, POST, false)));

        assertThat(source).contains("expectStatus().isNoContent()");
    }

    @Test
    void shouldSendTheDeclaredVerbIncludingPatch() {

        final String source = String.valueOf(emit(REACTIVE, action("peek", ActionShape.QUERY, "GET", false),
            action("amend", ActionShape.SELF_MUTATION, "PATCH", false)));

        assertThat(source)
            .contains("method(HttpMethod.GET).uri(\"/tickets/00000000-0000-0000-0000-000000000000/peek\")")
            .contains("method(HttpMethod.PATCH).uri(\"/tickets/00000000-0000-0000-0000-000000000000/amend\")");
    }

    @Test
    void shouldSendTheSampledJsonBodyOfReactiveAction() {

        final String source = String.valueOf(emit(REACTIVE, action("rename", ActionShape.SELF_MUTATION, POST, true)));

        assertThat(source).contains(".contentType(MediaType.APPLICATION_JSON).bodyValue(")
            .contains("new TicketRenameCommand(UUID.fromString(\"00000000-0000-0000-0000-000000000000\"), "
                + "\"Sample Title\")");
    }

    @Test
    void shouldSkipReactiveSliceWhenOnlyBulkActionsExist() {

        assertThat(emit(REACTIVE, action(ARCHIVE, ActionShape.BULK_MUTATION, POST, false))).isNull();
    }

    @Test
    void shouldSkipReactiveSliceWhenTheEntityExposesNoReactiveRest() {

        assertThat(emit(new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.R2DBC))))
            .isNull();
    }

    @Test
    void shouldLeaveTransitionBackedActionToTheTransitionController() {

        final EntityMetadata metadata
            = metadata(REACTIVE, List.of(action(RETITLE, ActionShape.SELF_MUTATION, POST, false)),
                new StateMachineDescriptor("status", ClassName.get(PACKAGE, "TicketStatus"), false,
                    List.of(new TransitionDescriptor("OPEN", RETITLE, "CLOSED", "", RETITLE))));

        assertThat(emit(metadata)).isNull();
    }

    private static @Nullable JavaFile emit(final AdapterPlan plan, final ActionDescriptor... actions) {

        if (actions.length == 0) {

            return emit(metadata(plan, List.of(action(RETITLE, ActionShape.SELF_MUTATION, POST, false)),
                StateMachineDescriptor.NONE));
        }
        return emit(metadata(plan, List.of(actions), StateMachineDescriptor.NONE));
    }

    private static @Nullable JavaFile emit(final EntityMetadata metadata) {

        return ActionControllerSliceTestEmitter.emit(
            FakeSourceType.of(PACKAGE + '.' + SIMPLE_NAME, SourceShape.RECORD, List.of(), List.of()), metadata, flags(),
            "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static ActionDescriptor action(
        final String name, final ActionShape shape, final String verb, final boolean withTitle) {

        final ClassName ticket = ClassName.get(PACKAGE, SIMPLE_NAME);
        final List<ActionDescriptor.Parameter> parameters;

        if (withTitle) {

            parameters = List.of(new ActionDescriptor.Parameter("title", ClassName.get(String.class)));
        } else {

            parameters = List.of();
        }
        return ActionDescriptor.of(name, shape, parameters, ticket,
            new ActionEndpoint(name, verb, "", List.of(), false, "", "AUTO"));
    }

    private static EntityMetadata metadata(
        final AdapterPlan plan, final List<ActionDescriptor> actions, final StateMachineDescriptor stateMachine) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName ticket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ticket, ticket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor("subject", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(actions))
            .stateMachine(stateMachine)
            .adapterPlan(plan)
            .build();
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, false, false),
            ControllerSurfaceFlags.Queries.NONE, new ControllerSurfaceFlags.Writes(true, false, false, false, true),
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
