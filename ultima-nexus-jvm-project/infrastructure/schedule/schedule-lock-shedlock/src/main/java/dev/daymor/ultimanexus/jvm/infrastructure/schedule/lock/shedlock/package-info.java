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
 * The ShedLock schedule-lock backend.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.schedule.lock.shedlock.ShedLockScheduleLockPort},
 * which fulfils the vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort}
 * so a clustered schedule fires once across the cluster. ShedLock and the
 * store behind its provider appear only here: the scheduling contracts and
 * every other layer stay unaware of them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.schedule.lock.shedlock;

import org.jspecify.annotations.NullMarked;
