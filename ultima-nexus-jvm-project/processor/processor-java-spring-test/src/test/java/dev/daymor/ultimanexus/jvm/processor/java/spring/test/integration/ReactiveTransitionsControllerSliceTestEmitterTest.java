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
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveTransitionsControllerSliceTestEmitter}: the slice test of the controller that serves
 * the lifecycle transitions of a reactive entity, which the action controller slice leaves out.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveTransitionsControllerSliceTestEmitterTest {

    /** The package of the entity under test. */
    private static final String PACKAGE = "com.example";

    /** The declaration of the generated slice test. */
    private static final String CONTROLLER_IT = "class TicketTransitionsControllerIT";

    /** The method-backed transition's generated test. */
    private static final String RETITLE_TEST = "shouldRetitleBindAndInvokeItsUseCase";

    /** The property an owned entity reaches its owner through. */
    private static final String PARENT = "parent";

    /** The simple name of the entity under test. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The state both transitions leave. */
    private static final String OPEN = "OPEN";

    /** The method-backed transition event. */
    private static final String RETITLE = "retitle";

    /** The type-level transition event. */
    private static final String CANCEL = "cancel";

    /** The plan of an entity served by the reactive stack. */
    private static final AdapterPlan REACTIVE
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    @Test
    void shouldSliceTheTransitionsControllerWithEveryCollaboratorItIsConstructedFrom() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.none(), true)));

        assertThat(source).contains(CONTROLLER_IT)
            .contains("controllers = TicketTransitionsController.class")
            .contains("private ReactiveInputPortFindById<UUID, Ticket> findByIdPort")
            .contains("private TicketTransitions transitions")
            .contains("private TicketRetitleUseCase retitleUseCase")
            .as("a type-level transition has a use case of its own, mocked although it is driven the same way")
            .contains("private TicketCancelUseCase cancelUseCase");
    }

    @Test
    void shouldPostMethodBackedTransitionWithItsSampledBodyAndAssertTheCommandItBinds() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.none(), true)));

        assertThat(source).contains(RETITLE_TEST)
            .contains("new TicketRetitleCommand(UUID.fromString(")
            .contains("webTestClient.post().uri(\"/tickets/")
            .contains("/retitle\").contentType(MediaType.APPLICATION_JSON).bodyValue(\"{\\\"title\\\":")
            .contains("BDDMockito.then(retitleUseCase).should().invoke(expected)");
    }

    @Test
    void shouldPostTypeLevelTransitionWithNoBodyAndTheIdOnlyCommand() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.none(), true)));

        assertThat(source).contains("shouldCancelBindAndInvokeItsUseCase")
            .contains("final TicketCancelCommand expected = new TicketCancelCommand(UUID.fromString(")
            .contains("/cancel\").exchange().expectStatus().is2xxSuccessful()")
            .contains("BDDMockito.then(cancelUseCase).should().invoke(expected)");
    }

    @Test
    void shouldSliceTheTransitionsControllerOfAnOwnedEntityWithTheBeansItResolvesItsScopeFrom() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.throughParent(PARENT), true)));

        assertThat(source).contains(CONTROLLER_IT)
            .contains("private ReactiveInputPortFindByIdOwned<UUID, Ticket> findByIdPort")
            .contains("private ReactiveScopeResolver scopeResolver")
            .as("the controller reads its policy from the registry when it is built, so the slice supplies a real one")
            .contains("@Import(TicketEntityOwnershipContribution.class)")
            .contains("static class OwnershipBeans")
            .contains("OwnershipRegistry ownershipRegistry(final TicketEntityOwnershipContribution contribution)")
            .contains("return OwnershipRegistry.of(List.of(contribution))")
            .contains(RETITLE_TEST);
    }

    @Test
    void shouldProveTheTransitionsReadRunsInsideTheCallersScope() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.throughParent(PARENT), true)));

        assertThat(source).contains("shouldAnswerTheLegalEventsOfARowInTheCallersScope")
            .contains("final OwnershipScope scope = OwnershipScope.ownedOnly(\"owner\")")
            .contains("BDDMockito.given(scopeResolver.scopeFor(BDDMockito.any())).willReturn(Mono.just(scope))")
            .as("the row is reachable in exactly this scope: a controller that dropped it reads nothing")
            .contains("BDDMockito.given(findByIdPort.findById(BDDMockito.eq(scope), BDDMockito.eq(id)))"
                + ".willReturn(ReactorFlow.toFlow(Mono.just(row)))")
            .contains("BDDMockito.given(transitions.legalEvents(BDDMockito.any())).willReturn(Set.of(\"retitle\"))")
            .contains("webTestClient.get().uri(\"/tickets/")
            .contains("/transitions\").exchange().expectStatus().isOk()");
    }

    @Test
    void shouldNotSupplyOwnershipBeansOrScopedReadForEntityThatIsNotOwned() {

        final String source = String.valueOf(emit(metadata(REACTIVE, OwnershipConfig.none(), true)));

        assertThat(source).doesNotContain("scopeResolver")
            .doesNotContain("OwnershipBeans")
            .doesNotContain("shouldAnswerTheLegalEvents");
    }

    @Test
    void shouldEmitNothingForAnEntityWithNoStateMachine() {

        assertThat(emit(metadata(REACTIVE, OwnershipConfig.none(), false))).isNull();
    }

    private static @Nullable JavaFile emit(final EntityMetadata metadata) {

        return ReactiveTransitionsControllerSliceTestEmitter.emit(metadata, "test.Processor",
            GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata metadata(
        final AdapterPlan plan, final OwnershipConfig ownership, final boolean withStateMachine) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName ticket = ClassName.get(PACKAGE, SIMPLE_NAME);
        final ActionDescriptor retitle = ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION,
            List.of(new ActionDescriptor.Parameter("title", ClassName.get(String.class))), ticket,
            new ActionEndpoint(RETITLE, "POST", "", List.of(), false, "", "AUTO"));
        final StateMachineDescriptor stateMachine;

        if (withStateMachine) {

            stateMachine = new StateMachineDescriptor("status", ClassName.get(PACKAGE, "TicketStatus"), false,
                List.of(new TransitionDescriptor(OPEN, RETITLE, OPEN, "", RETITLE),
                    new TransitionDescriptor(OPEN, CANCEL, "CLOSED", "", null)));
        } else {

            stateMachine = StateMachineDescriptor.NONE;
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ticket, ticket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor("subject", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(List.of(retitle)))
            .stateMachine(stateMachine)
            .adapterPlan(plan)
            .build();
    }
}
