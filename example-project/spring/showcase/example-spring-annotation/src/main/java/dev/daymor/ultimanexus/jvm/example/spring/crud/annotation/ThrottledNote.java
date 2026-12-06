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
 * Read-only note entity showcasing a throttling rate limit:
 * {@code @RateLimit(value = "1000/minute", keyBy = "API_KEY", tier = "probe=5/second", onExceed = "THROTTLE")} holds
 * a caller that empties its bucket until a token refills, instead of refusing it with {@code 429}.
 *
 * <p>
 * The generated functional test sends more requests than the {@code probe} tier's bucket holds and asserts every one
 * is served, with the bucket reported empty along the way. The probe tier refills five tokens a second, so a held
 * request waits a fifth of a second — well within the default five-second cap
 * ({@code ultima-nexus.rate-limit.throttle.max-wait}) past which a throttled request is refused like a rejected one.
 * As on {@link RateLimitedNote}, the {@code API_KEY} key strategy keeps the suite's traffic in its own bucket, apart
 * from the entity's other generated read tests.
 * </p>
 *
 * <p>
 * No performance suite is generated: a benchmark against a throttled endpoint would measure the throttle's waits,
 * not the endpoint.
 * </p>
 *
 * {@snippet :
 *
 * ThrottledNote note = new ThrottledNote(null, "hello");
 * }
 *
 * @param  id   the unique identifier, server-allocated on create.
 * @param  text the note text.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack(path = "/throttled-notes", operations = {
    CrudOperation.FIND_ALL, CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
})
@GenerateTests
@RateLimit(value = "1000/minute", keyBy = "API_KEY", tier = "probe=5/second", onExceed = "THROTTLE")
public record ThrottledNote(@Nullable UUID id, String text) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
