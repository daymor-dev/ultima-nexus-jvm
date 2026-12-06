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
 * Auto-configuration for scheduled and recurring tasks.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig}
 * wires the Spring backend behind the neutral scheduling port, and
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleProperties}
 * exposes the {@code ultima-nexus.schedule.*} surface an operator retunes a
 * declared cadence through.
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleResolver}
 * applies the precedence rule: a value configured for a schedule name always
 * wins over the one declared in code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import org.jspecify.annotations.NullMarked;
