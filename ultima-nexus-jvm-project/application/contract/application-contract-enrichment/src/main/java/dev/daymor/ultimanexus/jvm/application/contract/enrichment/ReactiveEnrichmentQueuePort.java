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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.List;
import java.util.concurrent.Flow;

/**
 * Asks the enrichment engine to fill the value of given rows now, instead of waiting for the next sweep.
 *
 * <p>
 * It is the same work the sweep does, for rows the application names: the rows that already have a value are skipped,
 * the others go to the job queue in batches within the quota allowance, and a row already in a waiting or running
 * batch is never asked for twice at once. What the quota has no room for is left to the next sweep. It never calls the
 * model itself; the batch job does.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<EnqueueResult> result = enrichment.enqueue("track-tags", List.of(track.id().toString()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveEnrichmentQueuePort {

    /**
     * Queues the rows of a source that still lack a value.
     *
     * {@snippet :
     *
     * Flow.Publisher<EnqueueResult> result = enrichment.enqueue("track-tags", List.of("42", "43"));
     * }
     *
     * @param  source the source name.
     * @param  ids    the row identifiers; repeated ones count once.
     * @return        a publisher emitting what was done, or signalling an {@link EnrichmentRequestException} for an
     *                unknown source, an invalid identifier, too many identifiers, or identifiers no row has.
     */
    Flow.Publisher<EnqueueResult> enqueue(String source, List<String> ids);
}
