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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A transaction that only remembers whether it is open and how often it was opened. */
final class RecordedTransaction implements AccountTransaction {

    /** Whether the work is running inside the transaction. */
    private final AtomicBoolean open = new AtomicBoolean();

    /** How many times a transaction was opened. */
    private final AtomicInteger opened = new AtomicInteger();

    boolean isOpen() {

        return open.get();
    }

    /**
     * Marks a step with where it ran.
     *
     * @param  step what ran.
     * @return      the step and whether the transaction was open.
     */
    String stamp(final String step) {

        if (open.get()) {

            return step + ":in";
        }
        return step + ":out";
    }

    int timesOpened() {

        return opened.get();
    }

    @Override
    public Flow.Publisher<Void> required(final Flow.Publisher<Void> work) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            opened.incrementAndGet();
            open.set(true);

            return ReactorFlow.toMono(work).doFinally(signal -> open.set(false));
        }));
    }
}
