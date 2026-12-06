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

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BatchExport;
import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchImport;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Waybill showcasing a file batch job driven end-to-end through the full CRUD
 * stack.
 *
 * <p>
 * {@code @BatchImport(format = CSV)} and {@code @BatchExport(format = CSV)}
 * generate a {@code WaybillBatchJob} Spring Batch configuration and a
 * {@code WaybillBatchController} exposing
 * {@code POST /waybills/batch/waybillimport} (a multipart CSV upload) and
 * {@code POST /waybills/batch/waybillexport}. The import reads each CSV row
 * into the waybill and saves it through the generated service; the export pages
 * the datastore back out to a CSV file. Both dispatch through the async
 * responder and return {@code 202 Accepted} with a job-status {@code Location}.
 * The upload / download bytes stage through the vendor-neutral file-storage
 * port, so the batch feature stays independent of any specific storage backend.
 * </p>
 *
 * {@snippet :
 *
 * // POST /waybills/batch/waybillimport with a CSV body of "reference,carrier" rows
 * // POST /waybills/batch/waybillexport → job-status Location, then the exported CSV
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The waybill reference (non-nullable).
 * @param  carrier   The carrier name (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@BatchExport(format = BatchFormat.CSV)
@BatchImport(format = BatchFormat.CSV)
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Waybill(@Nullable UUID id, @NotBlank String reference, @NotBlank String carrier) {}
