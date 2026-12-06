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

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;

/**
 * A tenant-scoped memo that is soft-deleted and can be restored.
 *
 * <p>
 * A deleted memo stays in its tenant's trash ({@code GET /api/memos/deleted}) until it is restored
 * ({@code POST /api/memos/{id}/restore}). Both read rows the soft-delete restriction hides from every other query, so
 * the generated repository reads them with native SQL, which Hibernate's tenant filter does not reach; each statement
 * therefore binds the current tenant itself, and another tenant's deleted memo is neither listed nor restored.
 * </p>
 *
 * {@snippet :
 *
 * Memo memo = new Memo(null, "Call the supplier back");
 * }
 *
 * @param  id   The unique identifier.
 * @param  text The memo text (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(softDelete = true))
@Persistence(restorable = true)
@TenantScoped
public record Memo(@Nullable UUID id, String text) {}
