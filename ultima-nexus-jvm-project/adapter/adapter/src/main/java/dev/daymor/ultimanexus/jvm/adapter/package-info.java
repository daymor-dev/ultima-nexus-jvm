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
 * Provides the core adapter abstractions for the Ultima Nexus
 * hexagonal architecture.
 *
 * <p>
 * This package defines the railway-oriented adapter interfaces
 * ({@link dev.daymor.ultimanexus.jvm.adapter.Adaptable},
 * {@link dev.daymor.ultimanexus.jvm.adapter.BiAdaptable},
 * {@link dev.daymor.ultimanexus.jvm.adapter.BiToOneAdaptable}) and
 * their result types
 * ({@link dev.daymor.ultimanexus.jvm.adapter.AdaptableResult},
 * {@link dev.daymor.ultimanexus.jvm.adapter.BiAdaptableResult}).
 * These interfaces enable composable, fail-fast object conversion
 * between the application layer and external systems.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter;

import org.jspecify.annotations.NullMarked;
