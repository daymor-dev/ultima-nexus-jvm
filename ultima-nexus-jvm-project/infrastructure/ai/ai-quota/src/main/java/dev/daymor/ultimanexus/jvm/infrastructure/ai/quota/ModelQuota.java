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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * The state of one model today.
 *
 * {@snippet :
 *
 * boolean usable = quota.available();
 * }
 *
 * @param  model        the provider's model id.
 * @param  used         requests counted today.
 * @param  remaining    requests left under the safety margin.
 * @param  limit        requests allowed under the safety margin.
 * @param  resetsAt     when the day's count starts again.
 * @param  blockedUntil when an earlier 429 lifts, or {@code null} when the model is not blocked.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record ModelQuota(
    String model, int used, int remaining, int limit, Instant resetsAt, @Nullable Instant blockedUntil) {

    /**
     * Whether the model can take a call now.
     *
     * {@snippet :
     *
     * boolean usable = quota.available();
     * }
     *
     * @return {@code true} when requests are left and no block is active.
     */
    public boolean available() {

        return remaining > 0 && blockedUntil == null;
    }
}
