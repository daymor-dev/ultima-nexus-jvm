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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * How many embedding requests a sweep may queue, and when more become available.
 *
 * {@snippet :
 *
 * IndexAllowance allowance = new IndexAllowance(3, null);
 * }
 *
 * @param  batches  the batches a sweep may queue, one embedding request each.
 * @param  resumeAt when requests become available again, set when none is left.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record IndexAllowance(int batches, @Nullable Instant resumeAt) {

    /**
     * Refuses a negative count.
     *
     * @param batches  the batches.
     * @param resumeAt the instant requests become available again.
     */
    public IndexAllowance {

        if (batches < 0) {

            throw new IllegalArgumentException("batches must not be negative");
        }
    }

    /**
     * The allowance of an application without a quota: only the batches per run of each source bound a sweep.
     *
     * {@snippet :
     *
     * IndexAllowance allowance = IndexAllowance.unlimited();
     * }
     *
     * @return the allowance.
     */
    public static IndexAllowance unlimited() {

        return new IndexAllowance(Integer.MAX_VALUE, null);
    }

    /**
     * No request is left until an instant.
     *
     * {@snippet :
     *
     * IndexAllowance allowance = IndexAllowance.none(tomorrow);
     * }
     *
     * @param  resumeAt when requests become available again.
     * @return          the allowance.
     */
    public static IndexAllowance none(final Instant resumeAt) {

        return new IndexAllowance(0, resumeAt);
    }
}
