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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.util.Objects;
import java.util.Optional;

/**
 * Names a run on the wire: what a start route answers and what a client sends back to follow the run.
 *
 * <p>
 * {@code id} is the encoded {@link RunHandle}; {@code kind} and {@code name} say which route group follows it, so a
 * client builds the path without decoding anything.
 * </p>
 *
 * {@snippet :
 *
 * RunRef run = RunRef.of(handle);
 *
 * // GET /admin/enrichment/track-tags/runs/{run.id()}
 * }
 *
 * @param  id   the encoded handle, URL-safe text.
 * @param  kind the kind of work: {@code SCHEDULE}, {@code ENRICHMENT} or {@code EMBEDDING}.
 * @param  name the schedule, the enrichment source or the embedding collection.
 * @author      Malcolm Rozé
 * @see         RunHandle
 * @see         RunReport
 * @since       0.9.0
 */
public record RunRef(String id, String kind, String name) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id   the encoded handle.
     * @param kind the kind of work.
     * @param name the name of the work.
     */
    public RunRef {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
    }

    /**
     * Names the run a handle follows.
     *
     * {@snippet :
     *
     * RunRef run = RunRef.of(new RunHandle(RunHandle.EMBEDDING, "docs", Instant.now(), 2));
     * }
     *
     * @param  handle the handle.
     * @return        the reference.
     */
    public static RunRef of(final RunHandle handle) {

        return new RunRef(handle.encode(), handle.kind(), handle.name());
    }

    /**
     * Reads the handle back.
     *
     * {@snippet :
     *
     * Optional<RunHandle> handle = run.handle();
     * }
     *
     * @return the handle, or empty when the id is not one.
     */
    public Optional<RunHandle> handle() {

        return RunHandle.decode(id);
    }
}
