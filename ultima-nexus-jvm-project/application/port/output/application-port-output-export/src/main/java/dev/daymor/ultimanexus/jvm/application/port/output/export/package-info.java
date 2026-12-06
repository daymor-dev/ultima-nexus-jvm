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
 * Output port contract for streaming a query's rows as a tabular
 * document.
 *
 * <p>
 * Infrastructure adapters implement
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort}
 * once per document format, writing the columns resolved by
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumns}
 * in the order they are given. Because a tabular document aligns every row
 * against a single header, the columns a caller may not read are dropped
 * once before the header is written rather than per row.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.export;

import org.jspecify.annotations.NullMarked;
