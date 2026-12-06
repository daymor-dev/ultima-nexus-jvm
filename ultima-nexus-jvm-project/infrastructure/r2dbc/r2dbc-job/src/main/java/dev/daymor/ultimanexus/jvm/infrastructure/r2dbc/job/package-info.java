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
 * The reactive store and worker of the durable background-job queue.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.R2dbcJobStore}
 * runs the shared statements over {@code DatabaseClient};
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobWorker}
 * polls it and subscribes each claimed attempt on a bounded scheduler;
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.DefaultReactiveJobQueue}
 * is the port producers and clients call. Reactor stays inside this package:
 * every port it implements speaks {@link java.util.concurrent.Flow}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import org.jspecify.annotations.NullMarked;
