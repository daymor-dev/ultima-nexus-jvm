/*
 * Copyright (C) 2026 daymor.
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
 * A focused example of durable background jobs on the reactive stack.
 *
 * <p>
 * A report is rendered in the background: the request that asks for it is
 * answered at once, a worker claims the job with a lease and renders it on a
 * bounded scheduler — never on an event loop — and a failed rendering is
 * retried with backoff until it succeeds or is given up. A worker that stops
 * mid-rendering leaves its lease to lapse and the job is handed back. The
 * client lists a report's renditions to see where each stands.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import org.jspecify.annotations.NullMarked;
