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
 * Emits the Spring registration that makes a {@code @Schedule} declaration
 * fire.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.SchedulableActions}
 * pairs each declaration with the business action it drives and rejects the
 * shapes a clock cannot invoke, while
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.ScheduleRegistrarGenerator}
 * emits the configuration that binds the surviving pairings to the neutral
 * scheduling port.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import org.jspecify.annotations.NullMarked;
