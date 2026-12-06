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

import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A timesheet owned by the subject who filed it, written over the command line and broker messages.
 *
 * <p>
 * A command and a broker message carry no signed-in user, so each surface acts as the principal configured for it
 * ({@code ultima-nexus.cli.principal.name}, {@code ultima-nexus.messaging.consumer.principal.name}), and that
 * principal is the owner: a timesheet filed without an owner belongs to the principal, a timesheet naming another
 * owner is refused, and the principal reaches only the timesheets it owns.
 * </p>
 *
 * {@snippet :
 *
 * // timesheet save --body '{"week":"2026-W40"}' files a timesheet owned by the configured operator
 * }
 *
 * @param  id    the identifier, assigned on save.
 * @param  week  the week the timesheet covers.
 * @param  owner the subject owning the timesheet, stamped from the acting principal when unset.
 * @author       Malcolm Rozé
 * @see          Payroll
 * @since        0.9.0
 */
@ExposeMessaging
@ExposeCli(command = "timesheet")
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(readRoles = "PAYROLL", writeRoles = "PAYROLL")
@OwnedBy("owner")
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
@Builder(toBuilder = true)
public record Timesheet(@Nullable UUID id, String week, @Nullable String owner) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
