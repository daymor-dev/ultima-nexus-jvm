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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the state guard {@link ReactiveActionUseCaseGenerator}
 * weaves into a reactive method-backed transition.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveActionUseCaseGeneratorTest {

    /** The reactive save the refusal must precede. */
    private static final String UPDATE = "updateByIdIf(";

    @Test
    void shouldRefuseOffTargetStateBeforeUpdateWhenTransitionMethodReturnsAnotherState() {

        final String body = invokeSource();

        assertThat(body).contains("if (!Objects.equals(mapped.getStatus(), entity.getStatus()) "
            + "&& !Objects.equals(mapped.getStatus(), OrderStatus.SUBMITTED)) { return Mono.error(new "
            + StateMachineActionFixtures.REFUSAL
            + "(\"Transition method 'submit' cannot move status to \" + mapped.getStatus()");
        assertThat(body.indexOf("cannot move status")).isPositive().isLessThan(body.indexOf(UPDATE));
    }

    @Test
    void shouldWriteDeclaredTargetWhenMergingTransitionResult() {

        final String body = invokeSource();

        assertThat(body)
            .contains(StateMachineActionFixtures.merge(StateMachineActionFixtures.REFERENCE_FROM_RESULT,
                StateMachineActionFixtures.STATE_FROM_TARGET))
            .doesNotContain(StateMachineActionFixtures.STATE_FROM_RESULT);
    }

    private static String invokeSource() {

        final EntityMetadata metadata = StateMachineActionFixtures.stateMachineOrder();
        final ReactiveActionUseCaseGenerator generator = new ReactiveActionUseCaseGenerator(metadata,
            StateMachineActionFixtures.action(StateMachineActionFixtures.SUBMIT, ActionShape.SELF_MUTATION),
            StateMachineActionFixtures.submitTransition(), StateMachineActionFixtures.PROCESSOR_NAME);
        return StateMachineActionFixtures.methodSource(generator.generate(), "invoke");
    }
}
