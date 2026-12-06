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

/**
 * Which quota a provider's 429 answer names.
 *
 * {@snippet :
 *
 * RateLimitKind kind = RateLimitKind.PER_DAY;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum RateLimitKind {

    /** The per-minute quota; it lifts within the minute. */
    PER_MINUTE,

    /** The per-day quota; it lifts at the next midnight of the reset zone. */
    PER_DAY
}
