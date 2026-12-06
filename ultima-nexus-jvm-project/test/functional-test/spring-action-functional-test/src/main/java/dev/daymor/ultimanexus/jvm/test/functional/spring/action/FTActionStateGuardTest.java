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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestExchange;

/**
 * Functional test interface asserting that no business action moves the
 * state of a {@code @StateMachine} entity.
 *
 * <p>
 * Only a transition changes the state. Each self-mutation this suite drives
 * therefore either answers its success status with the requested change and
 * the state it found, or is
 * refused with {@code 409 Conflict} ({@code transition_rejected}) and leaves
 * the stored row exactly as it was — the representation read back by id is
 * the same before and after the call.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class TicketFT implements FTActionStateGuardTest {
 *
 *     @Override
 *     public List<ActionInvocation> stateGuardedActionInvocations() {
 *
 *         return List.of(new ActionInvocation(ActionInvocation.ActionKind.SELF_MUTATION, "POST", true, "force-close",
 *             null, 200, false));
 *     }
 *
 *     @Override
 *     public String getActionGuardedStatePath() {
 *
 *         return "$.status";
 *     }
 *
 *     // ... createAndPersistEntityReturningIdPath(), getBasePath(), getClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTActionTest
 * @see    FTStateMachineTest
 * @since  0.9.0
 */
public interface FTActionStateGuardTest extends FTTestBase {

    /** HTTP 409 Conflict. */
    int HTTP_CONFLICT = 409;

    /** The problem title a refused state change answers under. */
    String TRANSITION_REJECTED_TITLE = "transition_rejected";

    /** The separator between URI path segments. */
    String PATH_SEPARATOR = "/";

    /**
     * Persists an entity and returns its id as a path segment.
     *
     * @return The persisted entity's id as a path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the synchronous, id-targeted self-mutations to drive, each
     * carrying its success status.
     *
     * @return The action invocations; never empty when this suite is mixed
     *         in.
     */
    List<ActionInvocation> stateGuardedActionInvocations();

    /**
     * Returns the JSON path of the state field on the representation read
     * by id.
     *
     * @return The state field's JSON path, for example {@code "$.status"}.
     */
    String getActionGuardedStatePath();

    /**
     * Drives every self-mutation and asserts none moves the state.
     */
    @Test
    @DisplayName("No business action moves the state machine's state")
    default void shouldNeverMoveStateThroughAction() {

        for (final ActionInvocation invocation: stateGuardedActionInvocations()) {

            assertStateNotMoved(invocation);
        }
    }

    private void assertStateNotMoved(final ActionInvocation invocation) {

        final String entityPath = getBasePath() + PATH_SEPARATOR + createAndPersistEntityReturningIdPath();
        final String before = representation(entityPath);
        final @Nullable Object stateBefore = state(entityPath);
        final HttpTestExchange exchange
            = issue(invocation, entityPath + PATH_SEPARATOR + invocation.pathSegment()).returnResult(String.class);
        final int status = exchange.getStatus().value();
        final String responseBody = new String(exchange.getResponseBodyContent(), StandardCharsets.UTF_8);

        if (status == HTTP_CONFLICT) {

            assertRefusedWithoutWrite(invocation, responseBody, before, representation(entityPath));
            return;
        }

        if (status != invocation.expectedStatus()) {

            throw new AssertionError(label(invocation) + " answered " + status + ": " + responseBody);
        }
        assertCarriesRequestedChange(invocation, responseBody);
        final @Nullable Object stateAfter = state(entityPath);

        if (!Objects.equals(stateBefore, stateAfter)) {

            throw new AssertionError(label(invocation)
                + " moved the state from "
                + stateBefore
                + " to "
                + stateAfter
                + " — only a transition may change it");
        }
    }

    private static void assertRefusedWithoutWrite(
        final ActionInvocation invocation, final String responseBody, final String before, final String after) {

        if (!responseBody.contains(TRANSITION_REJECTED_TITLE)) {

            throw new AssertionError(
                label(invocation) + " must be refused as " + TRANSITION_REJECTED_TITLE + " but was: " + responseBody);
        }

        if (!before.equals(after)) {

            throw new AssertionError(
                label(invocation) + " was refused but changed the row; before: " + before + ", after: " + after);
        }
    }

    private static void assertCarriesRequestedChange(final ActionInvocation invocation, final String responseBody) {

        final String requestBody = invocation.requestBody();

        if (requestBody == null) {

            return;
        }
        final Matcher matcher = FTActionTest.JSON_STRING_VALUE.matcher(requestBody);

        while (matcher.find()) {

            if (!responseBody.contains(matcher.group(1))) {

                throw new AssertionError(label(invocation)
                    + " must carry the requested change \""
                    + matcher.group(1)
                    + "\" but answered: "
                    + responseBody);
            }
        }
    }

    private static String label(final ActionInvocation invocation) {

        return "action '" + invocation.pathSegment() + "'";
    }

    private HttpTestClient.ResponseSpec issue(final ActionInvocation invocation, final String uri) {

        final HttpMethod method = HttpMethod.valueOf(invocation.httpMethod());
        final String body = invocation.requestBody();

        if (body == null) {

            return requestClient().method(method).uri(uri).exchange();
        }
        return requestClient().method(method).uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private String representation(final String entityPath) {

        final String body = requestClient().get()
            .uri(entityPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        return Objects.requireNonNull(body, entityPath);
    }

    private @Nullable Object state(final String entityPath) {

        final AtomicReference<@Nullable Object> state = new AtomicReference<>();
        requestClient().get()
            .uri(entityPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(getActionGuardedStatePath())
            .value(state::set);
        return state.get();
    }
}
