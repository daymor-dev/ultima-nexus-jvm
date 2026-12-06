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
 * Vendor-neutral durable background-job contracts.
 *
 * <p>
 * A background job is slow work that must not run on the request that asked
 * for it and must not be lost when the process stops: a media conversion, a
 * report, a bulk import. The producer records a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest}
 * through the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort};
 * a worker claims it with a lease, runs the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler}
 * declared for its kind, and records how it ended — done, due again after a
 * backoff, or given up once its attempts are spent. A worker that stops
 * mid-job leaves the lease to lapse, and the job is handed back.
 * </p>
 *
 * <p>
 * Every contract here is expressed in JDK types only — blocking ports return
 * values, reactive ports return {@link java.util.concurrent.Flow.Publisher} —
 * so the same declaration runs on a relational or a reactive backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.job;

import org.jspecify.annotations.NullMarked;
