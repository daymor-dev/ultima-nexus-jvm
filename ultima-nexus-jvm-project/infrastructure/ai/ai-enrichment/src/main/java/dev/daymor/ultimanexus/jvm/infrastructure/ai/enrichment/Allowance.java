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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * How many batches a sweep, an enqueue or a batch run may spend now.
 *
 * {@snippet :
 *
 * Allowance spent = Allowance.none(Instant.parse("2026-11-04T00:00:00Z"));
 * }
 *
 * @param  batches  the batches that may be queued, zero when the quota is spent.
 * @param  resumeAt when the quota opens again: required when it is spent, {@code null} otherwise.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record Allowance(int batches, @Nullable Instant resumeAt) {

    /**
     * Rejects a negative count, and a spent allowance that does not say when it opens again: a batch refused for
     * lack of quota is retried at that instant.
     *
     * @param batches  the batches allowed.
     * @param resumeAt when the quota opens again.
     */
    public Allowance {

        if (batches < 0) {

            throw new IllegalArgumentException("batches must not be negative");
        }

        if (batches == 0 && resumeAt == null) {

            throw new IllegalArgumentException("a spent allowance must say when the quota opens again");
        }
    }

    /**
     * An allowance with no limit of its own.
     *
     * {@snippet :
     *
     * Allowance open = Allowance.unlimited();
     * }
     *
     * @return the allowance.
     */
    public static Allowance unlimited() {

        return new Allowance(Integer.MAX_VALUE, null);
    }

    /**
     * An allowance of nothing until an instant.
     *
     * {@snippet :
     *
     * Allowance spent = Allowance.none(Instant.parse("2026-11-04T00:00:00Z"));
     * }
     *
     * @param  resumeAt when the quota opens again.
     * @return          the allowance.
     */
    public static Allowance none(final Instant resumeAt) {

        return new Allowance(0, resumeAt);
    }

    // Rows the allowance had no room for wait for the instant it opens again; with none deferred there is no wait.
    @Nullable
    Instant resumeAtWhenDeferred(final int deferred) {

        if (deferred > 0) {

            return resumeAt;
        }
        return null;
    }
}
