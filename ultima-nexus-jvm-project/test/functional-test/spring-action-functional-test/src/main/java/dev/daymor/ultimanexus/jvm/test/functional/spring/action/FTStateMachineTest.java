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
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional-test mixin asserting that a {@code @StateMachine} entity starts in
 * its initial state.
 *
 * <p>
 * The state of such an entity is set by the server on create and changed only
 * by its transitions, so a create that sends no state answers {@code 201} with
 * the machine's initial state on the response.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class OrderFT implements FTStateMachineTest {
 *
 *     @Override
 *     public String getStateFieldResponsePath() {
 *
 *         return "$.status";
 *     }
 *
 *     @Override
 *     public String getInitialState() {
 *
 *         return "DRAFT";
 *     }
 *
 *     // ... getValidInputJson(), getBasePath(), requestClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTStateMachineClientStateTest
 * @since  0.9.0
 */
public interface FTStateMachineTest extends FTTestBase {

    /**
     * Returns a valid create body, which carries no state.
     *
     * @return the create body.
     */
    String getValidInputJson();

    /**
     * Returns the JSON path of the state field on a create response.
     *
     * @return the state field's JSON path, for example {@code "$.status"}.
     */
    String getStateFieldResponsePath();

    /**
     * Returns the state every new entity starts in.
     *
     * @return the initial state's constant name.
     */
    String getInitialState();

    /**
     * Creates an entity from a body carrying no state and asserts it starts
     * in the initial state.
     */
    @Test
    @DisplayName("A created entity starts in the state machine's initial state")
    default void shouldStartInInitialStateWhenCreated() {

        assertCreatedInInitialState(getValidInputJson());
    }

    /**
     * Posts {@code body} to the collection and asserts the created entity
     * answers in the initial state.
     *
     * @param body the create body.
     */
    default void assertCreatedInInitialState(final String body) {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath(getStateFieldResponsePath())
            .isEqualTo(getInitialState());
    }
}
