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

package dev.daymor.ultimanexus.jvm.processor.common.async;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;

/**
 * The resolved {@code @Async} configuration of a {@code @GenerateStack}
 * entity — which operations return {@code 202 Accepted} and how the
 * response reports the outcome.
 *
 * <p>
 * {@code present} records whether the entity carries {@code @Async} at all;
 * {@code selected} carries the explicit operation list, which is empty when
 * the annotation lists none. The two together express the
 * "empty means all eligible" rule: {@link #isAsync(AsyncOperation)} returns
 * {@code true} for every operation when the annotation is present with an
 * empty list, and only for the listed operations otherwise. The weave that
 * consumes this still gates each operation on whether the entity actually
 * exposes it, so an operation named here but not exposed is simply ignored.
 * </p>
 *
 * @param  present  whether the entity carries the {@code @Async} annotation.
 * @param  selected the explicitly listed operations, empty when the
 *                  annotation lists none (meaning all eligible).
 * @param  mode     how the asynchronous response reports its outcome.
 * @author          Malcolm Rozé
 * @see             dev.daymor.ultimanexus.jvm.annotation.Async
 * @since           0.9.0
 */
public record AsyncConfig(boolean present, Set<AsyncOperation> selected, AsyncMode mode) {

    /** The shared disabled configuration returned by {@link #disabled()}. */
    private static final AsyncConfig DISABLED
        = new AsyncConfig(false, EnumSet.noneOf(AsyncOperation.class), AsyncMode.POLL);

    /**
     * Canonical constructor performing null-validation and defensively
     * copying the operation set so the record stays immutable.
     */
    public AsyncConfig {

        Objects.requireNonNull(selected, "selected");
        Objects.requireNonNull(mode, "mode");

        if (selected.isEmpty()) {

            selected = Collections.unmodifiableSet(EnumSet.noneOf(AsyncOperation.class));
        } else {

            selected = Collections.unmodifiableSet(EnumSet.copyOf(selected));
        }
    }

    /**
     * Returns the disabled configuration. Use this when an entity carries
     * no {@code @Async} annotation — {@link #isAsync(AsyncOperation)} is
     * then {@code false} for every operation.
     *
     * @return the shared disabled {@code AsyncConfig}.
     */
    public static AsyncConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns whether the entity opts at least one operation into the
     * asynchronous response.
     *
     * @return {@code true} when {@code @Async} is present.
     */
    public boolean enabled() {

        return present;
    }

    /**
     * Returns whether the operation is selected for the asynchronous
     * response: {@code true} when {@code @Async} is present and either
     * lists the operation or lists none (meaning all eligible).
     *
     * @param  operation the operation to test.
     * @return           whether the operation is asynchronous.
     */
    public boolean isAsync(final AsyncOperation operation) {

        return present && (selected.isEmpty() || selected.contains(operation));
    }
}
