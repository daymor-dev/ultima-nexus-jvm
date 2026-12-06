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
 * Adapter-plan resolution: which input and output adapters an entity's
 * generated stack should carry.
 *
 * <p>
 * The use-case core is transport- and storage-neutral;
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan}
 * records the driving (input) and driven (output) adapters chosen for
 * an entity, and
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader}
 * resolves it from the entity's adapter annotations, applying the
 * conventional REST + JPA defaults when none is named.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import org.jspecify.annotations.NullMarked;
