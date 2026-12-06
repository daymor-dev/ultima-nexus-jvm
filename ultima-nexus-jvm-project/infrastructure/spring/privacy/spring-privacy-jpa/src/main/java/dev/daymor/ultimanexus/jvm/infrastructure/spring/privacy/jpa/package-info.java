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
 * Relational data-privacy store.
 *
 * <p>
 * Holds the parts of the privacy stack that talk to a relational database:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.JdbcSubjectKeyStore}
 * (one encryption key per subject, destroyed outright to make a
 * crypto-shred irreversible),
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.JdbcSubjectTrailErasure}
 * (clearing a subject's recorded audit values while keeping the trail's
 * shape, scoped by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.SubjectTrailScope}),
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.SubjectKeySchemaInitializer}
 * (provisioning the key table at startup).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa;

import org.jspecify.annotations.NullMarked;
