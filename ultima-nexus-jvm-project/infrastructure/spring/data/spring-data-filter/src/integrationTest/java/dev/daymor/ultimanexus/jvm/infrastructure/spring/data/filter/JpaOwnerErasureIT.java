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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;

import org.hibernate.cfg.JdbcSettings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link JpaOwnerErasure} erases an owner's rows that reference
 * each other, against a live PostgreSQL.
 *
 * <p>
 * The database checks each {@code DELETE} as it runs, so a folder removed before the
 * folders inside it is refused. The erasure detaches the self-reference first, whatever
 * order the rows are removed in.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaOwnerErasureIT {

    /** The subject whose rows are erased. */
    private static final String ALICE = "alice";

    /** The subject whose rows survive. */
    private static final String BOB = "bob";

    /** The owning property. */
    private static final String OWNER = "owner";

    /** How many folders a seeded chain holds. */
    private static final long CHAIN = 3;

    /** How many top-level folders the second test seeds. */
    private static final long TOP_LEVEL = 2;

    /** The property naming the folder a folder sits in. */
    private static final String PARENT = "parent";

    /** What the folder entity declared about ownership. */
    private static final OwnershipPolicy POLICY = new OwnershipPolicy(OWNER, OWNER, List.of(), true, "", "", "");

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The persistence unit over the live container. */
    private static EntityManagerFactory entityManagerFactory;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        entityManagerFactory = new PersistenceConfiguration("owner-erasure").managedClass(OwnedFolder.class)
            .property(JdbcSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource)
            .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create")
            .createEntityManagerFactory();
    }

    @AfterAll
    static void stopDatabase() {

        entityManagerFactory.close();
        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        entityManagerFactory.runInTransaction(
            entityManager -> entityManager.createNativeQuery("DELETE FROM owned_folder").executeUpdate());
    }

    @Test
    void shouldEraseFoldersThatSitInEachOtherAndKeepOthers() {

        final UUID alicesTop = seedChainOfThree(ALICE);
        final UUID bobsRoot = seedChainOfThree(BOB);

        final long erased = entityManagerFactory.callInTransaction(
            entityManager -> JpaOwnerErasure.erase(entityManager, OwnedFolder.class, POLICY, ALICE, PARENT));

        assertThat(erased).isEqualTo(CHAIN);
        assertThat(remaining()).isEqualTo(CHAIN);
        assertThat(exists(alicesTop)).isFalse();
        assertThat(exists(bobsRoot)).isTrue();
    }

    @Test
    void shouldEraseTopLevelFoldersWhenNoSelfReferenceIsNamed() {

        final UUID first = seedRoot(ALICE);
        seedRoot(ALICE);

        final long erased = entityManagerFactory
            .callInTransaction(entityManager -> JpaOwnerErasure.erase(entityManager, OwnedFolder.class, POLICY, ALICE));

        assertThat(erased).isEqualTo(TOP_LEVEL);
        assertThat(exists(first)).isFalse();
    }

    private UUID seedChainOfThree(final String owner) {

        return entityManagerFactory.callInTransaction(entityManager -> {

            final OwnedFolder top = new OwnedFolder(UUID.randomUUID(), owner, null);
            final OwnedFolder middle = new OwnedFolder(UUID.randomUUID(), owner, top);
            final OwnedFolder leaf = new OwnedFolder(UUID.randomUUID(), owner, middle);

            entityManager.persist(top);
            entityManager.persist(middle);
            entityManager.persist(leaf);
            return top.getId();
        });
    }

    private UUID seedRoot(final String owner) {

        return entityManagerFactory.callInTransaction(entityManager -> {

            final OwnedFolder root = new OwnedFolder(UUID.randomUUID(), owner, null);

            entityManager.persist(root);
            return root.getId();
        });
    }

    private boolean exists(final UUID id) {

        return entityManagerFactory
            .callInTransaction(entityManager -> entityManager.find(OwnedFolder.class, id) != null);
    }

    private long remaining() {

        return entityManagerFactory.callInTransaction(
            entityManager -> entityManager.createQuery("SELECT COUNT(f) FROM OwnedFolder f", Long.class)
                .getSingleResult());
    }
}
