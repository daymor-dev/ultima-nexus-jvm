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
 * Unit tests for the reactive use-case test of a lifecycle transition on an {@code @OwnedBy} entity: the load and the
 * compare-and-set write run in the scope the transition narrows the caller's to, and another subject's row is refused
 * and left unchanged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnedTransitionUnitTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The probe transition's event and method. */
    private static final String RETITLE = "retitle";

    /** The scope the caller resolves to on an entity with a second subject. */
    private static final String TWO_PARTY_CALLER
        = "final OwnershipScope callerScope = OwnershipScope.ownedOnly(\"owner\").withParty()";

    /** The scope the caller resolves to on an entity with a single owner. */
    private static final String ONE_PARTY_CALLER
        = "final OwnershipScope callerScope = OwnershipScope.ownedOnly(\"owner\")";

    /** The expectation that the load fails as not found. */
    private static final String EXPECT_NOT_FOUND = "expectError(NotFoundException.class).verify(TIMEOUT)";

    /** The verification that no effect ran on the history port. */
    private static final String NO_HISTORY = "BDDMockito.then(transitionHistoryPort).shouldHaveNoInteractions()";

    /** The state property of the probe entity. */
    private static final String STATUS = "status";

    /** The state type of the probe entity. */
    private static final String STATUS_TYPE = "TicketStatus";

    /** The state every probe transition leaves. */
    private static final String OPEN = "OPEN";

    /** The plan of an entity served by the reactive stack. */
    private static final AdapterPlan REACTIVE
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    @Test
    void shouldDriveOwnedTransitionInsideTheScopeItNarrowsToTheTransitionsParty() {

        final String source = String.valueOf(emit(oneParty(TransitionDescriptor.EITHER)));

        assertThat(source).contains("private ReactiveScopeResolver scopeResolver")
            .contains("private OwnershipRegistry ownershipRegistry")
            .contains("new TicketRetitleUseCase(outputPort, actionMapper, transitions, "
                + "new ReactiveWriteTransaction(null), transitionHistoryPort, scopeResolver, ownershipRegistry)")
            .contains(ONE_PARTY_CALLER)
            .contains("final OwnershipScope transitionScope = callerScope.transitionable()")
            .contains("BDDMockito.given(scopeResolver.scopeFor(ownershipPolicy)).willReturn(Mono.just(callerScope))")
            .as("the load runs in exactly the narrowed scope, so a wider or dropped scope fails the test")
            .contains("outputPort.findById(BDDMockito.eq(transitionScope), BDDMockito.eq(id))")
            .as("the compare-and-set write names the same narrowed scope")
            .contains("outputPort.updateByIdIf(BDDMockito.eq(transitionScope), BDDMockito.eq(id), "
                + "BDDMockito.any(), BDDMockito.eq(entity))")
            .doesNotContain("outputPort.findById(BDDMockito.any()");
    }

    @Test
    void shouldNarrowTheScopeOfTwoPartyEntityToThePartyEachTransitionIsReservedTo() {

        final String owner = String.valueOf(emit(twoParty(TransitionDescriptor.OWNER)));
        final String party = String.valueOf(emit(twoParty(TransitionDescriptor.PARTY)));

        assertThat(owner).contains(TWO_PARTY_CALLER)
            .contains("final OwnershipScope transitionScope = callerScope.ownerOnly()");
        assertThat(party).contains(TWO_PARTY_CALLER)
            .contains("final OwnershipScope transitionScope = callerScope.partyOnly()");
    }

    @Test
    void shouldRefuseAnotherSubjectsRowAsNotFoundAndLeaveItUnchanged() {

        final String source = String.valueOf(emit(oneParty(TransitionDescriptor.EITHER)));

        assertThat(source).contains("shouldRetitleFailAsNotFoundForARowOutsideTheCallersScope")
            .contains("BDDMockito.given(outputPort.findById(BDDMockito.eq(transitionScope), BDDMockito.eq(id)))"
                + ".willReturn(ReactorFlow.toFlow(Mono.empty()))")
            .contains(EXPECT_NOT_FOUND)
            .as("nothing is written and no effect runs for a row the caller cannot reach")
            .contains("BDDMockito.then(outputPort).shouldHaveNoMoreInteractions()")
            .contains(NO_HISTORY);
    }

    @Test
    void shouldRefuseTheWriteWhenTheStoreMatchesNoRowInTheNarrowedScope() {

        final String source = String.valueOf(emit(oneParty(TransitionDescriptor.EITHER)));

        assertThat(source).contains("shouldRetitleBeRefusedWhenAConcurrentTransitionWon")
            .contains("BDDMockito.eq(entity))).willReturn(ReactorFlow.toFlow(Mono.empty()))")
            .contains(NO_HISTORY);
    }

    @Test
    void shouldEmitNoOutsideScopeTestForEntityThatIsNotOwned() {

        assertThat(String.valueOf(emit(unowned()))).doesNotContain("OutsideTheCallersScope")
            .doesNotContain("scopeResolver");
    }

    private static @Nullable JavaFile emit(final EntityMetadata metadata) {

        return ActionUseCaseUnitTestEmitter.emit(
            FakeSourceType.of(PACKAGE + '.' + SIMPLE_NAME, SourceShape.RECORD, List.of(), List.of()), metadata,
            "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata oneParty(final String by) {

        return metadata(OwnershipConfig.throughParent("parent"), by);
    }

    private static EntityMetadata twoParty(final String by) {

        return metadata(new OwnershipConfig(true, "requester", List.of(), false, "", "", "driver", List.of()), by);
    }

    private static EntityMetadata unowned() {

        return metadata(OwnershipConfig.none(), TransitionDescriptor.EITHER);
    }

    private static EntityMetadata metadata(final OwnershipConfig ownership, final String by) {

        final ClassName ticket = ClassName.get(PACKAGE, SIMPLE_NAME);
        final TypeName idType = TypeName.get(UUID.class);
        final ActionDescriptor action = ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION, List.of(), ticket,
            new ActionEndpoint(RETITLE, "POST", "", List.of(), false, "", "AUTO"));

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ticket, ticket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor("subject", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(List.of(action)))
            .stateMachine(new StateMachineDescriptor(STATUS, ClassName.get(PACKAGE, STATUS_TYPE), true,
                List.of(new TransitionDescriptor(OPEN, RETITLE, "CLOSED", "", RETITLE, "", false, by))))
            .adapterPlan(REACTIVE)
            .build();
    }
}
