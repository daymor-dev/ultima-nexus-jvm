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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Schedule;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A tenant-scoped invitation that a nightly schedule expires.
 *
 * <p>
 * A schedule fires with no tenant, and the tenant-scoped store refuses to run without one. The scheduled bulk action
 * therefore runs once for every tenant the application's {@code TenantDirectory} lists ({@link ExampleTenants}), with
 * that tenant bound: each run expires its own tenant's invitations and never touches another tenant's rows. A tenant
 * the directory does not list is not swept.
 * </p>
 *
 * {@snippet :
 *
 * Invitation invitation = new Invitation(null, "ada@example.com", false);
 * }
 *
 * @param  id      The unique identifier.
 * @param  email   The invited address (non-nullable).
 * @param  expired Whether the scheduled run has expired the invitation.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@TenantScoped
public record Invitation(@Nullable UUID id, String email, boolean expired) {

    /**
     * Expires the invitation: a bulk action fired nightly, once per listed tenant, and also reachable as
     * {@code POST /api/invitations/expire} under the caller's tenant.
     *
     * @return An invitation marked expired.
     */
    @Action(bulk = true)
    @Schedule(name = "invitation-expiry", cron = "0 0 3 * * *", zone = "UTC")
    public Invitation expire() {

        return new Invitation(id, email, true);
    }
}
