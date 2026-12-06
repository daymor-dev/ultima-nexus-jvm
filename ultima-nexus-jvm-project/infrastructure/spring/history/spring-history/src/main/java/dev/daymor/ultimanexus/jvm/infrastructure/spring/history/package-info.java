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
 * The backend-neutral half of the audit-history surface.
 *
 * <p>
 * Everything here works the same whichever persistence backend actually
 * stores the revisions:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityRegistry}
 * names which entities keep a trail and how each records one,
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.EntityEventHistoryBridge}
 * appends exactly one revision per committed change,
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.EntityStateExtractor}
 * reads an entity into the neutral recorded state (and computes the
 * changed subset for the diff strategy), and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.DisclosingHistoryPort}
 * applies the caller's field restrictions to every revision read back, so
 * an audit trail cannot be used to read around a field restriction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import org.jspecify.annotations.NullMarked;
