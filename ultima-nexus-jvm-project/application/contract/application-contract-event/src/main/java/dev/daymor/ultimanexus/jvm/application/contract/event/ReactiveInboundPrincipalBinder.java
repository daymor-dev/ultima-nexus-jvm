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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.concurrent.Flow;

/**
 * Vendor-neutral seam making a configured principal the acting principal of one
 * reactive unit of work.
 *
 * <p>
 * A reactive pipeline does not run on one thread, so the thread-bound
 * {@link InboundPrincipalBinder} cannot carry a principal into it. This binder
 * wraps the work itself: the returned publisher runs {@code work} acting as
 * {@code principal}, wherever its operators are scheduled, and the principal is
 * gone once the subscription ends. When the reactive security runtime is
 * present it contributes an implementation; otherwise {@link #noop()} returns
 * the work unchanged.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Ticket> acting = binder.bind(new SchedulerPrincipal("housekeeper", Set.of("ADMIN")), work);
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundPrincipalBinder
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveInboundPrincipalBinder {

    /**
     * Returns a publisher that runs {@code work} acting as {@code principal}.
     *
     * @param  <T>       the element type of the work.
     * @param  principal the principal to act as, never {@code null}.
     * @param  work      the work to run as the principal, never {@code null}.
     * @return           the work, acting as the principal for the lifetime of its subscription.
     */
    <T> Flow.Publisher<T> bind(InboundPrincipal principal, Flow.Publisher<T> work);

    /**
     * Returns a binder that binds nothing — the default when the reactive
     * security runtime is absent.
     *
     * @return a no-op binder.
     */
    static ReactiveInboundPrincipalBinder noop() {

        return new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                return work;
            }
        };
    }
}
