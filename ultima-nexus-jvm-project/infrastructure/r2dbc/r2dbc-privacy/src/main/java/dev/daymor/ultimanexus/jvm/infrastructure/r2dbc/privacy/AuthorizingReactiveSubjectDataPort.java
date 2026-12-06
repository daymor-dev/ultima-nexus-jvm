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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import java.util.Set;
import java.util.concurrent.Flow;
import java.util.function.Function;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Asks the {@link SubjectAccessPolicy} before the wrapped reactive port reads or erases anything.
 *
 * <p>
 * The reactive twin of the blocking authorizing port: every in-process caller of the reactive subject-data port, not
 * only the generated controller, is judged by the same policy. The decision is taken when the returned publisher is
 * subscribed, not when it is assembled, because the signed-in principal travels in the Reactor context and a check
 * made while the chain is built cannot see it; a refusal also stops the wrapped port from being touched at all.
 * </p>
 *
 * {@snippet :
 *
 * final ReactiveSubjectDataPort port = new AuthorizingReactiveSubjectDataPort(raw, policy, type -> Set.of("ADMIN"));
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessPolicy
 * @since  0.9.0
 */
public class AuthorizingReactiveSubjectDataPort implements ReactiveSubjectDataPort {

    /** The port that does the work once access is granted. */
    private final ReactiveSubjectDataPort delegate;

    /** The rule deciding who may act on a subject. */
    private final SubjectAccessPolicy policy;

    /** Resolves a subject entity type to the roles it admits besides the subject. */
    private final Function<String, Set<String>> rolesByType;

    /**
     * Creates an authorizing port over the wrapped one.
     *
     * @param delegate    the port that does the work once access is granted.
     * @param policy      the rule deciding who may act on a subject.
     * @param rolesByType resolves a subject entity type to the roles it admits, evaluated per request.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The delegate port and policy are shared singleton collaborators supplied by the container; "
            + "wrapping one is the whole purpose of this decorator.")
    public AuthorizingReactiveSubjectDataPort(
        final ReactiveSubjectDataPort delegate, final SubjectAccessPolicy policy,
        final Function<String, Set<String>> rolesByType) {

        this.delegate = delegate;
        this.policy = policy;
        this.rolesByType = rolesByType;
    }

    @Override
    public Flow.Publisher<SubjectRecord> export(final SubjectRef subject) {

        return ReactorFlow
            .toFlow(authorized(subject).thenMany(Flux.defer(() -> ReactorFlow.toFlux(delegate.export(subject)))));
    }

    @Override
    public Flow.Publisher<ErasureReport> erase(final SubjectRef subject, final ErasureStrategy strategy) {

        return ReactorFlow.toFlow(
            authorized(subject).thenMany(Flux.defer(() -> ReactorFlow.toFlux(delegate.erase(subject, strategy)))));
    }

    private Mono<Void> authorized(final SubjectRef subject) {

        return Mono
            .fromRunnable(() -> policy.decide(subject, rolesByType.apply(subject.subjectType())).requireAllowed());
    }
}
