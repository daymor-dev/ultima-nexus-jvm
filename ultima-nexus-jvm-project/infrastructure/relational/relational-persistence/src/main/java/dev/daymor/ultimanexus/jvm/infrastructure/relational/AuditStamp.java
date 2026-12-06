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
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AuditorAware;

/**
 * Stamps the audit columns of an auditable row a store adapter writes without an ORM.
 *
 * <p>
 * JPA stamps {@code createdAt}, {@code createdBy}, {@code lastModifiedAt} and {@code lastModifiedBy} through Spring
 * Data's auditing listener. Spring Data JDBC and jOOQ have no listener the generated adapter can rely on: JDBC's
 * auditing callback decides between create and modify from whether the aggregate looks new, which an adapter that
 * assigns the identifier itself defeats, and jOOQ has none. The generated adapter therefore takes a mark here for every
 * write and puts it on the entity, with the same {@link AuditorAware} bean the JPA stack resolves its author from, so
 * one application-level auditor serves every store.
 * </p>
 *
 * <p>
 * The instants come from the server clock and the author from the application's auditor; a client never supplies
 * either. The auditor is resolved when a write is stamped, never while the adapter is built, so building the adapter
 * cannot fail. When the application declares no auditor the author is {@code null}, as under JPA.
 * </p>
 *
 * {@snippet :
 *
 * AuditStamp audit = new AuditStamp(() -> auditorAware);
 *
 * AuditMark mark = audit.mark();
 *
 * Set<String> written = AuditStamp.withModified(Set.of("title"));
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditMark
 * @since  0.9.0
 */
public final class AuditStamp {

    /** The property naming the last-modification instant. */
    private static final String LAST_MODIFIED_AT = "lastModifiedAt";

    /** The property naming the last modifier. */
    private static final String LAST_MODIFIED_BY = "lastModifiedBy";

    /** Resolves the application's auditor on each mark, answering {@code null} when it declares none. */
    private final Supplier<@Nullable AuditorAware<String>> auditor;

    /** The clock the instants are read from. */
    private final Clock clock;

    /**
     * Creates a stamp reading the system clock.
     *
     * @param auditorAware resolves the application's auditor, answering {@code null} when it declares none.
     */
    public AuditStamp(final Supplier<@Nullable AuditorAware<String>> auditorAware) {

        this(auditorAware, Clock.systemUTC());
    }

    /**
     * Creates a stamp reading the given clock.
     *
     * @param auditorAware resolves the application's auditor, answering {@code null} when it declares none.
     * @param source       the clock the instants are read from.
     */
    public AuditStamp(final Supplier<@Nullable AuditorAware<String>> auditorAware, final Clock source) {

        this.auditor = Objects.requireNonNull(auditorAware, "auditorAware");
        this.clock = Objects.requireNonNull(source, "source");
    }

    /**
     * Takes the mark of one write.
     *
     * <p>
     * The instant is truncated to the microsecond a {@code timestamptz} column keeps, so the value the write returns
     * is the value a later read finds.
     * </p>
     *
     * @return the instant now and the author the auditor resolves.
     */
    public AuditMark mark() {

        final Instant at = now(clock);

        final AuditorAware<String> resolved = auditor.get();

        if (resolved == null) {

            return new AuditMark(at, null);
        }
        return new AuditMark(at, resolved.getCurrentAuditor().orElse(null));
    }

    /**
     * Reads a clock the way a mark does, so a store that resolves its author reactively stamps the same instants.
     *
     * @param  source the clock to read.
     * @return        the instant now, truncated to the microsecond a {@code timestamptz} column keeps.
     */
    public static Instant now(final Clock source) {

        return source.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /**
     * Adds the last-modification properties to the properties a partial write sets.
     *
     * <p>
     * A write that sets only the named properties still modifies the row, so the instant and the author of that
     * modification are part of what it sets.
     * </p>
     *
     * @param  fields the properties the write sets.
     * @return        a new set holding them and the last-modification properties.
     */
    public static Set<String> withModified(final Set<String> fields) {

        final Set<String> written = new LinkedHashSet<>(fields);
        written.add(LAST_MODIFIED_AT);
        written.add(LAST_MODIFIED_BY);

        return Collections.unmodifiableSet(written);
    }
}
