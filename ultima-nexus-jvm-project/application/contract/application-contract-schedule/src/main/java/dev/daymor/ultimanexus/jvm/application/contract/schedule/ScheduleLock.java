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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

/**
 * A claim on a schedule, held for the duration of one run.
 *
 * <p>
 * Closing the lock releases the claim so the next due moment can be taken by
 * whichever instance reaches it first. Because the lock is
 * {@link AutoCloseable}, the run site expresses ownership with
 * try-with-resources and the claim is released even when the task throws.
 * </p>
 *
 * <p>
 * Releasing must not throw: a failure to release is a backend concern that has
 * no bearing on whether the task itself succeeded, and letting it surface would
 * mask the task's own outcome. Implementations log and swallow, and rely on the
 * lease expiring as the backstop.
 * </p>
 *
 * {@snippet :
 *
 * try (ScheduleLock lock = lockPort.acquire(definition).orElseThrow()) {
 *
 *     runTheTask();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleLockPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface ScheduleLock extends AutoCloseable {

    /**
     * Releases this claim, allowing another instance to take the next run.
     *
     * <p>
     * Overridden to drop the {@code throws Exception} of
     * {@link AutoCloseable#close()}, so a caller using try-with-resources is
     * not forced to handle an exception the contract forbids.
     * </p>
     *
     * {@snippet :
     * ScheduleLock lock = lockPort.acquire(definition).orElseThrow();
     * lock.close();
     * }
     */
    @Override
    void close();
}
