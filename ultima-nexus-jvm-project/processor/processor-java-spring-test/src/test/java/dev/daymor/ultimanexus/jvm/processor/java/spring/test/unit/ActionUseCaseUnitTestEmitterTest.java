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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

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
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionUseCaseUnitTestEmitter} and its reactive peer.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionUseCaseUnitTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The declaration of the generated test class. */
    private static final String TEST_CLASS = "class TicketActionUseCaseTest";

    /** The declaration of the mocked entity. */
    private static final String ENTITY_MOCK = "private TicketModel entity";

    /** The probe static factory's name. */
    private static final String OPEN = "open";

    /** The probe self-mutation's name. */
    private static final String RETITLE = "retitle";

    /** The verb every probe action is declared with. */
    private static final String POST = "POST";

    /** The expectation that the publisher emits the entity and completes. */
    private static final String EXPECT_ENTITY = ".expectNext(entity).expectComplete().verify(TIMEOUT)";

    /** The property an owned entity reaches its owner through. */
    private static final String PARENT = "parent";

    /** The plan of an entity served by the reactive stack. */
    private static final AdapterPlan REACTIVE
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    /** The plan of an entity served by the blocking stack. */
    private static final AdapterPlan BLOCKING
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

    @Test
    void shouldDriveReactiveSelfMutationThroughStepVerifierWithBoundedWait() {

        final String source
            = String.valueOf(emit(REACTIVE, OwnershipConfig.none(), action(RETITLE, ActionShape.SELF_MUTATION)));

        assertThat(source).contains(TEST_CLASS)
            .contains("StepVerifier.create(ReactorFlow.toFlux(useCase.invoke(command)))")
            .contains(EXPECT_ENTITY)
            .contains("Duration TIMEOUT = Duration.ofSeconds(5)")
            .contains("new ReactiveWriteTransaction(null)")
            .contains("BDDMockito.then(source).should().retitle()")
            .doesNotContain("scopeResolver");
    }

    @Test
    void shouldFailTheReactiveInstanceActionAsNotFoundWhenItsRowIsMissing() {

        final String source
            = String.valueOf(emit(REACTIVE, OwnershipConfig.none(), action(RETITLE, ActionShape.SELF_MUTATION)));

        assertThat(source).contains("shouldRetitleFailAsNotFoundWhenTargetIsMissing")
            .contains("expectError(NotFoundException.class).verify(TIMEOUT)")
            .contains("BDDMockito.then(outputPort).shouldHaveNoMoreInteractions()");
    }

    @Test
    void shouldRunReactiveOwnedInstanceActionInsideTheCallersScope() {

        final String source = String
            .valueOf(emit(REACTIVE, OwnershipConfig.throughParent(PARENT), action(RETITLE, ActionShape.SELF_MUTATION)));

        assertThat(source).contains("private ReactiveScopeResolver scopeResolver")
            .contains("private OwnershipRegistry ownershipRegistry")
            .contains("ownershipRegistry.policyFor(\"Ticket\")")
            .contains("scopeResolver.scopeFor(ownershipPolicy)")
            .contains("new ReactiveWriteTransaction(null), scopeResolver, ownershipRegistry)")
            .contains("outputPort.findById(BDDMockito.any(), BDDMockito.eq(id))");
    }

    @Test
    void shouldCompareReactiveStaticQueryAgainstTheStaticMethodWithoutAnyCollaborator() {

        final String source
            = String.valueOf(emit(REACTIVE, OwnershipConfig.none(), action("describe", ActionShape.STATIC_QUERY)));

        assertThat(source).contains("new TicketDescribeUseCase()")
            .contains("expectNext(Optional.ofNullable(Ticket.describe()))")
            .doesNotContain("shouldDescribeFailAsNotFound");
    }

    @Test
    void shouldPersistTheFreshlyBuiltModelOfReactiveStaticFactory() {

        final String source
            = String.valueOf(emit(REACTIVE, OwnershipConfig.none(), action(OPEN, ActionShape.STATIC_FACTORY)));

        assertThat(source).contains("outputPort.save(entity)")
            .contains("BDDMockito.then(outputPort).should().save(entity)")
            .contains(ENTITY_MOCK);
    }

    @Test
    void shouldLeaveReactiveBulkActionsToTheFunctionalTier() {

        assertThat(emit(REACTIVE, OwnershipConfig.none(), action("sweep", ActionShape.BULK_MUTATION))).isNull();
    }

    @Test
    void shouldDriveReactiveTransitionBackedActionThroughTheCompareAndSetWrite() {

        final String source = String.valueOf(emit(transitioned(OwnershipConfig.none(), false, "")));

        assertThat(source).contains(TEST_CLASS)
            .contains("private TicketTransitions transitions")
            .contains(
                "new TicketRetitleUseCase(outputPort, actionMapper, transitions, new ReactiveWriteTransaction(null))")
            .contains("BDDMockito.given(transitions.permits(BDDMockito.any(), BDDMockito.eq(\"retitle\")))"
                + ".willReturn(true)")
            .contains("BDDMockito.given(outputPort.updateByIdIf(BDDMockito.any(), BDDMockito.any(), "
                + "BDDMockito.eq(entity))).willReturn(ReactorFlow.toFlow(Mono.just(entity)))")
            .contains(EXPECT_ENTITY)
            .contains("BDDMockito.then(outputPort).should().updateByIdIf(")
            .as("a transition moves the row through the compare-and-set write, never a plain save or update")
            .doesNotContain("outputPort.save(")
            .doesNotContain("outputPort.updateById(")
            .doesNotContain("transitionHistoryPort");
    }

    @Test
    void shouldRefuseReactiveTransitionWhenItsEventIsNotLegalAndWriteNothing() {

        final String source = String.valueOf(emit(transitioned(OwnershipConfig.none(), false, "")));

        assertThat(source).contains("shouldRetitleBeRefusedWhenItsEventIsNotLegal")
            .contains("BDDMockito.eq(\"retitle\"))).willReturn(false)")
            .contains("expectError(TransitionRejectedException.class).verify(TIMEOUT)");
    }

    @Test
    void shouldRefuseReactiveTransitionWhenAnotherTransitionWonTheCompareAndSet() {

        final String source = String.valueOf(emit(transitioned(OwnershipConfig.none(), true, "")));

        assertThat(source).contains("shouldRetitleBeRefusedWhenAConcurrentTransitionWon")
            .contains("BDDMockito.eq(entity))).willReturn(ReactorFlow.toFlow(Mono.empty()))")
            .contains("BDDMockito.then(transitionHistoryPort).shouldHaveNoInteractions()");
    }

    @Test
    void shouldRecordReactiveTransitionHistoryOnlyWhenTheEntityKeepsIt() {

        final String source = String.valueOf(emit(transitioned(OwnershipConfig.none(), true, "")));

        assertThat(source).contains("private ReactiveTransitionHistoryPort transitionHistoryPort")
            .contains("transitions, new ReactiveWriteTransaction(null), transitionHistoryPort)")
            .contains("BDDMockito.given(transitionHistoryPort.record(BDDMockito.any()))"
                + ".willReturn(ReactorFlow.toFlow(Mono.empty()))")
            .contains("BDDMockito.then(transitionHistoryPort).should().record(BDDMockito.any())");
    }

    @Test
    void shouldRefuseReactiveGuardedTransitionWhenItsGuardRejectsTheRow() {

        final String source = String.valueOf(emit(transitioned(OwnershipConfig.none(), false, "paid")));

        assertThat(source).contains("BDDMockito.given(source.paid()).willReturn(true)")
            .contains("shouldRetitleBeRefusedWhenItsGuardRejectsTheRow")
            .contains("BDDMockito.given(source.paid()).willReturn(false)");
    }

    @Test
    void shouldLeaveReactiveActionsOfAnUnsampleableIdentifierToTheFunctionalTier() {

        final EntityMetadata composite
            = metadata(REACTIVE, OwnershipConfig.none(), List.of(action(RETITLE, ActionShape.SELF_MUTATION)),
                StateMachineDescriptor.NONE, ClassName.get(PACKAGE, "TicketKey"));

        assertThat(emit(composite)).isNull();
    }

    @Test
    void shouldKeepTheBlockingEntityOnMockitoWithoutStepVerifier() {

        final String source
            = String.valueOf(emit(BLOCKING, OwnershipConfig.none(), action(RETITLE, ActionShape.SELF_MUTATION)));

        assertThat(source).contains(TEST_CLASS).doesNotContain("StepVerifier");
    }

    @Test
    void shouldDeclareTheEntityMockForBlockingStaticFactoryWithNoInstanceAction() {

        final String source
            = String.valueOf(emit(BLOCKING, OwnershipConfig.none(), action(OPEN, ActionShape.STATIC_FACTORY)));

        assertThat(source).contains(ENTITY_MOCK).doesNotContain("private Ticket source");
    }

    private static @Nullable
        JavaFile emit(final AdapterPlan plan, final OwnershipConfig ownership, final ActionDescriptor... actions) {

        return emit(metadata(plan, ownership, List.of(actions), StateMachineDescriptor.NONE, TypeName.get(UUID.class)));
    }

    private static @Nullable JavaFile emit(final EntityMetadata metadata) {

        return ActionUseCaseUnitTestEmitter.emit(
            FakeSourceType.of(PACKAGE + '.' + SIMPLE_NAME, SourceShape.RECORD, List.of(), List.of()), metadata,
            "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static
        EntityMetadata transitioned(final OwnershipConfig ownership, final boolean history, final String guard) {

        return metadata(REACTIVE, ownership, List.of(action(RETITLE, ActionShape.SELF_MUTATION)),
            new StateMachineDescriptor("status", ClassName.get(PACKAGE, "TicketStatus"), history,
                List.of(new TransitionDescriptor("OPEN", RETITLE, "CLOSED", guard, RETITLE))),
            TypeName.get(UUID.class));
    }

    private static ActionDescriptor action(final String name, final ActionShape shape) {

        return ActionDescriptor.of(name, shape, List.of(), ClassName.get(PACKAGE, SIMPLE_NAME),
            new ActionEndpoint(name, POST, "", List.of(), false, "", "AUTO"));
    }

    private static EntityMetadata metadata(
        final AdapterPlan plan, final OwnershipConfig ownership, final List<ActionDescriptor> actions,
        final StateMachineDescriptor stateMachine, final TypeName idType) {

        final ClassName ticket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ticket, ticket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor("subject", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(actions))
            .stateMachine(stateMachine)
            .adapterPlan(plan)
            .build();
    }
}
