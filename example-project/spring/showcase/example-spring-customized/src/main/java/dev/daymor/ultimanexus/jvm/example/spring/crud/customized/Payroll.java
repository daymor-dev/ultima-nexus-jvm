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
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Demonstrates field-level read masking and write guards via
 * {@link RestrictedField} on a {@link Secured#fieldAccess()}-opt-in
 * entity.
 *
 * <p>
 * The {@code taxId} field is read-restricted to the
 * {@code ADMIN} role and masked with {@link MaskStrategy#LAST_FOUR}
 * for everyone else. The {@code salary} field is write-restricted
 * to the {@code PAYROLL} role — unauthorised write attempts return
 * HTTP 403 with an RFC 9457 ProblemDetail body — but readable by
 * any authenticated principal (no read gate).
 * </p>
 *
 * <p>
 * The functional test {@code PayrollRestrictedFieldFT} drives the
 * combinations via a test-only role-switching
 * {@code SecurityContextAccessor} so the wiring is exercised end
 * to end against a real PostgreSQL container without requiring
 * the application to opt in to {@code SecurityFilterChain} or
 * configure a JWT decoder.
 * </p>
 *
 * <p>
 * {@link History} adds a queryable audit trail that honours those same
 * field restrictions: a caller without the {@code ADMIN} role reads the
 * {@code taxId} masked in a past revision exactly as on the entity itself,
 * so the trail cannot be used to read around a field restriction. This is
 * the edge case a pure-annotation example cannot show — the trail's real
 * values are stored, and the mask is applied when a revision is read.
 * </p>
 *
 * {@snippet :
 *
 * Payroll payroll = new Payroll(null, "Ada Lovelace", "1234567890", new BigDecimal("60000.00"));
 * }
 *
 * @param  id           The unique identifier.
 * @param  employeeName The non-restricted employee name.
 * @param  taxId        The tax identifier — read-restricted to
 *                      {@code ADMIN}, masked with
 *                      {@link MaskStrategy#LAST_FOUR} on read for
 *                      other principals.
 * @param  salary       The salary — write-restricted to
 *                      {@code PAYROLL}; readable by any
 *                      authenticated principal.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Secured(fieldAccess = true)
@Events
@History
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Payroll(
    @Nullable UUID id, String employeeName,
    @RestrictedField(roles = "ADMIN", onWrite = false, mask = MaskStrategy.LAST_FOUR) String taxId,
    @RestrictedField(roles = "PAYROLL", onRead = false) BigDecimal salary) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
