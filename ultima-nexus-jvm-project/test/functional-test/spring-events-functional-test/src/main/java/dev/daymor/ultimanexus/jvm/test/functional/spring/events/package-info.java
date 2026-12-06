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
 * Functional test support for {@code @Events} domain-event publishing.
 *
 * <p>
 * Provides {@link FTEventRecorder} — a framework-generic
 * {@code @TransactionalEventListener} bound to {@code AFTER_COMMIT} that records
 * the {@code EntityEvent} lifecycle type for any entity — registered by
 * {@link EventRecorderTestConfig}, and {@link FTEventsTest}, the default suite
 * asserting a create, update and delete each fire the matching event exactly
 * once after their transaction commits.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.events;

import org.jspecify.annotations.NullMarked;
