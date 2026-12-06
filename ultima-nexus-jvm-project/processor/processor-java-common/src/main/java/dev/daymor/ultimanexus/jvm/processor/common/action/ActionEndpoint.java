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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;

/**
 * The endpoint-shaping customisation resolved from a business action's
 * {@code @Action} annotation (or its defaults).
 *
 * <p>
 * Groups the transport-facing knobs of an {@link ActionDescriptor}: the
 * path segment, HTTP method, OpenAPI summary, security roles, and the
 * idempotency / async flags. Holding them in one cohesive sub-record
 * keeps the descriptor focused on the action's identity and signature.
 * </p>
 *
 * @param  pathSegment  the resolved endpoint path segment (kebab-case of
 *                      the method name unless overridden by
 *                      {@code @Action(path = ...)})
 * @param  httpMethod   the resolved HTTP method ({@code POST} / {@code GET}
 *                      / {@code PUT} / {@code DELETE}) — the shape default
 *                      unless overridden by {@code @Action(method = ...)}
 * @param  summary      the OpenAPI summary, or empty to derive from Javadoc
 * @param  roles        the security roles permitted to invoke the action,
 *                      or empty to inherit the entity's write roles
 * @param  idempotent   whether the action is idempotent
 * @param  asyncMode    the async response mode name — empty when the
 *                      action is synchronous, otherwise {@code POLL} or
 *                      {@code FIRE_AND_FORGET}
 * @param  bulkStrategy the bulk persistence strategy name
 *                      ({@code AUTO} / {@code ITERATIVE} /
 *                      {@code SET_BASED}); meaningful only for a
 *                      {@link ActionShape#BULK_MUTATION} action
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record ActionEndpoint(
    String pathSegment, String httpMethod, String summary, List<String> roles, boolean idempotent, String asyncMode,
    String bulkStrategy) {

    /**
     * Creates an endpoint customisation with a defensive copy of
     * {@code roles}.
     *
     * @param pathSegment  the endpoint path segment.
     * @param httpMethod   the HTTP method.
     * @param summary      the OpenAPI summary.
     * @param roles        the security roles.
     * @param idempotent   whether the action is idempotent.
     * @param asyncMode    the async response mode name (empty = sync).
     * @param bulkStrategy the bulk persistence strategy name.
     */
    public ActionEndpoint {

        roles = List.copyOf(roles);
    }
}
