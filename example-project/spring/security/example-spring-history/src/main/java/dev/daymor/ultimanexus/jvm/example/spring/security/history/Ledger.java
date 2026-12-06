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

package dev.daymor.ultimanexus.jvm.example.spring.security.history;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ledger entity showcasing a queryable audit trail in isolation.
 *
 * <p>
 * {@link History} records one revision per committed create, update, and
 * delete, and publishes them at {@code GET /ledgers/{id}/history} —
 * newest first — with a single past revision at
 * {@code GET /ledgers/{id}/history/{revision}}. A ledger is the natural
 * subject: the current balance answers "what is it now", while the trail
 * answers "who changed it, to what, and when" — the question the entity's
 * own fields cannot.
 * </p>
 *
 * <p>
 * The default {@code SNAPSHOT} strategy records the entity's full state at
 * each revision, so reading a past version is a single row read. Recording
 * rides the entity's committed domain events, which is why {@link Events}
 * is declared alongside.
 * </p>
 *
 * {@snippet :
 *
 * Ledger ledger = new Ledger(null, "ACC-1001", new BigDecimal("250.00"));
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The ledger reference (non-nullable).
 * @param  balance   The current balance — every change to it is recorded.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@PersistJpa
@Queryable(filterable = true)
@Events
@History
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Ledger(@Nullable UUID id, String reference, BigDecimal balance) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
