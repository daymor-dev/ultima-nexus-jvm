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

package dev.daymor.ultimanexus.jvm.test.functional.spring.action;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Functional-test mixin asserting that a create cannot choose the state of a
 * {@code @StateMachine} entity.
 *
 * <p>
 * For an entity whose request body is the full representation — the entity
 * itself, or one DTO shared by request and response — the state field is part
 * of what a client sends. The server ignores it: a create carrying another
 * state still answers with the machine's initial state, since the state
 * changes only through a transition.
 * </p>
 *
 * {@snippet :
 * class OrderFT implements FTStateMachineClientStateTest {
 *
 *     @Override
 *     public String getStateCarryingInputJson() {
 *
 *         return "{\"reference\":\"sample\",\"status\":\"SHIPPED\"}";
 *     }
 *
 *     // ... getInitialState(), getStateFieldResponsePath(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTStateMachineTest
 * @since  0.9.0
 */
public interface FTStateMachineClientStateTest extends FTStateMachineTest {

    /**
     * Returns a valid create body carrying a state other than the initial
     * one.
     *
     * @return the create body.
     */
    String getStateCarryingInputJson();

    /**
     * Creates an entity whose body names a later state and asserts it still
     * starts in the initial state.
     */
    @Test
    @DisplayName("A create carrying a state still starts in the initial state")
    default void shouldIgnoreClientStateWhenCreated() {

        assertCreatedInInitialState(getStateCarryingInputJson());
    }
}
