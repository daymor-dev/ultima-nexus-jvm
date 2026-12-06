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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.privacy;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureRequest;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;

/**
 * The web surface of a data subject's access and erasure rights.
 *
 * <p>
 * Two endpoints, both answered about a person rather than a row: an export
 * returning everything the application holds about them, and an erasure
 * removing it. The generated privacy controller implements this interface
 * and supplies the port; the request handling itself lives here so every
 * application answers these requests the same way.
 * </p>
 *
 * <p>
 * Both routes refuse by default. Before touching the port each asks the {@link SubjectAccessPolicy}, which admits the
 * subject themself and the roles the subject entity names, answers {@code 401} to a caller who is not signed in and
 * {@code 403} to a signed-in caller who is neither. The policy is an abstract accessor on purpose: a controller that
 * does not supply one does not compile, so there is no way to mount these routes open.
 * </p>
 *
 * <p>
 * The export is served as JSON — a structured, commonly used, machine-
 * readable form, which is what a portability request requires and an access
 * request accepts. A rendered document such as PDF would satisfy the second
 * and fail the first, so it is deliberately not offered here.
 * </p>
 *
 * {@snippet :
 *
 * // GET /privacy/subjects/019f94e3-.../export
 * // POST /privacy/subjects/019f94e3-.../erase {"strategy": "ANONYMIZE"}
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @since  0.9.0
 */
public interface MvcControllerPrivacy extends SubjectAccessScope {

    /**
     * Returns everything the application holds about the subject.
     *
     * <p>
     * Answers with an empty export rather than a 404 when the subject is
     * unknown: "we hold nothing about this person" is a valid and often
     * correct answer to an access request.
     * </p>
     *
     * @param  subjectId the data subject's identifier.
     * @return           the subject's data across every referencing entity.
     */
    @GetMapping("/privacy/subjects/{subjectId}/export")
    default ResponseEntity<SubjectExport> exportSubject(@PathVariable final String subjectId) {

        final SubjectRef subject = subjectRef(subjectId);
        authorize(subject);
        return ResponseEntity.ok(getSubjectDataPort().export(subject));
    }

    /**
     * Removes the subject's personal data, honouring any legal hold.
     *
     * <p>
     * Answers 200 with the erasure record when everything was removed.
     * When a retention obligation covered part of it, the erasure still
     * ran for the rest and this raises {@link ErasureWithheldException},
     * which the framework's error handling renders as 409 Conflict naming
     * each retained entity and the reason given. Reporting the partial
     * outcome as success would tell the requester their data is gone when
     * some of it lawfully is not.
     * </p>
     *
     * @param  subjectId the data subject's identifier.
     * @param  request   the requested erasure strategy.
     * @return           the record of what was erased.
     */
    @PostMapping("/privacy/subjects/{subjectId}/erase")
    default ResponseEntity<ErasureReport> eraseSubject(
        @PathVariable final String subjectId, @RequestBody final ErasureRequest request) {

        final SubjectRef subject = subjectRef(subjectId);
        authorize(subject);
        final ErasureReport report = getSubjectDataPort().erase(subject, request.resolvedStrategy());

        if (report.isPartial()) {

            throw new ErasureWithheldException(
                "The erasure removed the subject's data except where a retention obligation applies",
                withheldReasons(report));
        }
        return ResponseEntity.ok(report);
    }

    /**
     * Returns the policy deciding who may export or erase a subject.
     *
     * @return the access policy; never {@code null}.
     */
    SubjectAccessPolicy getSubjectAccessPolicy();

    /**
     * Returns the port answering the two rights.
     *
     * @return the subject-data port.
     */
    SubjectDataPort getSubjectDataPort();

    /**
     * Returns the tenant the request is scoped to.
     *
     * @return the current tenant, or {@code null} in a single-tenant
     *         deployment.
     */
    default String getTenant() {

        return "";
    }

    private void authorize(final SubjectRef subject) {

        getSubjectAccessPolicy().decide(subject, getAccessRoles()).requireAllowed();
    }

    private SubjectRef subjectRef(final String subjectId) {

        final String tenant = getTenant();

        if (tenant.isEmpty()) {

            return SubjectRef.of(getSubjectType(), subjectId);
        }
        return SubjectRef.of(getSubjectType(), subjectId, tenant);
    }

    private static List<String> withheldReasons(final ErasureReport report) {

        return report.withheld().stream().map(hold -> {

            if (hold.until() == null) {

                return hold.entityType() + ": " + hold.reason();
            }
            return hold.entityType() + ": " + hold.reason() + " until " + hold.until();
        }).toList();
    }
}
