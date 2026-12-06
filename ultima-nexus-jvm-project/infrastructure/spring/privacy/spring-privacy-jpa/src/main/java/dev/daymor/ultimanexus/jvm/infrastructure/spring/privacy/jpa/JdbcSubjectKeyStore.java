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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Holds one encryption key per data subject in a relational table.
 *
 * <p>
 * The key row is the whole of a crypto-shred: deleting it renders every
 * value encrypted under it permanently unreadable, wherever those bytes
 * have reached. The delete is therefore a real {@code DELETE} rather than a
 * flag — a key that can be restored is not destroyed, and a supervisory
 * authority would treat the data as never erased.
 * </p>
 *
 * <p>
 * Keys are partitioned by tenant as well as subject, so two tenants holding
 * the same subject identifier keep separate keys and erasing one cannot
 * make the other's data unreadable.
 * </p>
 *
 * {@snippet :
 *
 * SubjectKey key = store.getOrCreate(SubjectRef.of("Customer", customerId.toString()));
 *
 * boolean destroyed = store.destroy(SubjectRef.of("Customer", customerId.toString()));
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectKeyStorePort
 * @since  0.9.0
 */
public class JdbcSubjectKeyStore implements SubjectKeyStorePort {

    /** Reads one subject's key material. */
    private static final String SELECT_SQL
        = "SELECT key_material FROM subject_key WHERE subject_type = ? AND subject_id = ? AND tenant = ?";

    /** Inserts a subject's key, tolerating a key another writer just created. */
    private static final String INSERT_SQL = "INSERT INTO subject_key "
        + "(subject_type, subject_id, tenant, key_material, created_at) VALUES (?, ?, ?, ?, ?) "
        + "ON CONFLICT (subject_type, subject_id, tenant) DO NOTHING";

    /** Destroys a subject's key. */
    private static final String DELETE_SQL
        = "DELETE FROM subject_key WHERE subject_type = ? AND subject_id = ? AND tenant = ?";

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The template the statements run through. */
    private final JdbcTemplate jdbcTemplate;

    /** Generates a key for a subject that has none yet. */
    private final Supplier<SubjectKey> keyFactory;

    /** The clock the creation instant is read from. */
    private final Clock clock;

    /**
     * Creates a key store over the application's data source.
     *
     * @param jdbcTemplate the template the statements run through.
     * @param keyFactory   generates a key for a subject that has none yet.
     * @param clock        the clock the creation instant is read from.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The template, key factory and clock are shared singleton collaborators supplied by the "
            + "container.")
    public JdbcSubjectKeyStore(
        final JdbcTemplate jdbcTemplate, final Supplier<SubjectKey> keyFactory, final Clock clock) {

        this.jdbcTemplate = jdbcTemplate;
        this.keyFactory = keyFactory;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SubjectKey getOrCreate(final SubjectRef subject) {

        final Optional<SubjectKey> existing = read(subject);

        if (existing.isPresent()) {

            return existing.get();
        }
        final SubjectKey created = keyFactory.get();
        jdbcTemplate.update(INSERT_SQL, subject.subjectType(), subject.subjectId(), tenantOf(subject),
            created.material(), Timestamp.from(clock.instant()));
        // Another writer may have inserted first, in which case the insert was ignored and their key is the one every
        // value will be encrypted under — re-reading is what makes concurrent creation idempotent.
        return read(subject).orElse(created);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SubjectKey> find(final SubjectRef subject) {

        return read(subject);
    }

    @Override
    @Transactional
    public boolean destroy(final SubjectRef subject) {

        return jdbcTemplate.update(DELETE_SQL, subject.subjectType(), subject.subjectId(), tenantOf(subject)) > 0;
    }

    private Optional<SubjectKey> read(final SubjectRef subject) {

        final List<byte[]> rows = jdbcTemplate.query(SELECT_SQL, (resultSet, rowNumber) -> resultSet.getBytes(1),
            subject.subjectType(), subject.subjectId(), tenantOf(subject));

        if (rows.isEmpty()) {

            return Optional.empty();
        }
        return Optional.of(SubjectKey.of(rows.get(0)));
    }

    private static String tenantOf(final SubjectRef subject) {

        final String tenant = subject.tenant();

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }
}
