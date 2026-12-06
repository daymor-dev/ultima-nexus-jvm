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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Identifies the data subject a privacy request is answered about.
 *
 * <p>
 * A subject reference is the person, not a row: the same reference resolves
 * every entity that holds their data, however many tables that spans. It
 * carries the subject entity's type and identifier rendered as text, so the
 * contract stays neutral over the identifier type an application chose —
 * a {@code UUID}, a {@code Long}, a natural key.
 * </p>
 *
 * <p>
 * The {@code tenant} scopes the request in a multi-tenant deployment. It is
 * part of the reference rather than an ambient lookup so that a request can
 * never silently cross a tenant boundary: two tenants may legitimately hold
 * the same subject identifier, and they are different people.
 * </p>
 *
 * {@snippet :
 *
 * SubjectRef subject = SubjectRef.of("Customer", customerId.toString(), tenantId);
 *
 * SubjectExport export = subjectDataPort.export(subject);
 * }
 *
 * @param  subjectType the simple name of the subject entity, never
 *                     {@code null} or blank.
 * @param  subjectId   the subject's identifier rendered as text, never
 *                     {@code null} or blank.
 * @param  tenant      the owning tenant, or {@code null} in a single-tenant
 *                     deployment.
 * @author             Malcolm Rozé
 * @see                SubjectDataPort
 * @since              0.9.0
 */
public record SubjectRef(String subjectType, String subjectId, @Nullable String tenant) {

    /**
     * Creates a subject reference, rejecting a {@code null} or blank type
     * or identifier.
     *
     * @param subjectType the subject entity's simple name.
     * @param subjectId   the subject's identifier as text.
     * @param tenant      the owning tenant, or {@code null}.
     */
    public SubjectRef {

        Objects.requireNonNull(subjectType, "subjectType");
        Objects.requireNonNull(subjectId, "subjectId");

        if (subjectType.isBlank()) {

            throw new IllegalArgumentException("subjectType must not be blank");
        }

        if (subjectId.isBlank()) {

            throw new IllegalArgumentException("subjectId must not be blank");
        }
    }

    /**
     * Creates a tenant-scoped subject reference.
     *
     * @param  subjectType the subject entity's simple name.
     * @param  subjectId   the subject's identifier as text.
     * @param  tenant      the owning tenant.
     * @return             the subject reference.
     */
    public static SubjectRef of(final String subjectType, final String subjectId, final @Nullable String tenant) {

        return new SubjectRef(subjectType, subjectId, tenant);
    }

    /**
     * Creates a subject reference for a single-tenant deployment.
     *
     * @param  subjectType the subject entity's simple name.
     * @param  subjectId   the subject's identifier as text.
     * @return             the subject reference, with no tenant.
     */
    public static SubjectRef of(final String subjectType, final String subjectId) {

        return new SubjectRef(subjectType, subjectId, null);
    }
}
