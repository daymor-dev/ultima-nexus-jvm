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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Customises the generated endpoint for a business-action method.
 *
 * <p>
 * A <em>business action</em> is a public business method a user writes
 * on a {@code @GenerateStack} record — {@code ship}, {@code approve},
 * {@code transfer} — that the framework turns into a full generated
 * use-case stack: a transport-neutral input port wrapping the user's
 * pure method, then a per-transport adapter over it (a REST endpoint
 * today, a message listener or HTTP-client exchange as those transports
 * are wired). Because actions are detected, {@code @Action} is
 * <strong>optional</strong>: it exists only to override a default. The
 * companion {@link Exclude} marker opts a public method out of endpoint
 * generation entirely.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Order(@Nullable UUID id, OrderStatus status, @Nullable Instant shippedAt) {
 *
 *     // Detected automatically -> POST /orders/{id}/ship
 *     public Order ship(String trackingNumber) {
 *
 *         return new Order(id, OrderStatus.SHIPPED, Instant.now());
 *     }
 *
 *     // Customised path and roles
 *     @Action(path = "fast-track", roles = {
 *         "ADMIN"
 *     })
 *     public Order expedite() {
 *
 *         return new Order(id, OrderStatus.EXPEDITED, shippedAt);
 *     }
 *
 *     // Not an endpoint
 *     @Action.Exclude
 *     public boolean isShippable() {
 *
 *         return status == OrderStatus.CONFIRMED;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    Exclude
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface Action {

    /**
     * The endpoint path segment for the action.
     *
     * <p>
     * When empty (the default), the segment is the kebab-case of the
     * method name (for example {@code applyDiscount -> apply-discount}).
     * </p>
     *
     * @return the path segment, or empty for kebab-case derivation
     */
    String path() default "";

    /**
     * The HTTP method for the generated REST endpoint.
     *
     * <p>
     * When empty (the default), the method is inferred from the
     * action's shape: {@code POST} for a mutation or a side-effecting
     * action, {@code GET} for a read-only computation that returns a
     * value other than the entity. Set {@code "POST"}, {@code "GET"},
     * {@code "PUT"}, {@code "PATCH"}, or {@code "DELETE"} to override (case-insensitive);
     * any other value is a compile error.
     * </p>
     *
     * @return the HTTP method name, or empty for shape inference
     */
    String method() default "";

    /**
     * The OpenAPI summary for the action endpoint.
     *
     * <p>
     * When empty (the default), the summary is taken from the method's
     * Javadoc first sentence.
     * </p>
     *
     * @return the OpenAPI summary, or empty for Javadoc derivation
     */
    String summary() default "";

    /**
     * The security roles permitted to invoke the action.
     *
     * <p>
     * When empty (the default), the action inherits the entity's
     * {@code @Secured} write roles. A non-empty value restricts the
     * action to the listed roles.
     * </p>
     *
     * @return the permitted roles, or empty to inherit
     */
    String[] roles() default {};

    /**
     * Whether the action is idempotent.
     *
     * <p>
     * Defaults to {@code false}. An idempotent action may be retried
     * safely; the framework reflects this in the generated endpoint's
     * semantics and documentation.
     * </p>
     *
     * @return {@code true} if the action is idempotent
     */
    boolean idempotent() default false;

    /**
     * Whether the action runs asynchronously.
     *
     * <p>
     * Defaults to {@code false}. When {@code true}, the generated
     * endpoint dispatches the action on the framework's managed
     * executor and returns immediately, for long-running work.
     * </p>
     *
     * @return {@code true} to run the action asynchronously
     */
    boolean async() default false;

    /**
     * How an {@linkplain #async() asynchronous} action reports its
     * outcome.
     *
     * <p>
     * Ignored unless {@link #async()} is {@code true}. Defaults to
     * {@link AsyncMode#POLL}, which returns {@code 202 Accepted} with a
     * {@code Location} pointing at a pollable job-status resource. Set
     * {@link AsyncMode#FIRE_AND_FORGET} to dispatch without tracking.
     * </p>
     *
     * @return the async response mode
     */
    AsyncMode asyncMode() default AsyncMode.POLL;

    /**
     * Whether the action applies across a filtered set of entities
     * rather than a single target.
     *
     * <p>
     * Defaults to {@code false} — an action targets one entity by id. A
     * {@code true} value turns a self-mutation method into a
     * collection-level endpoint that runs the method over every entity
     * matching the request filter, so the entity must declare
     * {@link Queryable#filterable() @Queryable(filterable = true)}. Opt in
     * explicitly: a bulk action can mutate many rows at once.
     * </p>
     *
     * {@snippet :
     *
     * @Action(bulk = true)
     * public Order cancel() {
     *
     *     return new Order(id, OrderStatus.CANCELLED);
     * }
     * }
     *
     * @return {@code true} to apply the action across the filtered set
     */
    boolean bulk() default false;

    /**
     * How a {@linkplain #bulk() bulk} action persists its mutation.
     *
     * <p>
     * Ignored unless {@link #bulk()} is {@code true}. Defaults to
     * {@link BulkActionStrategy#AUTO}, which the framework resolves to the
     * always-correct iterative strategy unless it can prove the action is
     * a uniform column assignment. Set {@link BulkActionStrategy#SET_BASED}
     * to force a single {@code UPDATE ... WHERE} when you know the action
     * is a uniform assignment.
     * </p>
     *
     * @return the bulk persistence strategy
     */
    BulkActionStrategy bulkStrategy() default BulkActionStrategy.AUTO;

    /**
     * Marks a public method that must <strong>not</strong> become a
     * business-action endpoint.
     *
     * <p>
     * Public methods on a {@code @GenerateStack} record are treated as
     * actions by default. Apply {@code @Action.Exclude} to a public
     * helper, predicate, or accessor-like method that should stay
     * internal.
     * </p>
     *
     * {@snippet :
     *
     * @Action.Exclude
     * public boolean isShippable() {
     *
     *     return status == OrderStatus.CONFIRMED;
     * }
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.CLASS)
    @interface Exclude {
        // Marker annotation — no attributes.
    }
}
