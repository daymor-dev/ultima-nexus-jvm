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

package dev.daymor.ultimanexus.jvm.example.spring.transport.export;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Export;
import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Invoice entity showcasing tabular downloads in isolation.
 *
 * <p>
 * {@link Export} offers the invoice list as a download: the single
 * declaration emits a {@code GET /invoices/export.csv} endpoint that
 * streams the matching rows back one at a time with the format's content
 * type, so a large result set never buffers in memory. The same filter
 * and sort the list endpoint accepts narrow the export, so a download is
 * the current query as a file.
 * </p>
 *
 * <p>
 * A renderer is selected by format at runtime from whichever renderer
 * modules are on the classpath, so requesting a format keeps the endpoint
 * neutral: adding the Excel or PDF renderer module offers those formats
 * without touching this declaration. Nothing else in the app distracts
 * from the feature.
 * </p>
 *
 * {@snippet :
 *
 * Invoice invoice = new Invoice(null, "INV-001", new BigDecimal("42.00"));
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The invoice reference.
 * @param  total     The invoice total.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@Export(formats = ExportFormat.CSV)
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Invoice(@Nullable UUID id, String reference, BigDecimal total) {}
