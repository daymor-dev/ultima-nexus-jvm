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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

/**
 * An in-memory owned table for the owned bulk-service tests: each row's
 * {@code name} is its owner, {@code null} for a shared row, and the lookup it
 * hands out is narrowed to the caller's read scope as the generated persistence
 * adapter narrows it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnedRowsFixture {

    /** The ordinary subject every test acts as unless it needs the shared-row writer. */
    static final String ALICE = "alice";

    /** The other subject, whose rows the ordinary subject must never reach. */
    static final String BOB = "bob";

    /** The rows, keyed by identifier. */
    private final Map<UUID, TestIdentifiable<UUID>> rows = new LinkedHashMap<>();

    /** The caller's resolved scope. */
    private final OwnershipScope scope;

    OwnedRowsFixture(final OwnershipScope scope) {

        this.scope = scope;
    }

    UUID add(final @Nullable String owner) {

        final UUID id = UUID.randomUUID();
        rows.put(id, new TestIdentifiable<>(id, owner));
        return id;
    }

    Map<UUID, TestIdentifiable<UUID>> storedRows() {

        return rows;
    }

    OwnershipScope callerScope() {

        return scope;
    }

    OutputPortFindById<UUID, TestIdentifiable<UUID>> findById() {

        return id -> Optional.ofNullable(rows.get(id)).filter(this::readable);
    }

    TestIdentifiable<UUID> store(final TestIdentifiable<UUID> model) {

        final UUID id = Objects.requireNonNull(model.id(), "id");
        rows.put(id, model);
        return model;
    }

    private boolean readable(final TestIdentifiable<UUID> row) {

        final String owner = row.name();

        if (owner == null) {

            return scope.includesShared();
        }
        return owner.equals(scope.owner());
    }
}
