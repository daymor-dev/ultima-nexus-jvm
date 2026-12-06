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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A saga log holding records in memory.
 *
 * <p>
 * The default so that a saga runs with no store configured, and the
 * backend tests use. It is deliberately not a recovery mechanism: records
 * die with the process, so an interrupted saga is lost rather than
 * resumed. An application whose sagas touch other services should
 * configure a persistent log — the framework's JPA-backed one, or its own
 * behind the same port.
 * </p>
 *
 * {@snippet :
 *
 * SagaLogPort log = new InMemorySagaLog();
 *
 * SagaCoordinatorPort coordinator = new DefaultSagaCoordinator(log);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaLogPort
 * @since  0.9.0
 */
public final class InMemorySagaLog implements SagaLogPort {

    /** The stored records, keyed by execution id. */
    private final Map<String, SagaRecord> records = new ConcurrentHashMap<>();

    @Override
    public void save(final SagaRecord record) {

        Objects.requireNonNull(record, "record");
        records.put(record.sagaId(), record);
    }

    @Override
    public Optional<SagaRecord> findById(final String sagaId) {

        Objects.requireNonNull(sagaId, "sagaId");
        return Optional.ofNullable(records.get(sagaId));
    }

    @Override
    public List<SagaRecord> findRunning() {

        return records.values().stream().filter(record -> !record.status().isTerminal()).toList();
    }

    @Override
    public List<SagaRecord> findRecent(final int limit) {

        return records.values()
            .stream()
            .sorted(Comparator.comparing(SagaRecord::startedAt).reversed())
            .limit(Math.max(0, limit))
            .toList();
    }
}
