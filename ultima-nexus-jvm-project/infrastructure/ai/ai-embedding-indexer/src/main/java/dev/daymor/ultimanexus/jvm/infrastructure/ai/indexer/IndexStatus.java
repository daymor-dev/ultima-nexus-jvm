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

import java.util.Objects;

/**
 * How far the indexing of a collection has got, counting only its live rows.
 *
 * <p>
 * The counts come from a scan of the rows the source lists, never from the vector store alone, so a vector whose row
 * is gone is not counted, and a row is counted once however many times it was embedded.
 * </p>
 *
 * {@snippet :
 *
 * IndexStatus status = indexer.status("tracks").block();
 *
 * long left = status.pending();
 * }
 *
 * @param  source    the collection name.
 * @param  rows      the live rows with a text.
 * @param  current   those whose vector matches the current text version and row version.
 * @param  pending   those without a vector, or with one of an older text or row version.
 * @param  conflicts those whose identifier holds a vector of another collection: they are left alone.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record IndexStatus(String source, long rows, long current, long pending, long conflicts) {

    /**
     * Rejects a {@code null} name.
     *
     * @param source    the collection name.
     * @param rows      the live rows.
     * @param current   the current rows.
     * @param pending   the pending rows.
     * @param conflicts the conflicting rows.
     */
    public IndexStatus {

        Objects.requireNonNull(source, "source");
    }
}
