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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.AuditorAware;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AuditStamp}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AuditStampTest {

    /** A property a partial write sets. */
    private static final String TITLE = "title";

    /** A creation property no later write may set. */
    private static final String CREATED_AT = "createdAt";

    /** The author the test auditor resolves. */
    private static final String AUTHOR = "harbour-master";

    /** An instant with a sub-microsecond part a timestamp column cannot keep. */
    private static final Instant NANOS = Instant.parse("2026-10-25T05:30:15.123456789Z");

    /** The clock every case reads: fixed, so the mark is predictable. */
    private final Clock clock = Clock.fixed(NANOS, ZoneOffset.UTC);

    @Test
    void shouldTruncateTheInstantToTheMicrosecondTheColumnKeeps() {

        final AuditMark mark = new AuditStamp(() -> null, clock).mark();

        assertThat(mark.at()).isEqualTo(Instant.parse("2026-10-25T05:30:15.123456Z"));
    }

    @Test
    void shouldTruncateTheInstantOfAnyClockTheSameWay() {

        assertThat(AuditStamp.now(clock)).isEqualTo(new AuditStamp(() -> null, clock).mark().at());
    }

    @Test
    void shouldCarryTheAuthorTheAuditorResolves() {

        final AuditorAware<String> auditor = () -> Optional.of(AUTHOR);

        assertThat(new AuditStamp(() -> auditor, clock).mark().by()).isEqualTo(AUTHOR);
    }

    @Test
    void shouldCarryNoAuthorWhenTheAuditorNamesNone() {

        final AuditorAware<String> anonymous = Optional::empty;

        assertThat(new AuditStamp(() -> anonymous, clock).mark().by()).isNull();
    }

    @Test
    void shouldCarryNoAuthorWhenTheApplicationDeclaresNoAuditor() {

        assertThat(new AuditStamp(() -> null, clock).mark().by()).isNull();
    }

    @Test
    void shouldReadTheClockOnEveryMark() {

        final Instant first = Instant.parse("2026-10-25T05:30:15Z");
        final Instant second = first.plusSeconds(1);
        final AuditStamp stamp = new AuditStamp(() -> null, new SequenceClock(List.of(first, second)));

        assertThat(stamp.mark().at()).isEqualTo(first);
        assertThat(stamp.mark().at()).isEqualTo(second);
    }

    @Test
    void shouldAddTheLastModificationPropertiesToPartialWrite() {

        final Set<String> written = AuditStamp.withModified(Set.of(TITLE));

        assertThat(written).containsExactlyInAnyOrder(TITLE, "lastModifiedAt", "lastModifiedBy");
    }

    @Test
    void shouldNeverAddTheCreationPropertiesToPartialWrite() {

        assertThat(AuditStamp.withModified(Set.of(TITLE))).doesNotContain(CREATED_AT, "createdBy");
    }

    @Test
    void shouldLeaveTheCallersSetUntouchedWhenAddingTheLastModificationProperties() {

        final Set<String> given = Set.of(TITLE);

        AuditStamp.withModified(given);

        assertThat(given).containsExactly(TITLE);
    }

    @Test
    void shouldReturnSetNoOneCanChange() {

        final Set<String> written = AuditStamp.withModified(Set.of(TITLE));

        assertThatThrownBy(() -> written.add(CREATED_AT)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldNotResolveTheAuditorUntilWriteIsStamped() {

        final int[] lookups = {
            0
        };
        final AuditStamp stamp = new AuditStamp(() -> {

            lookups[0]++;
            return null;
        }, clock);

        assertThat(lookups[0]).as("building the stamp resolves nothing").isZero();
        stamp.mark();
        assertThat(lookups[0]).isEqualTo(1);
    }

    @Test
    void shouldRefuseNullClock() {

        assertThatThrownBy(() -> new AuditStamp(() -> null, null)).isInstanceOf(NullPointerException.class)
            .hasMessageContaining("source");
    }

    /** A clock that answers the given instants one after the other. */
    private static final class SequenceClock extends Clock {

        /** The instants still to answer. */
        private final Iterator<Instant> remaining;

        SequenceClock(final List<Instant> instants) {

            super();
            this.remaining = instants.iterator();
        }

        @Override
        public ZoneId getZone() {

            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {

            return this;
        }

        @Override
        public Instant instant() {

            return remaining.next();
        }
    }
}
