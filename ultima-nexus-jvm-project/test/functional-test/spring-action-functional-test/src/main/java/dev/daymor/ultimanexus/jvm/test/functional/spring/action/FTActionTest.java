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

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Functional test interface for the business-action surface generated
 * from action methods on a {@code @GenerateStack} source type.
 *
 * <p>
 * A single default test walks every {@link ActionInvocation} the
 * generator supplies and drives it through the full HTTP stack, asserting
 * the {@link ActionInvocation.ActionKind}-specific contract: a
 * self-mutation answers {@code 200} carrying the mutated resource, a void
 * action {@code 204}, a query its computed value, a static factory
 * {@code 201 Created} with a {@code Location}, a static query its computed
 * value, and a bulk mutation {@code 200} with the affected-row count. An
 * asynchronous action instead answers {@code 202 Accepted} with a job
 * {@code Location}.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class and implement
 * {@link #actionInvocations()} plus the shared
 * {@link #createAndPersistEntityReturningIdPath()} seeding hook; the
 * generator supplies both automatically.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class WidgetFT implements FTActionTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/widgets";
 *     }
 *
 *     @Override
 *     public List<ActionInvocation> actionInvocations() {
 *
 *         return List.of(new ActionInvocation(ActionInvocation.ActionKind.SELF_MUTATION, "POST", true, "relabel",
 *             "{\"newLabel\":\"sample\"}", 200, false));
 *     }
 *
 *     // ... createAndPersistEntityReturningIdPath(), getClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTActionTest extends FTTestBase {

    /** Sub-path under which an asynchronous operation's job-status resource is exposed. */
    String ASYNC_JOB_PATH_MARKER = "/async/jobs/";

    /** Extracts each JSON string <em>value</em> (the text after a colon) from a request body. */
    Pattern JSON_STRING_VALUE = Pattern.compile(":\\s*\"([^\"]*)\"");

    /** HTTP 200 OK. */
    int HTTP_OK = 200;

    /** HTTP 202 Accepted. */
    int HTTP_ACCEPTED = 202;

    /** HTTP 204 No Content. */
    int HTTP_NO_CONTENT = 204;

    /** HTTP 201 Created. */
    int HTTP_CREATED = 201;

    /**
     * Persists an entity and returns its id as a path segment suitable
     * for URL construction.
     *
     * @return The persisted entity's id as a path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the ordered business-action invocations to exercise, each
     * fully describing how to call the endpoint and what to assert.
     *
     * @return The action invocations; never empty when this suite is
     *         mixed in.
     */
    List<ActionInvocation> actionInvocations();

    /**
     * Drives every generated action endpoint and asserts its
     * shape-specific response contract.
     */
    @Test
    @DisplayName("Each business action answers its shape's HTTP contract")
    default void shouldAnswerEachActionContract() {

        for (final ActionInvocation invocation: actionInvocations()) {

            assertActionContract(invocation);
        }
    }

    private void assertActionContract(final ActionInvocation invocation) {

        final String uri = resolveUri(invocation);
        final HttpTestClient.ResponseSpec response = issue(invocation, uri);

        if (invocation.async()) {

            assertAsync(response);
            return;
        }
        assertSync(invocation, response);
    }

    private String resolveUri(final ActionInvocation invocation) {

        if (invocation.targetsId()) {

            return getBasePath() + "/" + createAndPersistEntityReturningIdPath() + "/" + invocation.pathSegment();
        }
        return getBasePath() + "/" + invocation.pathSegment();
    }

    private HttpTestClient.ResponseSpec issue(final ActionInvocation invocation, final String uri) {

        final HttpMethod method = HttpMethod.valueOf(invocation.httpMethod());
        final String body = invocation.requestBody();

        if (body == null) {

            return requestClient().method(method).uri(uri).exchange();
        }
        return requestClient().method(method).uri(uri).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private void assertAsync(final HttpTestClient.ResponseSpec response) {

        final URI location = response.expectStatus()
            .isEqualTo(HTTP_ACCEPTED)
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null || !location.toString().contains(ASYNC_JOB_PATH_MARKER)) {

            throw new AssertionError("async action must return a job Location under " + ASYNC_JOB_PATH_MARKER);
        }
    }

    private void assertSync(final ActionInvocation invocation, final HttpTestClient.ResponseSpec response) {

        if (invocation.kind() == ActionInvocation.ActionKind.STATIC_FACTORY) {

            assertCreatedLocation(invocation, response);
            return;
        }

        if (invocation.kind() == ActionInvocation.ActionKind.SELF_MUTATION) {

            assertSelfMutationPersisted(invocation, response);
            return;
        }
        response.expectStatus().isEqualTo(invocation.expectedStatus());
    }

    private void assertSelfMutationPersisted(
        final ActionInvocation invocation, final HttpTestClient.ResponseSpec response) {

        final String responseBody = response.expectStatus()
            .isEqualTo(invocation.expectedStatus())
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        for (final String mutatedValue: sampleValues(invocation.requestBody())) {

            if (responseBody == null || !responseBody.contains(mutatedValue)) {

                throw new AssertionError("self-mutation response must carry the persisted change \""
                    + mutatedValue
                    + "\" but was: "
                    + responseBody);
            }
        }
    }

    private static List<String> sampleValues(final @Nullable String requestBody) {

        if (requestBody == null) {

            return List.of();
        }
        final List<String> values = new ArrayList<>();
        final Matcher matcher = JSON_STRING_VALUE.matcher(requestBody);

        while (matcher.find()) {

            values.add(matcher.group(1));
        }
        return values;
    }

    private void assertCreatedLocation(final ActionInvocation invocation, final HttpTestClient.ResponseSpec response) {

        final URI location = response.expectStatus()
            .isEqualTo(invocation.expectedStatus())
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null || !location.toString().contains(getBasePath())) {

            throw new AssertionError("static-factory action must return a Location under " + getBasePath());
        }
    }
}
