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

package dev.daymor.ultimanexus.jvm.example.spring.crud.securitygroup;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Payroll entity composing role-based access with per-field masking.
 *
 * <p>
 * {@link Secured} with {@link Secured#fieldAccess()} guards the controller and
 * enables per-field rules, so each {@link RestrictedField} applies its own
 * role: {@code taxId} is read in full only by {@code ADMIN} and masked to its
 * last four characters for everyone else, and {@code salary} may be written
 * only by {@code PAYROLL} — showing entity-level and field-level security
 * compose.
 * </p>
 *
 * {@snippet :
 *
 * Payroll payroll = new Payroll(null, "Jane", "123456789", new BigDecimal("50000"));
 * }
 *
 * @param  id           The unique identifier.
 * @param  employeeName The employee name (non-nullable).
 * @param  taxId        The tax identifier — read in full by ADMIN, masked for others.
 * @param  salary       The salary — written only by the PAYROLL role.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Secured(fieldAccess = true)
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
