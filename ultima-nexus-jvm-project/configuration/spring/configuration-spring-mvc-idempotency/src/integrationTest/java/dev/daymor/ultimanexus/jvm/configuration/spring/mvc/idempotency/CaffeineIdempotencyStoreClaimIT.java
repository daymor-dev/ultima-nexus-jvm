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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.time.Duration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

/** Runs the claim contract against the in-memory store. */
class CaffeineIdempotencyStoreClaimIT extends AbstractIdempotencyStoreClaimTest {

    /** The capacity of the store under test. */
    private static final long CAPACITY = 1_000L;

    @Override
    IdempotencyStore newStore(final Duration claimTimeout) {

        return new CaffeineIdempotencyStore(RESPONSE_TTL, CAPACITY, claimTimeout);
    }
}
