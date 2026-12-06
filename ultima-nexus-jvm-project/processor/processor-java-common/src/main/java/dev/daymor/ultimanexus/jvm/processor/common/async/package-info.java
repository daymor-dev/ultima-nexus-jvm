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
 * Vendor-neutral resolution of the {@code @Async} companion annotation.
 *
 * <p>
 * Holds {@code AsyncConfig} — the resolved per-entity async configuration
 * (which operations return {@code 202 Accepted} and the response mode) —
 * and {@code AsyncConfigResolver}, which reads it from the annotation
 * mirror. The Spring controller weave consumes the config to emit the
 * {@code 202 Accepted} overrides.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.async;

import org.jspecify.annotations.NullMarked;
