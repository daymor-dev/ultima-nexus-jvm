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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.ReactiveAuditorAware;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.AuditMark;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.AuditStamp;

/**
 * Stamps the audit columns of an auditable row a generated reactive R2DBC adapter writes.
 *
 * <p>
 * The reactive twin of {@link AuditStamp}. The author of a request is in the Reactor context of the subscription that
 * carries the write, not in a thread-local, so the mark is taken as a {@code Mono} that is part of that chain: the
 * application's {@link ReactiveAuditorAware} bean reads the principal from the context it is subscribed with. The
 * instant is read, and the auditor resolved, when the write subscribes, never when the adapter is built, so a retried
 * or deferred write is stamped with the time and the author of its own run.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveAuditStamp stamp = new ReactiveAuditStamp(auditors::getIfAvailable);
 *
 * Mono<AuditMark> mark = stamp.mark();
 *
 * Mono<FolioEntity> saved = mark.flatMap(m -> template.insert(folio.toBuilder().createdAt(m.at()).build()));
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditStamp
 * @since  0.9.0
 */
public final class ReactiveAuditStamp {

    /** Resolves the application's reactive auditor on each mark, answering {@code null} when it declares none. */
    private final Supplier<@Nullable ReactiveAuditorAware<String>> auditor;

    /** The clock the instants are read from. */
    private final Clock clock;

    /**
     * Creates a stamp reading the system clock.
     *
     * @param auditorAware resolves the application's reactive auditor, answering {@code null} when it declares none.
     */
    public ReactiveAuditStamp(final Supplier<@Nullable ReactiveAuditorAware<String>> auditorAware) {

        this(auditorAware, Clock.systemUTC());
    }

    /**
     * Creates a stamp reading the given clock.
     *
     * @param auditorAware resolves the application's reactive auditor, answering {@code null} when it declares none.
     * @param source       the clock the instants are read from.
     */
    public ReactiveAuditStamp(final Supplier<@Nullable ReactiveAuditorAware<String>> auditorAware, final Clock source) {

        this.auditor = Objects.requireNonNull(auditorAware, "auditorAware");
        this.clock = Objects.requireNonNull(source, "source");
    }

    /**
     * Takes the mark of one write, on subscription.
     *
     * <p>
     * The instant is truncated to the microsecond a {@code timestamptz} column keeps, so the value the write returns
     * is the value a later read finds. A caller the auditor names nobody for, and an application with no auditor,
     * give a mark without an author.
     * </p>
     *
     * @return a publisher of the instant now and the author the auditor resolves from the subscription's context.
     */
    public Mono<AuditMark> mark() {

        return Mono.defer(() -> {

            final Instant at = AuditStamp.now(clock);
            final ReactiveAuditorAware<String> resolved = auditor.get();

            if (resolved == null) {

                return Mono.just(new AuditMark(at, null));
            }
            return resolved.getCurrentAuditor()
                .map(by -> new AuditMark(at, by))
                .defaultIfEmpty(new AuditMark(at, null));
        });
    }
}
