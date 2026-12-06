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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.privacy;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureRequest;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The reactive web surface of a data subject's access and erasure rights.
 *
 * <p>
 * The reactive peer of the blocking privacy controller, at the same paths.
 * The export is streamed record by record rather than materialised: a
 * subject with a long transaction history produces a large export, and
 * streaming keeps the memory cost bounded however much the application
 * holds about them.
 * </p>
 *
 * <p>
 * Both routes refuse by default, exactly as the blocking controller does: the {@link SubjectAccessPolicy} is asked
 * before the port, inside the chain, because the signed-in principal travels in the Reactor context and a check made
 * while the method assembles the chain would read nobody. The policy is an abstract accessor so a controller that does
 * not supply one does not compile.
 * </p>
 *
 * <p>
 * The withheld-erasure check runs <em>inside</em> the reactive chain rather
 * than around the call. A reactive method returns at assembly time, so a
 * check placed around it would inspect a publisher that has not run yet and
 * would report every erasure as complete.
 * </p>
 *
 * {@snippet :
 *
 * // GET /privacy/subjects/019f94e3-.../export streams one record at a time
 * // POST /privacy/subjects/019f94e3-.../erase {"strategy": "CRYPTO_SHRED"}
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSubjectDataPort
 * @since  0.9.0
 */
public interface ReactiveControllerPrivacy extends SubjectAccessScope {

    /**
     * Streams everything the application holds about the subject.
     *
     * <p>
     * Completes without emitting when the application holds nothing about
     * them, which is a valid answer to an access request rather than a
     * missing resource.
     * </p>
     *
     * @param  subjectId the data subject's identifier.
     * @return           the subject's records, streamed as they are read.
     */
    @GetMapping("/privacy/subjects/{subjectId}/export")
    default Flux<SubjectRecord> exportSubject(@PathVariable final String subjectId) {

        final SubjectRef subject = subjectRef(subjectId);
        return authorized(subject)
            .thenMany(Flux.defer(() -> ReactorFlow.toFlux(getReactiveSubjectDataPort().export(subject))));
    }

    /**
     * Removes the subject's personal data, honouring any legal hold.
     *
     * <p>
     * Emits the erasure record when everything was removed. When a
     * retention obligation covered part of it, the erasure still ran for
     * the rest and the chain fails with {@link ErasureWithheldException},
     * which the framework's reactive error handling renders as 409 Conflict
     * naming each retained entity and its stated reason.
     * </p>
     *
     * @param  subjectId the data subject's identifier.
     * @param  request   the requested erasure strategy.
     * @return           the record of what was erased.
     */
    @PostMapping("/privacy/subjects/{subjectId}/erase")
    default Mono<ErasureReport> eraseSubject(
        @PathVariable final String subjectId, @RequestBody final ErasureRequest request) {

        final SubjectRef subject = subjectRef(subjectId);
        return authorized(subject)
            .thenMany(Flux.defer(
                () -> ReactorFlow.toFlux(getReactiveSubjectDataPort().erase(subject, request.resolvedStrategy()))))
            .next()
            // Inside the chain, not around the call: the erase above returns at assembly, so a check placed after it
            // would see no report at all and pass every erasure as complete.
            .flatMap(ReactiveControllerPrivacy::failWhenWithheld);
    }

    /**
     * Returns the policy deciding who may export or erase a subject.
     *
     * @return the access policy; never {@code null}.
     */
    SubjectAccessPolicy getSubjectAccessPolicy();

    /**
     * Returns the reactive port answering the two rights.
     *
     * @return the reactive subject-data port.
     */
    ReactiveSubjectDataPort getReactiveSubjectDataPort();

    /**
     * Returns the tenant the request is scoped to.
     *
     * @return the current tenant, or the empty string in a single-tenant
     *         deployment.
     */
    default String getTenant() {

        return "";
    }

    private static Mono<ErasureReport> failWhenWithheld(final ErasureReport report) {

        if (report.isPartial()) {

            return Mono.error(new ErasureWithheldException(
                "The erasure removed the subject's data except where a retention obligation applies",
                withheldReasons(report)));
        }
        return Mono.just(report);
    }

    // Decided inside the chain, at subscription: the signed-in principal travels in the Reactor context, which a
    // check made while this method assembles the chain cannot see, and the refusal must also stop the port from
    // being called at all.
    private Mono<Void> authorized(final SubjectRef subject) {

        return Mono.fromRunnable(() -> getSubjectAccessPolicy().decide(subject, getAccessRoles()).requireAllowed());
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
