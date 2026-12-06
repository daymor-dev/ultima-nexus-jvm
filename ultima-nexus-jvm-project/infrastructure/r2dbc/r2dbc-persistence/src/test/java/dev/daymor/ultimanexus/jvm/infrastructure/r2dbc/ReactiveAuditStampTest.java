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
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.ReactiveAuditorAware;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.AuditMark;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link ReactiveAuditStamp}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveAuditStampTest {

    /** The author the test auditor resolves. */
    private static final String AUTHOR = "harbour-master";

    /** An instant with a sub-microsecond part a timestamp column cannot keep. */
    private static final Instant NANOS = Instant.parse("2026-10-25T05:30:15.123456789Z");

    /** The instant the fixed clock reads, truncated to the microsecond a timestamp column keeps. */
    private static final Instant TRUNCATED = Instant.parse("2026-10-25T05:30:15.123456Z");

    /** What the failing auditor reports. */
    private static final String NO_PRINCIPAL_SOURCE = "no principal source";

    /** The clock the cases read: fixed, so the mark is predictable. */
    private final Clock clock = Clock.fixed(NANOS, ZoneOffset.UTC);

    @Test
    void shouldCarryTheAuthorTheReactiveAuditorResolves() {

        final ReactiveAuditorAware<String> auditor = () -> Mono.just(AUTHOR);

        assertThat(new ReactiveAuditStamp(() -> auditor, clock).mark().block())
            .isEqualTo(new AuditMark(TRUNCATED, AUTHOR));
    }

    @Test
    void shouldCarryNoAuthorWhenTheAuditorNamesNone() {

        final ReactiveAuditorAware<String> anonymous = Mono::empty;

        final AuditMark mark = new ReactiveAuditStamp(() -> anonymous, clock).mark().block();

        assertThat(mark).isNotNull();
        assertThat(mark.by()).isNull();
        assertThat(mark.at()).isEqualTo(TRUNCATED);
    }

    @Test
    void shouldCarryNoAuthorWhenTheApplicationDeclaresNoAuditor() {

        final AuditMark mark = new ReactiveAuditStamp(() -> null, clock).mark().block();

        assertThat(mark).isNotNull();
        assertThat(mark.by()).isNull();
    }

    @Test
    void shouldReadTheClockAtEverySubscriptionNotWhenTheMarkIsBuilt() {

        final Clock moving = mock(Clock.class);
        final Instant first = Instant.parse("2026-10-25T05:30:15Z");
        given(moving.instant()).willReturn(first, first.plusSeconds(1));
        final Mono<AuditMark> mark = new ReactiveAuditStamp(() -> null, moving).mark();

        assertThat(mark.block().at()).isEqualTo(first);
        assertThat(mark.block().at()).isEqualTo(first.plusSeconds(1));
    }

    @Test
    void shouldNotResolveTheAuditorUntilTheWriteIsSubscribed() {

        final AtomicInteger lookups = new AtomicInteger();
        final ReactiveAuditStamp stamp = new ReactiveAuditStamp(() -> {

            lookups.incrementAndGet();
            return null;
        }, clock);

        final Mono<AuditMark> mark = stamp.mark();

        assertThat(lookups).as("building the stamp and the mark resolves nothing").hasValue(0);
        mark.block();
        assertThat(lookups).hasValue(1);
    }

    @Test
    void shouldFailTheMarkWhenTheAuditorFails() {

        final ReactiveAuditorAware<String> broken = () -> Mono.error(new IllegalStateException(NO_PRINCIPAL_SOURCE));

        assertThatThrownBy(() -> new ReactiveAuditStamp(() -> broken, clock).mark().block())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(NO_PRINCIPAL_SOURCE);
    }

    @Test
    void shouldRefuseNullClock() {

        assertThatThrownBy(() -> new ReactiveAuditStamp(() -> null, null)).isInstanceOf(NullPointerException.class)
            .hasMessageContaining("source");
    }
}
