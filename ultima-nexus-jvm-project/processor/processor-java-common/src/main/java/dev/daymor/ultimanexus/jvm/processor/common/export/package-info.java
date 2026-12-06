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
 * The vendor-neutral reading of the {@code @Export} annotation.
 *
 * <p>
 * Holds {@link dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig},
 * the resolved export configuration, and
 * {@link dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver},
 * which reads it from the annotation. The Spring emission tier consumes the
 * config to generate the export controller endpoints; nothing here names a
 * document format's library.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.export;

import org.jspecify.annotations.NullMarked;
