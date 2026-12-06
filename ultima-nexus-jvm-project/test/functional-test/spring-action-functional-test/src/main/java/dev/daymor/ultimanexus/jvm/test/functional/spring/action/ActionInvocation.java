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

import org.jspecify.annotations.Nullable;

/**
 * A single business-action invocation the generated functional test
 * drives through the HTTP stack, fully describing how to call the
 * endpoint and what response contract to assert.
 *
 * <p>
 * The generator emits one {@code ActionInvocation} per discovered action
 * and hands the ordered set to {@link FTActionTest#actionInvocations()};
 * the mixin's default test walks them, builds each request from this
 * description, and asserts the {@link ActionKind}-specific outcome. A
 * {@code targetsId} invocation is issued against
 * {@code {basePath}/{id}/{pathSegment}} after persisting a fresh entity;
 * a collection invocation against {@code {basePath}/{pathSegment}}.
 * </p>
 *
 * {@snippet :
 *
 * ActionInvocation relabel = new ActionInvocation(ActionKind.SELF_MUTATION, "POST", true, "relabel",
 *     "{\"newLabel\":\"sample\"}", 200, false);
 * }
 *
 * @param  kind           the response-contract shape the mixin asserts.
 * @param  httpMethod     the HTTP method to issue ({@code POST} / {@code GET}
 *                        / {@code PUT} / {@code DELETE}).
 * @param  targetsId      whether the endpoint is rooted at a persisted
 *                        entity ({@code /{id}/<segment>}) rather than the
 *                        collection ({@code /<segment>}).
 * @param  pathSegment    the trailing path segment naming the action.
 * @param  requestBody    the JSON request body to send, or {@code null} when
 *                        the action takes no parameters.
 * @param  expectedStatus the HTTP status the synchronous response must
 *                        carry (ignored for an async invocation, which
 *                        always asserts {@code 202}).
 * @param  async          whether the action runs asynchronously, returning
 *                        {@code 202 Accepted} with a job {@code Location}.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record ActionInvocation(
    ActionKind kind, String httpMethod, boolean targetsId, String pathSegment, @Nullable String requestBody,
    int expectedStatus, boolean async) {

    /**
     * The response-contract shape a generated action endpoint exposes,
     * selecting which assertion the mixin applies.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum ActionKind {

        /** Mutates the loaded target and returns the mutated resource — {@code 200}. */
        SELF_MUTATION,

        /** Acts on the loaded target with no response body — {@code 204}. */
        VOID,

        /** Computes a value from the loaded target — {@code 200} with the value. */
        QUERY,

        /** Creates a new resource — {@code 201 Created} with a {@code Location}. */
        STATIC_FACTORY,

        /** A pure computation that loads and persists nothing — {@code 200} with the value. */
        STATIC_QUERY,

        /** Applies a mutation across the filtered set — {@code 200} with the affected-row count. */
        BULK_MUTATION
    }
}
