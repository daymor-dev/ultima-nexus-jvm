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
 * Unit tests for the blocking use-case test of a lifecycle transition on an {@code @OwnedBy} entity with a second
 * subject: the generated use case runs inside the party its transition is reserved to, which the test asserts from
 * inside the store calls, so a use case that ran outside it fails.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlockingOwnedTransitionUnitTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The probe transition's event and method. */
    private static final String RETITLE = "retitle";

    /** The scope the caller resolves to on an entity with a second subject, one that reads shared rows. */
    private static final String CALLER = "OwnershipScope.ownedAndShared(\"owner\").withParty()";

    /** The state property of the probe entity. */
    private static final String STATUS = "status";

    /** The plan of an entity served by the blocking stack. */
    private static final AdapterPlan BLOCKING
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

    @Test
    void shouldAssertThePartyInForceFromInsideTheLoadAndTheWrite() {

        final String source = String.valueOf(emit(twoParty(TransitionDescriptor.PARTY)));

        assertThat(source).contains("BDDMockito.given(outputPort.findById(BDDMockito.any())).willAnswer(")
            .contains(
                "Assertions.assertThat(TransitionScopes.read(" + CALLER + ")).isEqualTo(" + CALLER + ".partyOnly())")
            .contains("return Optional.of(entity)")
            .contains("BDDMockito.given(outputPort.updateByIdIf(BDDMockito.any(), BDDMockito.any(), "
                + "BDDMockito.eq(entity))).willAnswer(");
    }

    @Test
    void shouldAssertTheOwnerNarrowingForTransitionReservedToTheOwner() {

        assertThat(String.valueOf(emit(twoParty(TransitionDescriptor.OWNER)))).contains(CALLER + ".ownerOnly())");
    }

    @Test
    void shouldAssertTheEitherNarrowingForTransitionEitherPartyMayDrive() {

        assertThat(String.valueOf(emit(twoParty(TransitionDescriptor.EITHER)))).contains(CALLER + ".transitionable())");
    }

    @Test
    void shouldLeaveTheStoresPlainWhenTheEntityHasNoSecondSubject() {

        final String source
            = String.valueOf(emit(metadata(OwnershipConfig.throughParent("parent"), TransitionDescriptor.EITHER)));

        assertThat(source).doesNotContain("TransitionScopes")
            .contains("BDDMockito.given(outputPort.findById(BDDMockito.any())).willReturn(Optional.of(entity))");
    }

    private static @Nullable JavaFile emit(final EntityMetadata metadata) {

        return ActionUseCaseUnitTestEmitter.emit(
            FakeSourceType.of(PACKAGE + '.' + SIMPLE_NAME, SourceShape.RECORD, List.of(), List.of()), metadata,
            "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata twoParty(final String by) {

        return metadata(new OwnershipConfig(true, "requester", List.of(), false, "", "", "approver", List.of()), by);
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
            .stateMachine(new StateMachineDescriptor(STATUS, ClassName.get(PACKAGE, "TicketStatus"), false,
                List.of(new TransitionDescriptor("OPEN", RETITLE, "CLOSED", "", RETITLE, "", false, by))))
            .adapterPlan(BLOCKING)
            .build();
    }
}
