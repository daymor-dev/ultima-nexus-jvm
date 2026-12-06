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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Survey entity pairing file attachments with the jOOQ backend.
 *
 * <p>
 * {@link StoreFile} emits its metadata repository as a Spring Data interface,
 * which only the JPA backend satisfies — so on jOOQ the framework generates the
 * implementation too, against the same {@code Tables} the entity's own adapter
 * uses. That implementation is a third query path beside the JPA derived queries
 * and the reactive {@code R2dbcEntityTemplate} ones, with its own SQL to get
 * right: the owner-scoped lookup, the owner-scoped listing and its ordering.
 * Without an entity declaring both annotations together, none of that SQL is
 * ever executed.
 * </p>
 *
 * {@snippet :
 *
 * Survey survey = new Survey(null, "SRV-1");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The human-facing survey reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@GenerateMigration
@StoreFile
@GenerateTests
public record Survey(@Nullable UUID id, String reference) {}
