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

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionStateGuardAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionStateGuardAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The probe entity type. */
    private static final ClassName TICKET = ClassName.get(PACKAGE, SIMPLE_NAME);

    /** An empty member value. */
    private static final String EMPTY = "";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "TicketFT";

    /** A synchronous self-mutation on a persisted target. */
    private static final ActionDescriptor RETITLE = action("retitle", ActionShape.SELF_MUTATION, EMPTY);

    /** An asynchronous self-mutation. */
    private static final ActionDescriptor ESCALATE = action("escalate", ActionShape.SELF_MUTATION, "POLL");

    /** A read-only action. */
    private static final ActionDescriptor SUMMARY = action("summary", ActionShape.QUERY, EMPTY);

    /** A collection-level factory. */
    private static final ActionDescriptor DRAFT = action("draft", ActionShape.STATIC_FACTORY, EMPTY);

    @Test
    void shouldGuardOnlySynchronousSelfMutationWhenStateMachineEntityIsReadableById() {

        final List<ActionDescriptor> guarded = ActionStateGuardAccessMethods.guardedActions(metadata(stateMachine()),
            flags(true), List.of(RETITLE, ESCALATE, SUMMARY, DRAFT));

        assertThat(guarded).containsExactly(RETITLE);
        assertThat(ActionStateGuardAccessMethods.mixinOf(guarded))
            .contains(SpringTestClassNames.FT_ACTION_STATE_GUARD_TEST);
    }

    @Test
    void shouldGuardNothingWhenEntityIsNotReadableById() {

        final List<ActionDescriptor> guarded
            = ActionStateGuardAccessMethods.guardedActions(metadata(stateMachine()), flags(false), List.of(RETITLE));

        assertThat(guarded).isEmpty();
        assertThat(ActionStateGuardAccessMethods.mixinOf(guarded)).isEmpty();
    }

    @Test
    void shouldGuardNothingWhenEntityDeclaresNoStateMachine() {

        final List<ActionDescriptor> guarded = ActionStateGuardAccessMethods
            .guardedActions(metadata(StateMachineDescriptor.NONE), flags(true), List.of(RETITLE));

        assertThat(guarded).isEmpty();
    }

    @Test
    void shouldAddInvocationsAndStatePathHooksWhenActionsAreGuarded() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        ActionStateGuardAccessMethods.addAll(test, metadata(stateMachine()), List.of(RETITLE));

        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactly("stateGuardedActionInvocations", "getActionGuardedStatePath");
        assertThat(test.methodSpecs.get(1).code.toString()).isEqualTo("return \"$.status\";\n");
    }

    @Test
    void shouldAddNoHookWhenNoActionIsGuarded() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        ActionStateGuardAccessMethods.addAll(test, metadata(stateMachine()), List.of());

        assertThat(test.methodSpecs).isEmpty();
    }

    private static ActionDescriptor action(final String name, final ActionShape shape, final String asyncMode) {

        return ActionDescriptor.of(name, shape, List.of(), TICKET,
            new ActionEndpoint(name, "POST", EMPTY, List.of(), false, asyncMode, "AUTO"));
    }

    private static StateMachineDescriptor stateMachine() {

        return new StateMachineDescriptor("status", ClassName.get(PACKAGE, "TicketStatus"), false,
            List.of(new TransitionDescriptor("OPEN", "close", "CLOSED", EMPTY, null)));
    }

    private static EntityMetadata metadata(final StateMachineDescriptor stateMachine) {

        final TypeName idType = TypeName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, TICKET, TICKET)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .stateMachine(stateMachine)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean findById) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(findById, false, false, false),
            ControllerSurfaceFlags.Queries.NONE, new ControllerSurfaceFlags.Writes(true, false, false, false, true),
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
