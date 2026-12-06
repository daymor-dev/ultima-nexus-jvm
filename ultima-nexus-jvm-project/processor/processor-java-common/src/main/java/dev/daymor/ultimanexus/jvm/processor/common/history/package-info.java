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
 * The neutral reading of an entity's audit-history declaration.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfigResolver}
 * turns a {@code @History} annotation into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig}
 * the generators consult — whether the entity keeps a trail, how much of
 * it each revision records, and whether the read endpoints are published.
 * Vendor-neutral, so every persistence backend's generator reads the same
 * declaration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.history;

import org.jspecify.annotations.NullMarked;
