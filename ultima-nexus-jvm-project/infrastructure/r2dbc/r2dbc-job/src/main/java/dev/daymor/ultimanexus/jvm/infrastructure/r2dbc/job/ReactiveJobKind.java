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

import java.util.concurrent.atomic.AtomicInteger;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;

/**
 * One kind the reactive worker runs: its definition, read once, its handler,
 * and how many of its jobs run now.
 *
 * {@snippet :
 *
 * ReactiveJobKind kind = ReactiveJobKind.of(transcodeHandler);
 *
 * int free = kind.freeCapacity();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
final class ReactiveJobKind {

    /** How the kind's jobs run, read once. */
    private final JobDefinition kindDefinition;

    /** Runs one attempt. */
    private final ReactiveJobHandler kindHandler;

    /** How many of the kind's jobs this worker runs now. */
    private final AtomicInteger inFlight = new AtomicInteger();

    private ReactiveJobKind(final ReactiveJobHandler kindHandler) {

        this.kindDefinition = kindHandler.definition();
        this.kindHandler = kindHandler;
    }

    static ReactiveJobKind of(final ReactiveJobHandler handler) {

        return new ReactiveJobKind(handler);
    }

    JobDefinition definition() {

        return kindDefinition;
    }

    ReactiveJobHandler handler() {

        return kindHandler;
    }

    int freeCapacity() {

        return kindDefinition.concurrency() - inFlight.get();
    }

    void started() {

        inFlight.incrementAndGet();
    }

    void finished() {

        inFlight.decrementAndGet();
    }
}
