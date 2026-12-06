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

/**
 * How an asynchronous operation reports its outcome to the caller.
 *
 * <p>
 * An async operation — a business {@linkplain Action#async() action} or an
 * {@link Async @Async}-selected CRUD or bulk operation — is dispatched on
 * the framework's managed executor and answered immediately with
 * {@code 202 Accepted}. This mode decides whether the response also lets
 * the caller follow the outcome.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Action#asyncMode()
 * @see    Async#mode()
 * @since  0.9.0
 */
public enum AsyncMode {

    /**
     * Track the dispatched operation as a job and return
     * {@code 202 Accepted} with a {@code Location} header pointing at the
     * job's status resource, which the caller polls until the job reaches a
     * terminal state.
     */
    POLL,

    /**
     * Dispatch the operation and return {@code 202 Accepted} with no job
     * tracking — fire-and-forget. The caller cannot follow the outcome.
     */
    FIRE_AND_FORGET
}
