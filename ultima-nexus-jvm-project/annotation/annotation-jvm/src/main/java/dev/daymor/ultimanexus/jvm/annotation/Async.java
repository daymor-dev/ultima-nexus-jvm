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
 * Makes selected write operations of a {@link GenerateStack} type
 * asynchronous: the generated endpoint returns {@code 202 Accepted} now
 * and the caller follows the outcome by polling a job resource, instead of
 * the request holding the connection until the work finishes.
 *
 * <p>
 * This is a cross-cutting modifier, like {@link Bulk} or {@code @Secured} —
 * it does not select operations, it changes the response shape of
 * operations the entity already exposes. The work is dispatched on the
 * framework's managed virtual-thread executor; authorization still runs
 * before dispatch, so {@code @Secured} composes unchanged. An async
 * operation is not a synchronous hypermedia resource, so the
 * {@code 202 Accepted} carries no entity body even on a
 * {@code @Queryable(hateoas = true)} entity — the polled job result carries
 * the outcome.
 * </p>
 *
 * <p>
 * Listing {@linkplain AsyncOperation operations} narrows which become
 * asynchronous; an empty {@code @Async} (no operations) makes
 * <strong>every</strong> async-eligible operation the entity exposes
 * asynchronous. Only write-shaped operations are eligible — reads stay
 * synchronous (they are cheap on virtual threads, and a {@code 202} for a
 * read is an anti-pattern).
 * </p>
 *
 * {@snippet :
 * // Every eligible write on this entity becomes asynchronous
 * @GenerateStack
 * @Async
 * public record Report(@Nullable UUID id, String title) {}
 *
 * // Only the bulk save and the single save become asynchronous
 * @GenerateStack
 * @Bulk
 * @Async({
 *     AsyncOperation.SAVE_ALL, AsyncOperation.SAVE
 * })
 * public record Report(@Nullable UUID id, String title) {}
 *
 * // Fire-and-forget instead of poll
 * @GenerateStack
 * @Async(mode = AsyncMode.FIRE_AND_FORGET)
 * public record AuditEvent(@Nullable UUID id, String detail) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    AsyncOperation
 * @see    AsyncMode
 * @see    GenerateStack
 * @see    Bulk
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Async {

    /**
     * The operations to make asynchronous.
     *
     * <p>
     * Defaults to empty, meaning <strong>every</strong> async-eligible
     * operation the entity exposes becomes asynchronous. Listing operations
     * narrows the selection to exactly those; an operation the entity does
     * not expose is ignored.
     * </p>
     *
     * @return the operations to make asynchronous, or empty for all
     *         eligible
     */
    AsyncOperation[] value() default {};

    /**
     * How the asynchronous response reports its outcome.
     *
     * <p>
     * {@link AsyncMode#POLL} (the default) returns a {@code Location}
     * header pointing at a pollable job resource;
     * {@link AsyncMode#FIRE_AND_FORGET} dispatches without tracking.
     * </p>
     *
     * @return the async response mode
     */
    AsyncMode mode() default AsyncMode.POLL;
}
