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
 * The Spring scheduling backend for the transport-neutral scheduling port.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule.SpringScheduledTaskAdapter}
 * turns each neutral schedule declaration into a Spring
 * {@link org.springframework.scheduling.Trigger} submitted to a
 * {@link org.springframework.scheduling.TaskScheduler}, which is what allows a
 * cadence to come from configuration and to be replaced or cancelled while the
 * application runs. Spring types stay inside this package; the application
 * layer sees only the neutral port.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import org.jspecify.annotations.NullMarked;
