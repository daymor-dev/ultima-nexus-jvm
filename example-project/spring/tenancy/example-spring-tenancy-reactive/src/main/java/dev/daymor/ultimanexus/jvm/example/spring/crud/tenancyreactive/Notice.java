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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Schedule;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A notice a tenant posts, expired nightly by a scheduled bulk action.
 *
 * <p>
 * A schedule fires with no tenant, and a tenant-scoped store refuses to run without one, so the schedule of this
 * entity runs once for every tenant the application's {@code TenantDirectory} lists ({@link ExampleTenants}), each run
 * carrying its tenant in its Reactor context. A tenant the directory does not list is never swept, and a tenant whose
 * run fails does not keep the next from running.
 * </p>
 *
 * @param  id      the identifier, allocated on create.
 * @param  text    what the notice says.
 * @param  expired whether the notice has expired.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@TenantScoped
@PersistR2dbc
@GenerateMigration
@ExposeReactiveRest
public record Notice(@Nullable UUID id, String text, boolean expired) {

    /**
     * Expires the notice: a bulk action fired nightly, once per listed tenant, and also reachable as
     * {@code POST /api/notices/expire} under the caller's tenant.
     *
     * @return A notice marked expired.
     */
    @Action(bulk = true)
    @Schedule(name = "notice-expiry", cron = "0 0 3 * * *", zone = "UTC")
    public Notice expire() {

        return new Notice(id, text, true);
    }
}
