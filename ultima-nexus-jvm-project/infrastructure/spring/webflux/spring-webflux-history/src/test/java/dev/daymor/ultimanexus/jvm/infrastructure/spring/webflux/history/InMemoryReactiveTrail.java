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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A trail held in memory and served newest first, page by page, as a store serves it without totals.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemoryReactiveTrail implements ReactiveHistoryPort {

    /** The recorded revisions, newest first. */
    private final List<HistoryRecord> newestFirst;

    InMemoryReactiveTrail(final List<HistoryRecord> revisions) {

        final List<HistoryRecord> ordered = new ArrayList<>(revisions);
        ordered.sort(Comparator.comparingLong(HistoryRecord::revision).reversed());
        this.newestFirst = List.copyOf(ordered);
    }

    @Override
    public Flow.Publisher<Page<HistoryRecord>> findRevisions(final HistoryQuery query, final PageRequest request) {

        final OffsetPageRequest offset = (OffsetPageRequest) request;
        final int from = (int) Math.min(newestFirst.size(), (offset.page() - 1) * offset.size());
        final int to = Math.min(newestFirst.size(), from + offset.size());
        return ReactorFlow.toFlow(Mono.just(OffsetPage.of(newestFirst.subList(from, to), request)));
    }

    @Override
    public Flow.Publisher<HistoryRecord> findRevision(final HistoryQuery query) {

        return ReactorFlow.toFlow(Flux.fromIterable(newestFirst).filter(found -> found.revision() == query.revision()));
    }
}
