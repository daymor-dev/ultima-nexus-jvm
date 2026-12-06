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
 * Transport-neutral contracts for scheduled and recurring tasks.
 *
 * <p>
 * A schedule is a driving adapter, a peer of REST, messaging, and CLI: the
 * clock triggers the same use case those transports do. This package names
 * only <em>when</em> a task runs and <em>what</em> it runs, in JDK types.
 * {@link dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition}
 * is the immutable cadence declaration,
 * {@link dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort}
 * the port an infrastructure backend implements to register one, and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun}
 * the outcome of a single firing.
 * </p>
 *
 * <p>
 * Nothing here names a scheduling library. The same definition drives a
 * thread-pool scheduler, a clustered lock-guarded scheduler, or a test
 * harness that fires ticks by hand.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import org.jspecify.annotations.NullMarked;
