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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.util.concurrent.atomic.AtomicInteger;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;

/**
 * One kind the blocking worker runs: its definition, read once, its handler,
 * and how many of its jobs run now.
 *
 * {@snippet :
 *
 * JobKind kind = JobKind.of(reportRenderer);
 *
 * int free = kind.freeCapacity();
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
final class JobKind {

    /** How the kind's jobs run, read once. */
    private final JobDefinition kindDefinition;

    /** Runs one attempt. */
    private final JobHandler kindHandler;

    /** How many of the kind's jobs this worker runs now. */
    private final AtomicInteger inFlight = new AtomicInteger();

    private JobKind(final JobHandler kindHandler) {

        this.kindDefinition = kindHandler.definition();
        this.kindHandler = kindHandler;
    }

    static JobKind of(final JobHandler handler) {

        return new JobKind(handler);
    }

    JobDefinition definition() {

        return kindDefinition;
    }

    JobHandler handler() {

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
