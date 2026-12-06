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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The context step of {@link FakeSource}: counts its reads and can be told to fail, to emit nothing, to report other
 * genres, or to offer reference rows.
 */
final class FakeContext {

    /** The reference rows by id. */
    private final Map<String, String> known = new LinkedHashMap<>();

    /** How many times the context was read. */
    private final AtomicInteger reads = new AtomicInteger();

    /** The genres the context reports. */
    private Set<String> genres = FakeSource.VOCABULARY;

    /** The failure the context step ends with, or {@code null}. */
    private @Nullable RuntimeException failure;

    /** Whether the context step emits nothing. */
    private boolean emitsNothing;

    FakeContext reference(final String id, final String title) {

        known.put(id, title);
        return this;
    }

    FakeContext accepting(final String... accepted) {

        genres = Set.of(accepted);
        return this;
    }

    FakeContext failing(final RuntimeException cause) {

        failure = cause;
        return this;
    }

    FakeContext silent() {

        emitsNothing = true;
        return this;
    }

    int readCount() {

        return reads.get();
    }

    List<String> referenceIds() {

        return List.copyOf(known.keySet());
    }

    @Nullable
    String titleOf(final String id) {

        return known.get(id);
    }

    Flow.Publisher<Vocabulary> read() {

        reads.incrementAndGet();

        if (failure != null) {

            return ReactorFlow.toFlow(Mono.error(failure));
        }

        if (emitsNothing) {

            return ReactorFlow.toFlow(Mono.empty());
        }
        return ReactorFlow.toFlow(Mono.just(new Vocabulary(genres)));
    }
}
