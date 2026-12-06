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
 * Auto-configuration for the asynchronous operation runtime.
 *
 * <p>
 * Registers the {@code AsyncJobStore} (in-memory default, Redis when
 * selected), the {@code AsyncOperationDispatcher} on the managed
 * virtual-thread executor, and the job-status controller, all bound to the
 * {@code ultima-nexus.async.*} properties. The same runtime serves business
 * actions and long-running CRUD or bulk operations alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.async;

import org.jspecify.annotations.NullMarked;
