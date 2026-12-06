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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.ClassName;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendActionAccessorGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendActionAccessorGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Frontend subpackage the accessor is emitted into. */
    private static final String FRONTEND_PACKAGE = "com.example.frontend";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Widget";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The generated typed-client type the accessor delegates to. */
    private static final ClassName CLIENT_TYPE = ClassName.get("com.example.client", "WidgetClient");

    /** The generated accessor simple name. */
    private static final String ACCESSOR_NAME = "WidgetFrontendActionAccessor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The no-argument, single-target business action that renders as a button. */
    private static final String ARCHIVE = "archive";

    /** A parameterised action that must not render as a button. */
    private static final String RELABEL = "relabel";

    /** A no-arg action that also backs a state-machine transition, so it must not render as an action button. */
    private static final String SUBMIT = "submit";

    /** The HTTP method the sample actions map to. */
    private static final String POST = "POST";

    /** An empty endpoint attribute the builder requires but the test does not exercise. */
    private static final String EMPTY = "";

    /** The initial lifecycle state both sample transitions leave from. */
    private static final String DRAFT = "DRAFT";

    @Test
    void shouldEmitComponentImplementingTheNeutralActionSeamOverTheClient() {

        final String code = generate();

        assertThat(code).as("package").contains("package com.example.frontend");
        assertThat(code).as("spring component").contains("@Component");
        assertThat(code).as("implements the neutral seam").contains("implements FrontendActionAccessor<UUID>");
        assertThat(code).as("holds the transport").contains("private final ClientTransport transport");
    }

    @Test
    void shouldSurfaceOnlyNoArgSingleTargetNonTransitionActions() {

        final String code = generate();

        assertThat(code).as("the no-arg single-target action is offered")
            .contains("new UiAction(\"Archive\", UiActionKind.SUBMIT, null, \"archive\", false, null)");
        assertThat(code).as("the parameterised action is not offered as a button").doesNotContain(RELABEL);
        assertThat(code).as("a transition-backed action is driven through the transition seam, not offered here")
            .doesNotContain(SUBMIT);
    }

    @Test
    void shouldInvokeEachActionThroughItsMatchingClientMethod() {

        final String code = generate();

        assertThat(code).as("invokes the action through its matching client method")
            .contains("case \"archive\" -> new WidgetClient(transport).archive(id)");
        assertThat(code).as("rejects an unknown action").contains("Unknown action: ");
    }

    private static String generate() {

        return new FrontendActionAccessorGenerator(metadata(), PROCESSOR_NAME, CLIENT_TYPE, FRONTEND_PACKAGE,
            ACCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata() {

        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME);
        final ActionDescriptor archive = ActionDescriptor.of(ARCHIVE, ActionShape.SELF_MUTATION, List.of(), entityType,
            new ActionEndpoint(ARCHIVE, POST, EMPTY, List.of(), false, EMPTY, EMPTY));
        final ActionDescriptor relabel = ActionDescriptor.of(RELABEL, ActionShape.SELF_MUTATION,
            List.of(new ActionDescriptor.Parameter("newName", ClassName.get(String.class))), entityType,
            new ActionEndpoint(RELABEL, POST, EMPTY, List.of(), false, EMPTY, EMPTY));
        final ActionDescriptor submit = ActionDescriptor.of(SUBMIT, ActionShape.SELF_MUTATION, List.of(), entityType,
            new ActionEndpoint(SUBMIT, POST, EMPTY, List.of(), false, EMPTY, EMPTY));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, entityType, ClassName.get(PACKAGE_NAME, "WidgetEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/widgets")
            .persistence("widget", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .actions(ActionCatalog.of(List.of(archive, relabel, submit)))
            .stateMachine(stateMachine())
            .build();
    }

    private static StateMachineDescriptor stateMachine() {

        return new StateMachineDescriptor("status", ClassName.get(PACKAGE_NAME, "WidgetStatus"), false,
            List.of(new TransitionDescriptor(DRAFT, SUBMIT, "SUBMITTED", EMPTY, SUBMIT),
                new TransitionDescriptor(DRAFT, "cancel", "CANCELLED", EMPTY, null)));
    }
}
