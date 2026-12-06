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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Append-only audit record demonstrating an O(1)-statement
 * predicate-driven {@code DELETE_FILTERED}.
 *
 * <p>
 * {@code AuditLog} is deliberately the simplest possible shape — a
 * flat record of scalar columns with no relationships, no embedded
 * value objects, no element collections, and no inheritance. The
 * generated {@code AuditLogEntity} therefore maps to a single
 * table with no side tables, so a filtered delete
 * ({@code DELETE /auditLogs?actionEq=...}) compiles to one
 * {@code DELETE … WHERE …} statement rather than the cascade-safe
 * load-then-delete fallback an entity with collection tables needs.
 * The {@code @Queryable(filterable = true)} surface gives the
 * filtered-write verbs a predicate to match on; the
 * {@code @Bulk(operations = {SAVE_ALL, DELETE_FILTERED})} surface
 * is the minimal pair needed to seed rows and then bulk-purge them.
 * </p>
 *
 * {@snippet :
 *
 * AuditLog event = AuditLog.builder().action("USER_LOGIN").recordedAt(Instant.now()).build();
 * }
 *
 * @param  id         The unique identifier.
 * @param  action     The audited action name (non-nullable;
 *                    filterable by exact match and prefix).
 * @param  recordedAt The instant the action was recorded
 *                    (non-nullable).
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.DELETE_FILTERED
}, maxAffectedRows = AuditLog.MAX_AFFECTED_ROWS)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record AuditLog(@Nullable UUID id, @Filter(operators = {
    Operator.EQ, Operator.STARTS_WITH
    }) String action, Instant recordedAt){

    /** The most rows one filtered write may touch. */
    static final int MAX_AFFECTED_ROWS = 3;
}
