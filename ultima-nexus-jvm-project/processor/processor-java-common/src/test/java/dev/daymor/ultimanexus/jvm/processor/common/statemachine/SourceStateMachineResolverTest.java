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

package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @StateMachine} resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceStateMachineResolverTest {

    /** The {@code @StateMachine} annotation FQN. */
    private static final String STATE_MACHINE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StateMachine";

    /** The {@code @Transition} annotation FQN. */
    private static final String TRANSITION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Transition";

    /** The {@code @Transitions} container annotation FQN. */
    private static final String TRANSITIONS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Transitions";

    /** The qualified name of the type under resolution. */
    private static final String ORDER_FQN = "com.example.Order";

    /** The state-carrying component name. */
    private static final String STATUS_FIELD = "status";

    /** The state enum's qualified name. */
    private static final String STATUS_ENUM = "com.example.OrderStatus";

    /** The attribute naming the state component. */
    private static final String FIELD_ATTR = "field";

    /** The attribute naming the source state. */
    private static final String FROM_ATTR = "from";

    /** The attribute naming the target state. */
    private static final String TO_ATTR = "to";

    /** The attribute naming the event. */
    private static final String ON_ATTR = "on";

    /** The attribute holding repeated transitions. */
    private static final String VALUE_ATTR = "value";

    /** The source state the probes declare. */
    private static final String NEW_STATE = "NEW";

    /** The target state the probes declare. */
    private static final String PAID_STATE = "PAID";

    /** The business method carrying a transition. */
    private static final String PAY_METHOD = "pay";

    /** The return type every probe method declares. */
    private static final String VOID_TYPE = "void";

    /** The event a type-level transition names. */
    private static final String EXPIRE_EVENT = "expire";

    /** A second event, proving the container carries every entry. */
    private static final String REFUND_EVENT = "refund";

    /** An event name that overrides the method name. */
    private static final String SETTLE_EVENT = "settle";

    /** The guard the probe declares. */
    private static final String GUARD_NAME = "isFunded";

    /** The attribute naming the initial state. */
    private static final String INITIAL_ATTR = "initial";

    /** A state no transition of the probe enters. */
    private static final String UNKNOWN_STATE = "DRAFT";

    /** A state-field name the entity does not declare. */
    private static final String MISSING_FIELD = "missing";

    private static FakeSourceProperty statusComponent() {

        return FakeSourceProperty.of(STATUS_FIELD, STATUS_ENUM);
    }

    private static FakeSourceAnnotation stateMachine() {

        return FakeSourceAnnotation.of(STATE_MACHINE_FQN).with(FIELD_ATTR, STATUS_FIELD);
    }

    private static FakeSourceAnnotation transition() {

        return FakeSourceAnnotation.of(TRANSITION_FQN).with(FROM_ATTR, NEW_STATE).with(TO_ATTR, PAID_STATE);
    }

    private static FakeSourceType order(final List<FakeSourceMethod> methods) {

        return FakeSourceType.withProperties(ORDER_FQN, SourceShape.RECORD, List.of(statusComponent()), methods);
    }

    @Test
    @DisplayName("Should report no state machine when the annotation is absent")
    void shouldReportNoStateMachineWhenAnnotationAbsent() {

        // Act
        final StateMachineDescriptor descriptor
            = SourceStateMachineResolver.resolve(order(List.of()), new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor).isEqualTo(StateMachineDescriptor.NONE);
    }

    @Test
    @DisplayName("Should resolve the state enum from the named component")
    void shouldResolveStateEnumFromNamedComponent() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine());

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.stateField()).isEqualTo(STATUS_FIELD);
        assertThat(descriptor.stateEnumType().toString()).isEqualTo(STATUS_ENUM);
        assertThat(descriptor.history()).isFalse();
    }

    @Test
    @DisplayName("Should report an error when the named state field is not a component")
    void shouldReportErrorWhenStateFieldIsNotDeclared() {

        // Arrange
        final FakeSourceType type = order(List.of())
            .withAnnotation(FakeSourceAnnotation.of(STATE_MACHINE_FQN).with(FIELD_ATTR, MISSING_FIELD));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(descriptor).isEqualTo(StateMachineDescriptor.NONE);
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(message -> assertThat(message).contains(MISSING_FIELD));
    }

    @Test
    @DisplayName("Should honour an explicitly enabled transition history")
    void shouldHonourEnabledTransitionHistory() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine().with("history", true));

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.history()).isTrue();
    }

    @Test
    @DisplayName("Should derive a method transition's event from the method name")
    void shouldDeriveMethodTransitionEventFromMethodName() {

        // Arrange
        final FakeSourceType type
            = order(List.of(FakeSourceMethod.of(PAY_METHOD, VOID_TYPE).withAnnotation(transition())))
                .withAnnotation(stateMachine());

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.transitions()).singleElement().satisfies(edge -> {

            assertThat(edge.event()).isEqualTo(PAY_METHOD);
            assertThat(edge.methodName()).isEqualTo(PAY_METHOD);
            assertThat(edge.from()).isEqualTo(NEW_STATE);
            assertThat(edge.to()).isEqualTo(PAID_STATE);
        });
    }

    @Test
    @DisplayName("Should prefer an explicitly named event over the method name")
    void shouldPreferExplicitEventOverMethodName() {

        // Arrange
        final FakeSourceType type = order(List
            .of(FakeSourceMethod.of(PAY_METHOD, VOID_TYPE).withAnnotation(transition().with(ON_ATTR, SETTLE_EVENT))))
            .withAnnotation(stateMachine());

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.transitions()).singleElement()
            .satisfies(edge -> assertThat(edge.event()).isEqualTo(SETTLE_EVENT));
    }

    @Test
    @DisplayName("Should accept a type-level transition that names its event")
    void shouldAcceptTypeLevelTransitionNamingItsEvent() {

        // Arrange
        final FakeSourceType type
            = order(List.of()).withAnnotation(stateMachine()).withAnnotation(transition().with(ON_ATTR, EXPIRE_EVENT));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(descriptor.transitions()).singleElement().satisfies(edge -> {

            assertThat(edge.event()).isEqualTo(EXPIRE_EVENT);
            assertThat(edge.methodName()).isNull();
        });
    }

    @Test
    @DisplayName("Should report an error for a type-level transition that names no event")
    void shouldReportErrorForTypeLevelTransitionWithoutEvent() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine()).withAnnotation(transition());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(descriptor.transitions()).isEmpty();
        assertThat(environment.recorded().errors()).hasSize(1);
    }

    @Test
    @DisplayName("Should read every transition declared through the repeatable container")
    void shouldReadEveryTransitionFromRepeatableContainer() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine())
            .withAnnotation(FakeSourceAnnotation.of(TRANSITIONS_FQN)
                .with(VALUE_ATTR,
                    List.of(transition().with(ON_ATTR, EXPIRE_EVENT),
                        FakeSourceAnnotation.of(TRANSITION_FQN)
                            .with(FROM_ATTR, PAID_STATE)
                            .with(TO_ATTR, "REFUNDED")
                            .with(ON_ATTR, REFUND_EVENT))));

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.transitions()).extracting(TransitionDescriptor::event)
            .containsExactly(EXPIRE_EVENT, REFUND_EVENT);
    }

    @Test
    @DisplayName("Should carry the declared guard onto the transition")
    void shouldCarryDeclaredGuardOntoTransition() {

        // Arrange
        final FakeSourceType type = order(
            List.of(FakeSourceMethod.of(PAY_METHOD, VOID_TYPE).withAnnotation(transition().with("guard", GUARD_NAME))))
            .withAnnotation(stateMachine());

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, new FakeSourceEnvironment());

        // Assert
        assertThat(descriptor.transitions()).singleElement()
            .satisfies(edge -> assertThat(edge.guard()).isEqualTo(GUARD_NAME));
    }

    @Test
    @DisplayName("Should derive the initial state as the single state no transition enters")
    void shouldDeriveInitialStateWhenOneStateIsNeverEntered() {

        // Arrange
        final FakeSourceType type
            = order(List.of()).withAnnotation(stateMachine()).withAnnotation(transition().with(ON_ATTR, EXPIRE_EVENT));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(descriptor.initialState()).isEqualTo(NEW_STATE);
    }

    @Test
    @DisplayName("Should honour an explicitly declared initial state")
    void shouldHonourDeclaredInitialState() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine().with(INITIAL_ATTR, PAID_STATE))
            .withAnnotation(transition().with(ON_ATTR, EXPIRE_EVENT));
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(STATUS_ENUM, SourceShape.ENUM, List.of(), List.of())
                .withEnumConstants(List.of(NEW_STATE, PAID_STATE)))
            .build();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(descriptor.initialState()).isEqualTo(PAID_STATE);
    }

    @Test
    @DisplayName("Should report an error when the declared initial state is not a constant")
    void shouldReportErrorWhenDeclaredInitialStateIsUnknown() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine().with(INITIAL_ATTR, UNKNOWN_STATE))
            .withAnnotation(transition().with(ON_ATTR, EXPIRE_EVENT));
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(STATUS_ENUM, SourceShape.ENUM, List.of(), List.of())
                .withEnumConstants(List.of(NEW_STATE, PAID_STATE)))
            .build();

        // Act
        SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(message -> assertThat(message).contains(UNKNOWN_STATE));
    }

    @Test
    @DisplayName("Should report an error when several states could be the initial one")
    void shouldReportErrorWhenInitialStateIsAmbiguous() {

        // Arrange
        final FakeSourceType type = order(List.of()).withAnnotation(stateMachine())
            .withAnnotation(FakeSourceAnnotation.of(TRANSITIONS_FQN)
                .with(VALUE_ATTR,
                    List.of(transition().with(ON_ATTR, EXPIRE_EVENT),
                        FakeSourceAnnotation.of(TRANSITION_FQN)
                            .with(FROM_ATTR, UNKNOWN_STATE)
                            .with(TO_ATTR, PAID_STATE)
                            .with(ON_ATTR, REFUND_EVENT))));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final StateMachineDescriptor descriptor = SourceStateMachineResolver.resolve(type, environment);

        // Assert
        assertThat(descriptor.initialState()).isEmpty();
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(message -> assertThat(message).contains("initial = "));
    }
}
