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
 * Reactive relational data-privacy store.
 *
 * <p>
 * The reactive peers of the blocking privacy store:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectKeyStore}
 * (one encryption key per subject, destroyed outright to make a
 * crypto-shred irreversible) and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectTrailErasure}
 * (clearing a subject's recorded audit values while keeping the trail's
 * shape). Both read and write the same framework-owned tables as their
 * blocking peers, over a reactive {@code DatabaseClient} rather than a
 * mapped entity, so a reactive application shreds a subject exactly as a
 * blocking one does without blocking the event loop.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import org.jspecify.annotations.NullMarked;
