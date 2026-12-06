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

import java.util.List;
import java.util.Set;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Reprocessing;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.RevertedRows;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reads the rows of a {@link FakeSource} whatever their value; the rows an owner removed by hand only on request.
 */
final class FakeReprocessing implements Reprocessing<String> {

    /** The identifiers of the rows of the source. */
    private final Set<String> known;

    /** The rows whose value an owner removed by hand. */
    private final Set<String> reverted;

    FakeReprocessing(final Set<String> sourceRows, final Set<String> revertedRows) {

        this.known = sourceRows;
        this.reverted = revertedRows;
    }

    @Override
    public Flow.Publisher<String> rows(final List<String> ids, final RevertedRows scope) {

        return ReactorFlow.toFlow(Flux.fromIterable(ids)
            .filter(known::contains)
            .filter(id -> scope == RevertedRows.INCLUDE || !reverted.contains(id)));
    }

    @Override
    public Flow.Publisher<String> ids(final String after, final int limit, final RevertedRows scope) {

        return ReactorFlow.toFlow(Flux.fromIterable(known.stream().sorted().toList())
            .filter(id -> after == null || id.compareTo(after) > 0)
            .filter(id -> scope == RevertedRows.INCLUDE || !reverted.contains(id))
            .take(limit));
    }
}
