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

import java.util.concurrent.Flow;

/**
 * Asks the enrichment engine to have the AI redo rows that already have a value.
 *
 * <p>
 * The explicit counterpart of {@link ReactiveEnrichmentQueuePort}: the 'current' mark is ignored, a row whose AI value
 * an owner removed by hand is redone only when the request says so, and the answer states how many rows and model calls
 * were queued and what the quota left out. Authorise the caller before calling it: it spends model calls. It queues
 * batches and never calls the model itself.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<ReprocessResult> result = enrichment.reprocess("track-tags", ReprocessRequest.ofIds(List.of("42")));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveEnrichmentReprocessPort {

    /**
     * Queues the rows of a source to be redone.
     *
     * {@snippet :
     *
     * Flow.Publisher<ReprocessResult> result = enrichment.reprocess("track-tags", ReprocessRequest.all(null));
     * }
     *
     * @param  source  the source name.
     * @param  request the rows to redo.
     * @return         a publisher emitting what was queued, or signalling an {@link EnrichmentRequestException}.
     */
    Flow.Publisher<ReprocessResult> reprocess(String source, ReprocessRequest request);
}
