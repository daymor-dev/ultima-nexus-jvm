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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

/**
 * How a multiplatform frontend keeps its data on the device.
 *
 * <p>
 * The three modes are one choice rather than two flags: a write-only repository is a variant of the offline one, and
 * making it a mode leaves no combination that means nothing.
 * </p>
 *
 * {@snippet :
 *
 * OfflineMode mode = OfflineMode.of(true, false);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendDirective
 * @since  0.9.0
 */
public enum OfflineMode {

    /** The screens call the server directly. */
    NONE,

    /** A local store is the source of truth and writes are queued. */
    SYNCED,

    /** Only the write queue and its push exist: no pull, no store, no screens. */
    QUEUE_ONLY;

    /**
     * Resolves the mode the annotation members ask for.
     *
     * @param  offline   the {@code offline} member.
     * @param  queueOnly the {@code queueOnly} member, which implies an offline repository.
     * @return           the mode.
     */
    public static OfflineMode of(final boolean offline, final boolean queueOnly) {

        if (queueOnly) {

            return QUEUE_ONLY;
        }

        if (offline) {

            return SYNCED;
        }
        return NONE;
    }

    /**
     * Whether an offline repository is generated.
     *
     * @return {@code true} unless the screens call the server directly.
     */
    public boolean offline() {

        return this != NONE;
    }
}
