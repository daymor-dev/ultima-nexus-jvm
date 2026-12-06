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
 * Runtime support for asynchronous operations.
 *
 * <p>
 * Holds the {@code AsyncJobStore} SPI (in-memory and Redis backends), the
 * {@code AsyncOperationDispatcher} that runs a long-running operation on the
 * framework's managed virtual-thread executor while tracking the job, and
 * the {@code AsyncJobController} the {@code 202 Accepted} response's
 * {@code Location} points at. A generated controller method delegates to the
 * {@code AsyncOperationResponder}, so the same engine serves business
 * actions and long-running CRUD or bulk operations alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async;

import org.jspecify.annotations.NullMarked;
