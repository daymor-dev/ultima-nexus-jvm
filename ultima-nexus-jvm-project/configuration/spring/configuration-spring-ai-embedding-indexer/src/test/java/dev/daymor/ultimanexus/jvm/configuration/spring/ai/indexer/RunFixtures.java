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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;

/**
 * The run routes' rules and answers the route tests share.
 */
final class RunFixtures {

    /** The rules of the run routes, on a clock that stands at the epoch where the stub queue enqueues. */
    static final RunRoutes ROUTES = new RunRoutes(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), Duration.ofHours(1));

    private RunFixtures() {

        // Not instantiable
    }

    /**
     * Names the run a start route answers for a number of batches.
     *
     * @param  batches the batches queued.
     * @return         the reference.
     */
    static RunRef of(final int batches) {

        return ROUTES.ref(RunHandle.EMBEDDING, Stubs.NAME, Instant.EPOCH, batches);
    }

    /**
     * Reads the result out of a reprocess answer.
     *
     * @param  response the route's answer.
     * @return          the result it carries.
     */
    static EmbeddingReprocessResult resultOf(final ResponseEntity<Object> response) {

        return ((EmbeddingReprocessStarted) response.getBody()).result();
    }
}
