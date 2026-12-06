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
 * Output adapters for the body-driven bulk write batch
 * primitives.
 *
 * <p>
 * Each adapter
 * ({@link dev.daymor.ultimanexus.jvm.adapter.output.bulk.OutputAdapterSaveAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.bulk.OutputAdapterUpdateAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.bulk.OutputAdapterPatchAll},
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.bulk.OutputAdapterDeleteAllById})
 * implements its
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.bulk}
 * counterpart and delegates to a data-source-specific batch
 * operation, using {@link dev.daymor.ultimanexus.jvm.adapter.Adaptable}
 * pipelines to translate the model list to the persistence
 * representation and back.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.output.bulk;

import org.jspecify.annotations.NullMarked;
