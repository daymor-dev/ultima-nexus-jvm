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

/**
 * The Excel export backend.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.export.excel.ExcelExportPort},
 * which fulfils the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort}
 * by streaming an Office Open XML workbook one row at a time. The
 * spreadsheet library appears only here: the application layer, the
 * generated code, and every other export backend stay unaware of it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.export.excel;

import org.jspecify.annotations.NullMarked;
