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
 * Backend-neutral data-privacy runtime.
 *
 * <p>
 * Holds the parts of the privacy stack that do not depend on how an
 * application persists its data:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectDataContribution}
 * (the per-entity seam the annotation processor emits an implementation of),
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectErasureOrchestrator}
 * (driving those contributions in graph order while honouring legal holds),
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.DisclosingSubjectDataPort}
 * (applying the caller's field restrictions to an export so the privacy
 * endpoint cannot be read around them), and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.AesGcmSubjectCipher}
 * with
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectKeyGenerator}
 * (the per-subject key whose destruction makes a crypto-shred
 * irreversible).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import org.jspecify.annotations.NullMarked;
