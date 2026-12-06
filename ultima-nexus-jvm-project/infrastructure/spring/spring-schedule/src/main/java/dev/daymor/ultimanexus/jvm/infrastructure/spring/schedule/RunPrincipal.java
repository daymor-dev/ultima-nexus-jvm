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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;

/**
 * Makes each run of a task act as the configured principal.
 *
 * <p>
 * A blocking run installs the principal for its duration through the {@link InboundPrincipalBinder}; a publisher run
 * carries it in the subscription through the {@link ReactiveInboundPrincipalBinder}. A principal that is not
 * configured binds nothing.
 * </p>
 *
 * @param  principalBinder installs the principal for a blocking run.
 * @param  principal       the principal each run acts as.
 * @param  reactiveBinder  carries the principal into a publisher run.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
record RunPrincipal(
    InboundPrincipalBinder principalBinder, InboundPrincipal principal, ReactiveInboundPrincipalBinder reactiveBinder) {

    /**
     * Wraps a blocking task so it runs as the principal.
     *
     * @param  task the task, answering what it did or {@code null}.
     * @return      the task acting as the principal.
     */
    @SuppressWarnings("try")
    Supplier<@Nullable RunReporting> blocking(final Supplier<? extends @Nullable RunReporting> task) {

        if (!principal.configured()) {

            return task::get;
        }
        return () -> {

            try (InboundTenantBinder.Scope ignored = principalBinder.bind(principal)) {

                return task.get();
            }
        };
    }

    /**
     * Wraps a publisher task so each subscription runs as the principal.
     *
     * @param  task supplies the publisher.
     * @return      the task acting as the principal.
     */
    Supplier<Flow.Publisher<?>> reactive(final Supplier<? extends Flow.Publisher<?>> task) {

        if (!principal.configured()) {

            return task::get;
        }
        return () -> reactiveBinder.bind(principal, task.get());
    }
}
