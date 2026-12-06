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

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLock;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;

/**
 * A lock port granting every request and recording on which thread, and when, the lock is released.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingLockPort implements ScheduleLockPort {

    /** How long a test waits for the release. */
    private static final long WAIT_SECONDS = 5;

    /** The names of the threads the locks were released on. */
    private final List<String> releaseThreads = new CopyOnWriteArrayList<>();

    /** Completed when the first lock is released. */
    private final CompletableFuture<Void> releasedSignal = new CompletableFuture<>();

    @Override
    public Optional<ScheduleLock> acquire(final ScheduleDefinition definition) {

        return Optional.of(() -> {

            releaseThreads.add(Thread.currentThread().getName());
            releasedSignal.complete(null);
        });
    }

    List<String> released() {

        return releaseThreads;
    }

    String releasedOn() {

        return releaseThreads.getFirst();
    }

    void awaitReleased() throws InterruptedException, ExecutionException, TimeoutException {

        releasedSignal.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }
}
