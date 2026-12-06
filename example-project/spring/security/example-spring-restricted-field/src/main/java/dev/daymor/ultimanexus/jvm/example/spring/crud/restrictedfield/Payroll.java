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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Export;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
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
 * Payroll entity showcasing per-field access control in isolation.
 *
 * <p>
 * With {@link Secured#fieldAccess()} enabled, each {@link RestrictedField}
 * applies its own role rule: {@code taxId} is read in full only by
 * {@code ADMIN} and masked to its last four characters for everyone else, and
 * {@code salary} may be written only by {@code PAYROLL} — so the same record
 * exposes and accepts different fields for different callers, with nothing
 * else in the app to distract from the field-access feature.
 * </p>
 *
 * <p>
 * The same record is also written from the command line and from broker
 * messages, which carry no signed-in user: each acts for the principal the
 * application configures for it, so {@code salary} — which every new payroll
 * needs — can be supplied there only when that principal holds
 * {@code PAYROLL}. A create leaving it out is reported as missing on every
 * surface; over REST that is a {@code 400} naming {@code salary}.
 * </p>
 *
 * <p>
 * {@link Export} offers the list as a CSV download that obeys the same field
 * rules: the file carries {@code taxId} in full only for {@code ADMIN}, masked
 * for everyone else, and carries {@code salary}, which only writes restrict, for every caller.
 * The employee name is {@link NotBlank}, so a create with a blank name is
 * refused with the field named on REST, the command line and the broker alike.
 * </p>
 *
 * <p>
 * {@link Bulk} adds a bulk create on REST and on the broker. Every item of a
 * bulk command is held to the same rules before anything is stored, so one
 * item supplying {@code salary} without {@code PAYROLL}, or leaving it out,
 * refuses the whole batch.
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
@ExposeRest
@ExposeMessaging
@ExposeCli(command = "payroll")
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID
})
@Bulk(operations = BulkOperation.SAVE_ALL)
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true)
@Export(formats = ExportFormat.CSV)
@Secured(fieldAccess = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Payroll(
    @Nullable UUID id, @NotBlank String employeeName,
    @RestrictedField(roles = "ADMIN", onWrite = false, mask = MaskStrategy.LAST_FOUR) String taxId,
    @RestrictedField(roles = "PAYROLL", onRead = false) BigDecimal salary) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
