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
 * The blocking runtime of the durable background-job queue, and what every
 * store backend shares.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorker}
 * polls the store, claims each declared kind's due jobs with a lease, and
 * runs them on virtual threads under the kind's deadline;
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.job.DefaultJobQueue}
 * is the port producers and clients call. The schema script and the SQL
 * statements live here so the relational and the reactive stores keep one
 * table and one set of transitions.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import org.jspecify.annotations.NullMarked;
