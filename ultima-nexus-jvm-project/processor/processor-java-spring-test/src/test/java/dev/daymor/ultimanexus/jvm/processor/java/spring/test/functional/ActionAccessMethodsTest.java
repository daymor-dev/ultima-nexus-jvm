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
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link ActionAccessMethods} splits business actions
 * between the contract suite and the state-guard suite.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Ticket";

    /** The probe entity type. */
    private static final ClassName TICKET = ClassName.get(PACKAGE, SIMPLE_NAME);

    /** The state-path hook's name. */
    private static final String STATE_PATH_HOOK = "getActionGuardedStatePath";

    /** The state-guarded invocations hook's name. */
    private static final String GUARDED_HOOK = "stateGuardedActionInvocations";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "TicketFT";

    /** The probe action's method name and path segment. */
    private static final String RETITLE = "retitle";

    /** An empty member value. */
    private static final String EMPTY = "";

    @Test
    void shouldRouteSelfMutationToStateGuardSuiteWhenStateMachineEntityIsReadableById() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        ActionAccessMethods.addAll(test, metadata(stateMachine()), flags(true));

        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly(GUARDED_HOOK, STATE_PATH_HOOK);
        assertThat(test.methodSpecs.get(1).code.toString()).isEqualTo("return \"$.status\";\n");
        assertThat(test.methodSpecs.getFirst().code.toString()).contains("\"retitle\"");
        assertThat(ActionAccessMethods.mixins(metadata(stateMachine()), flags(true)))
            .containsExactly(SpringTestClassNames.FT_ACTION_STATE_GUARD_TEST);
    }

    @Test
    void shouldKeepSelfMutationInContractSuiteWhenEntityDeclaresNoStateMachine() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        ActionAccessMethods.addAll(test, metadata(StateMachineDescriptor.NONE), flags(true));

        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly("actionInvocations");
        assertThat(ActionAccessMethods.mixins(metadata(StateMachineDescriptor.NONE), flags(true)))
            .containsExactly(SpringTestClassNames.FT_ACTION_TEST);
    }

    @Test
    void shouldKeepSelfMutationInContractSuiteWhenEntityIsNotReadableById() {

        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        ActionAccessMethods.addAll(test, metadata(stateMachine()), flags(false));

        assertThat(test.methodSpecs).extracting(method -> method.name).doesNotContain(GUARDED_HOOK, STATE_PATH_HOOK);
    }

    private static StateMachineDescriptor stateMachine() {

        return new StateMachineDescriptor("status", ClassName.get(PACKAGE, "TicketStatus"), false,
            List.of(new TransitionDescriptor("OPEN", "close", "CLOSED", EMPTY, null)));
    }

    private static EntityMetadata metadata(final StateMachineDescriptor stateMachine) {

        final TypeName idType = TypeName.get(UUID.class);
        final ActionDescriptor retitle = ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION, List.of(), TICKET,
            new ActionEndpoint(RETITLE, "POST", EMPTY, List.of(), false, EMPTY, "AUTO"));

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, TICKET, TICKET)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor("subject", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(List.of(retitle)))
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
