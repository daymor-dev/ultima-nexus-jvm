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
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendTransitionAccessorGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendTransitionAccessorGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Frontend subpackage the accessor is emitted into. */
    private static final String FRONTEND_PACKAGE = "com.example.frontend";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The generated typed-client type the accessor delegates to. */
    private static final ClassName CLIENT_TYPE = ClassName.get("com.example.client", "OrderClient");

    /** The generated accessor simple name. */
    private static final String ACCESSOR_NAME = "OrderFrontendTransitionAccessor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The first lifecycle event. */
    private static final String SUBMIT = "submit";

    /** The second lifecycle event. */
    private static final String SHIP = "ship";

    /** The state the submit event lands in. */
    private static final String SUBMITTED = "SUBMITTED";

    @Test
    void shouldEmitComponentImplementingTheNeutralTransitionSeamOverTheClient() {

        final String code = generate();

        assertThat(code).as("package").contains("package com.example.frontend");
        assertThat(code).as("spring component").contains("@Component");
        assertThat(code).as("implements the neutral seam").contains("implements FrontendTransitionAccessor<UUID>");
        assertThat(code).as("holds the transport").contains("private final ClientTransport transport");
    }

    @Test
    void shouldDelegateAvailableTransitionsToTheClient() {

        final String code = generate();

        assertThat(code).as("availableTransitions delegates to the client")
            .contains("return new OrderClient(transport).availableTransitions(id)");
    }

    @Test
    void shouldFireEachEventThroughItsMatchingClientMethod() {

        final String code = generate();

        assertThat(code).as("fires each event through its matching client method")
            .contains(fireArm(SUBMIT))
            .contains(fireArm(SHIP));
        assertThat(code).as("rejects an unknown event").contains("Unknown transition: ");
    }

    private static String fireArm(final String event) {

        return "case \"" + event + "\" -> new OrderClient(transport)." + event + "(id)";
    }

    private static String generate() {

        return new FrontendTransitionAccessorGenerator(metadata(), PROCESSOR_NAME, CLIENT_TYPE, FRONTEND_PACKAGE,
            ACCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata() {

        final StateMachineDescriptor stateMachine
            = new StateMachineDescriptor("status", ClassName.get(PACKAGE_NAME, "OrderStatus"), false,
                List.of(new TransitionDescriptor("DRAFT", SUBMIT, SUBMITTED, "", SUBMIT),
                    new TransitionDescriptor(SUBMITTED, SHIP, "SHIPPED", "paid", SHIP)));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "OrderEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("order", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .stateMachine(stateMachine)
            .build();
    }
}
