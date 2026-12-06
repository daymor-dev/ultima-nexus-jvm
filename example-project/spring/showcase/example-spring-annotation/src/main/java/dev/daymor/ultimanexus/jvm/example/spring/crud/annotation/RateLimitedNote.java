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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.RateLimit;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Read-only note entity showcasing pure-annotation token-bucket rate
 * limiting: {@code @RateLimit(value = "1000/minute", keyBy = "API_KEY", tier = "probe=5/minute")}
 * stamps the generated {@code RateLimitedNoteController} with the
 * framework's {@code @RateLimited} marker, so its endpoints are
 * throttled per API key. The generated functional test drives
 * repeated GETs to exhaust the bucket and assert the
 * {@code 429 Too Many Requests} response, the {@code Retry-After}
 * header, the IETF {@code RateLimit-*} observability headers, and the
 * RFC 9457 problem body.
 *
 * <p>
 * The surface is restricted to the read operations
 * ({@link CrudOperation#FIND_ALL}, {@link CrudOperation#FIND_BY_ID},
 * {@link CrudOperation#EXISTS_BY_ID}). Two mechanisms keep the
 * deliberately-exhausting rate-limit test from poisoning the entity's
 * other generated read tests: the {@code API_KEY} key strategy gives
 * the rate-limit test (which sends a fixed {@code X-API-Key}) its own
 * bucket, separate from the per-IP bucket the other tests use; and a
 * tiny {@code probe} tier (5/minute) — which the rate-limit test
 * activates with an {@code X-RateLimit-Tier} header — exhausts in a
 * few requests, while ordinary traffic uses the generous 1000/minute
 * base limit and is never throttled.
 * </p>
 *
 * {@snippet :
 *
 * RateLimitedNote note = new RateLimitedNote(null, "hello");
 * }
 *
 * @param  id   the unique identifier, server-allocated on create.
 * @param  text the note text.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack(path = "/rate-limited-notes", operations = {
    CrudOperation.FIND_ALL, CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
})
@GenerateTests(performance = true)
@RateLimit(value = "1000/minute", keyBy = "API_KEY", tier = "probe=5/minute")
public record RateLimitedNote(@Nullable UUID id, String text) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
