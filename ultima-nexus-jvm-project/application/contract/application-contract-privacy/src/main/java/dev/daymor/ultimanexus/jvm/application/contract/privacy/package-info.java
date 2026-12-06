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
 * Vendor-neutral data-privacy contracts.
 *
 * <p>
 * Defines the framework-agnostic surface a data subject's access and
 * erasure rights are answered through:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef}
 * (the person a request is about, not a row),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort}
 * (the seam both rights are served by) with its reactive peer
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord}
 * (what an access request returns, in a machine-readable shape that also
 * satisfies portability),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasedEntity}
 * (the account of an erasure a controller must be able to give afterwards),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold}
 * (the data an erasure must lawfully leave behind, with its stated reason),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort}
 * (clearing an audit trail's recorded values while keeping its shape), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectCipherPort}
 * (the per-subject key whose destruction is what makes a crypto-shred
 * irreversible).
 * </p>
 *
 * <p>
 * No type here depends on Spring, an ORM, or a transport: a JPA, jOOQ, or
 * R2DBC application, blocking or reactive, answers the same request through
 * the same contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import org.jspecify.annotations.NullMarked;
