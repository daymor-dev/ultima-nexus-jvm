/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Duration;
import java.util.concurrent.Flow;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A reactive handler of one kind whose attempts run a given behaviour.
 *
 * @param  kind      the kind it declares.
 * @param  deadline  the kind's per-attempt deadline.
 * @param  behaviour what one attempt does.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record StubReactiveHandler(String kind, Duration deadline, Function<Job, Mono<Void>> behaviour)
    implements ReactiveJobHandler {

    /**
     * Returns a handler whose attempts block their thread until interrupted,
     * as a handler running a child process does.
     *
     * @param  kind     the kind it declares.
     * @param  deadline the kind's per-attempt deadline.
     * @param  parked   how long an attempt blocks when nothing interrupts it.
     * @return          the handler.
     */
    static StubReactiveHandler blocking(final String kind, final Duration deadline, final Duration parked) {

        return new StubReactiveHandler(kind, deadline,
            job -> Mono.fromRunnable(() -> LockSupport.parkNanos(parked.toNanos())));
    }

    @Override
    public JobDefinition definition() {

        return JobDefinition.of(kind).withDeadline(deadline);
    }

    @Override
    public Flow.Publisher<Void> handle(final Job job) {

        return ReactorFlow.toFlow(behaviour.apply(job));
    }
}
