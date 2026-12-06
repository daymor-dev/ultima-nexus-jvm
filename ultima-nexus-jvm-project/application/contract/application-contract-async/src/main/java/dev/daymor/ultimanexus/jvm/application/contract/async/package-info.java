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
 * Transport-neutral contracts for asynchronous operation jobs.
 *
 * <p>
 * This package holds the operation-neutral job-tracking contract shared by
 * every asynchronous operation the framework can expose — business actions
 * and long-running CRUD or bulk operations alike.
 * {@link dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob} is
 * an immutable snapshot of one tracked execution, and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJobStatus}
 * is its lifecycle state. Naming no transport and no operation kind, they
 * let any input adapter register a {@code 202 Accepted} job and any client
 * poll it to completion.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.async;

import org.jspecify.annotations.NullMarked;
