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

package dev.daymor.ultimanexus.jvm.example.spring.crud.batch;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BatchLoad;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Consignment entity showcasing a database-to-database batch load.
 *
 * <p>
 * {@link BatchLoad} generates a Spring Batch job, and the
 * {@code POST /consignments/batch/consignmentload} trigger that launches it,
 * which pages the rows of a legacy table into the consignment collection
 * through the same save path as a single {@code POST}. The legacy table keys
 * its rows by a number of its own, so the query selects that column to page by
 * and a {@code NULL} identifier, leaving each loaded consignment to be assigned
 * a fresh one.
 * </p>
 *
 * {@snippet :
 *
 * Consignment consignment = new Consignment(null, "CN-1", "DHL");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The consignment reference (non-nullable).
 * @param  carrier   The carrier name (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@BatchLoad(
    query = "SELECT legacy_id, CAST(NULL AS uuid) AS id, reference, carrier FROM legacy_consignment",
    sortKey = "legacy_id")
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateTests(performance = true)
public record Consignment(@Nullable UUID id, @NotBlank String reference, @NotBlank String carrier) {}
