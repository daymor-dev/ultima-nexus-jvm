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

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.function.Supplier;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Holds one encryption key per data subject over a reactive client.
 *
 * <p>
 * The reactive peer of the blocking JDBC key store, reading and writing the
 * same framework-owned {@code subject_key} table so a JPA and an R2DBC
 * application shred a subject the same way. It uses the
 * {@link DatabaseClient} directly rather than a mapped entity, so the key
 * table never registers a repository that would interfere with the
 * application's own R2DBC repository scanning.
 * </p>
 *
 * <p>
 * Destroying a key is a real {@code DELETE}: a key that can be restored is
 * not destroyed, and the data it protected would count as never erased.
 * </p>
 *
 * {@snippet :
 *
 * Mono<SubjectKey> key = store.getOrCreate(SubjectRef.of("Customer", customerId.toString()));
 *
 * Mono<Boolean> destroyed = store.destroy(SubjectRef.of("Customer", customerId.toString()));
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort
 * @since  0.9.0
 */
public class R2dbcSubjectKeyStore {

    /** Reads one subject's key material. */
    private static final String SELECT_SQL
        = "SELECT key_material FROM subject_key WHERE subject_type = :type AND subject_id = :id AND tenant = :tenant";

    /** Inserts a subject's key, tolerating a key another writer just created. */
    private static final String INSERT_SQL = "INSERT INTO subject_key "
        + "(subject_type, subject_id, tenant, key_material, created_at) "
        + "VALUES (:type, :id, :tenant, :material, :createdAt) "
        + "ON CONFLICT (subject_type, subject_id, tenant) DO NOTHING";

    /** Destroys a subject's key. */
    private static final String DELETE_SQL
        = "DELETE FROM subject_key WHERE subject_type = :type AND subject_id = :id AND tenant = :tenant";

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The client the statements run through. */
    private final DatabaseClient databaseClient;

    /** Generates a key for a subject that has none yet. */
    private final Supplier<SubjectKey> keyFactory;

    /** The clock the creation instant is read from. */
    private final Clock clock;

    /**
     * Creates a key store over the application's connection factory.
     *
     * @param databaseClient the client the statements run through.
     * @param keyFactory     generates a key for a subject that has none yet.
     * @param clock          the clock the creation instant is read from.
     */
    public R2dbcSubjectKeyStore(
        final DatabaseClient databaseClient, final Supplier<SubjectKey> keyFactory, final Clock clock) {

        this.databaseClient = databaseClient;
        this.keyFactory = keyFactory;
        this.clock = clock;
    }

    /**
     * Returns the subject's key, creating one if they have none.
     *
     * @param  subject the data subject whose key is needed.
     * @return         the subject's key.
     */
    public Mono<SubjectKey> getOrCreate(final SubjectRef subject) {

        return read(subject).switchIfEmpty(Mono.defer(() -> insert(subject)));
    }

    /**
     * Returns the subject's key if it still exists.
     *
     * @param  subject the data subject whose key is sought.
     * @return         the key, or empty when it was destroyed or never
     *                 created.
     */
    public Mono<SubjectKey> find(final SubjectRef subject) {

        return read(subject);
    }

    /**
     * Irreversibly destroys the subject's key.
     *
     * @param  subject the data subject to shred.
     * @return         {@code true} when a key existed and was destroyed.
     */
    public Mono<Boolean> destroy(final SubjectRef subject) {

        return bindSubject(databaseClient.sql(DELETE_SQL), subject).fetch().rowsUpdated().map(rows -> rows > 0);
    }

    private Mono<SubjectKey> read(final SubjectRef subject) {

        return bindSubject(databaseClient.sql(SELECT_SQL), subject).map(row -> SubjectKey.of(row.get(0, byte[].class)))
            .one();
    }

    private Mono<SubjectKey> insert(final SubjectRef subject) {

        final SubjectKey created = keyFactory.get();
        return bindSubject(databaseClient.sql(INSERT_SQL), subject).bind("material", created.material())
            .bind("createdAt", LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            // The insert is ignored when another writer won the race, so re-reading is what makes concurrent
            // creation idempotent — every value must be encrypted under whichever key actually landed.
            .then(read(subject))
            .defaultIfEmpty(created);
    }

    private static DatabaseClient.GenericExecuteSpec bindSubject(
        final DatabaseClient.GenericExecuteSpec spec, final SubjectRef subject) {

        return spec.bind("type", subject.subjectType())
            .bind("id", subject.subjectId())
            .bind("tenant", tenantOf(subject));
    }

    private static String tenantOf(final SubjectRef subject) {

        final String tenant = subject.tenant();

        if (tenant == null) {

            return NO_TENANT;
        }
        return tenant;
    }
}
