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

import dev.daymor.ultimanexus.jvm.annotation.BatchExport;
import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchImport;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * Waybill entity showcasing batch import and export in isolation.
 *
 * <p>
 * {@link BatchImport} and {@link BatchExport} generate Spring Batch jobs and
 * their trigger endpoints that stream waybill records to and from a CSV file,
 * so a bulk data exchange runs as a proper batch job rather than a request —
 * with nothing else in the app to distract from the batch feature.
 * </p>
 *
 * {@snippet :
 *
 * Waybill waybill = new Waybill(null, "WB-1", "DHL");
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
@GenerateTests(performance = true)
public record Waybill(@Nullable UUID id, @NotBlank String reference, @NotBlank String carrier) {}
