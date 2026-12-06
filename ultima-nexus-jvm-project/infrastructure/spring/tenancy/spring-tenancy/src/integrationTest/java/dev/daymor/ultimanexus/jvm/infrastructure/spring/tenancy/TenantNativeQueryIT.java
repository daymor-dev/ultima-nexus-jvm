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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaDelete;

import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.MultiTenancySettings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.spel.ExtensionAwareEvaluationContextProvider;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving the native SQL of a restorable row-level tenant-scoped repository stays inside the current
 * tenant, against a live PostgreSQL.
 *
 * <p>
 * Hibernate confines its own queries to the session's tenant, but not native SQL. A soft-deleted row is hidden from
 * every Hibernate query, so restoring it, reading it and listing the trash are native SQL; each must carry the tenant
 * condition itself, or one tenant could read and restore another tenant's deleted rows by id.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantNativeQueryIT {

    /** The tenant owning the row. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** The text every seeded memo carries. */
    private static final String MEMO_TEXT = "remember";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The tenant bound to the running thread. */
    private static final ThreadLocalTenantContext TENANT_CONTEXT = new ThreadLocalTenantContext();

    /** Marks work that belongs to no tenant, as background jobs do. */
    private static final ThreadLocalSystemWorkScope SYSTEM_WORK = new ThreadLocalSystemWorkScope();

    /** The persistence unit over the live container. */
    private static EntityManagerFactory entityManagerFactory;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        entityManagerFactory = new PersistenceConfiguration("tenant-native-query").managedClass(RestorableMemo.class)
            .property(JdbcSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource)
            .property(MultiTenancySettings.MULTI_TENANT_IDENTIFIER_RESOLVER,
                new TenantContextIdentifierResolver(TENANT_CONTEXT, SYSTEM_WORK::active))
            .property(PersistenceConfiguration.SCHEMAGEN_DATABASE_ACTION, "drop-and-create")
            .createEntityManagerFactory();
    }

    @AfterAll
    static void stopDatabase() {

        entityManagerFactory.close();
        POSTGRES.stop();
    }

    @BeforeEach
    void clearRows() {

        TENANT_CONTEXT.set(ACME);
        inTransaction(
            entityManager -> entityManager.createNativeQuery("DELETE FROM " + RestorableMemo.TABLE).executeUpdate());
    }

    @AfterEach
    void unbindTenant() {

        TENANT_CONTEXT.clear();
    }

    @Test
    void shouldNotRestoreAnotherTenantsDeletedRowWhenItsIdIsKnown() {

        // Arrange
        final UUID id = deletedMemoOf(ACME);
        TENANT_CONTEXT.set(GLOBEX);

        // Act
        inTransaction(repository(repository -> {

            repository.restoreById(id);
            return id;
        }));

        // Assert
        TENANT_CONTEXT.set(ACME);
        final Optional<RestorableMemo> visible = inTransaction(repository(repository -> repository.findById(id)));
        assertThat(visible).as("still deleted in acme").isEmpty();
    }

    @Test
    void shouldNotReadAnotherTenantsDeletedRowWhenItsIdIsKnown() {

        // Arrange
        final UUID id = deletedMemoOf(ACME);
        TENANT_CONTEXT.set(GLOBEX);

        // Act
        final Optional<RestorableMemo> read
            = inTransaction(repository(repository -> repository.findByIdIncludingDeleted(id)));

        // Assert
        assertThat(read).isEmpty();
    }

    @Test
    void shouldListOnlyTheCurrentTenantsDeletedRows() {

        // Arrange
        final UUID acmeRow = deletedMemoOf(ACME);
        final UUID globexRow = deletedMemoOf(GLOBEX);

        // Act
        final List<RestorableMemo> trash = inTransaction(repository(RestorableMemoRepository::findAllDeleted));

        // Assert
        assertThat(trash).extracting(RestorableMemo::getId).containsExactly(globexRow).doesNotContain(acmeRow);
    }

    @Test
    void shouldRestoreAndReadTheCurrentTenantsOwnDeletedRow() {

        // Arrange
        final UUID id = deletedMemoOf(ACME);

        // Act
        final boolean readable = inTransaction(
            repository(repository -> repository.findByIdIncludingDeleted(id).map(RestorableMemo::isDeleted)))
            .orElse(false);
        inTransaction(repository(repository -> {

            repository.restoreById(id);
            return id;
        }));

        // Assert
        final Optional<RestorableMemo> restored = inTransaction(repository(repository -> repository.findById(id)));
        assertThat(readable).as("the deleted row is readable by its tenant").isTrue();
        assertThat(restored).as("restored in acme").isPresent();
    }

    @Test
    void shouldNotSoftDeleteAnotherTenantsRowWhenItsIdIsKnown() {

        // Arrange
        final UUID id = liveMemoOf(ACME);
        TENANT_CONTEXT.set(GLOBEX);

        // Act
        inTransaction(repository(repository -> {

            repository.deleteById(id);
            return id;
        }));

        // Assert
        TENANT_CONTEXT.set(ACME);
        final Optional<RestorableMemo> kept = inTransaction(repository(repository -> repository.findById(id)));
        assertThat(kept).as("the delete statement runs only for a row the tenant's session loaded").isPresent();
    }

    @Test
    void shouldConfineBulkStatementsHibernateBuildsToTheCurrentTenant() {

        // Arrange
        final UUID id = liveMemoOf(ACME);
        TENANT_CONTEXT.set(GLOBEX);

        // Act
        final int updated
            = inTransaction(entityManager -> entityManager.createQuery("update RestorableMemo m set m.text = :text")
                .setParameter("text", "overwritten")
                .executeUpdate());
        final int deleted = inTransaction(entityManager -> {

            final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
            final CriteriaDelete<RestorableMemo> delete = builder.createCriteriaDelete(RestorableMemo.class);
            delete.from(RestorableMemo.class);
            return entityManager.createQuery(delete).executeUpdate();
        });

        // Assert
        TENANT_CONTEXT.set(ACME);
        final Optional<RestorableMemo> kept = inTransaction(repository(repository -> repository.findById(id)));
        assertThat(updated).as("the JPQL update reaches no row of another tenant").isZero();
        assertThat(deleted).as("the criteria delete reaches no row of another tenant").isZero();
        assertThat(kept).map(RestorableMemo::getText).contains(MEMO_TEXT);
    }

    @Test
    void shouldRefuseTheNativeQueryWhenTheTenantIsUnboundAfterTheSessionOpened() {

        // Arrange
        final UUID id = deletedMemoOf(ACME);

        // Act / Assert
        try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {

            final RestorableMemoRepository repository = repositoryOn(entityManager);
            TENANT_CONTEXT.clear();
            assertThatThrownBy(() -> repository.findByIdIncludingDeleted(id))
                .hasRootCauseInstanceOf(TenantRequiredException.class);
        }
    }

    @Test
    void shouldRefuseTheNativeQueryInsideSystemWorkWithNoTenantBound() {

        // Arrange
        deletedMemoOf(ACME);
        deletedMemoOf(GLOBEX);
        TENANT_CONTEXT.clear();

        // Act / Assert
        try (SystemWorkScope.Scope _ = SYSTEM_WORK.enter()) {

            assertThatThrownBy(() -> inTransaction(repository(RestorableMemoRepository::findAllDeleted)))
                .hasRootCauseInstanceOf(TenantRequiredException.class);
        }
    }

    private static UUID liveMemoOf(final String tenant) {

        TENANT_CONTEXT.set(tenant);
        final UUID id = UUID.randomUUID();
        inTransaction(repository(repository -> repository.save(new RestorableMemo(id, MEMO_TEXT))));
        return id;
    }

    private static UUID deletedMemoOf(final String tenant) {

        final UUID id = liveMemoOf(tenant);
        inTransaction(repository(repository -> {

            repository.deleteById(id);
            return id;
        }));
        return id;
    }

    private static <T> Function<EntityManager, T> repository(final Function<RestorableMemoRepository, T> work) {

        return entityManager -> work.apply(repositoryOn(entityManager));
    }

    private static RestorableMemoRepository repositoryOn(final EntityManager entityManager) {

        final JpaRepositoryFactory factory = new JpaRepositoryFactory(entityManager);
        factory.setEvaluationContextProvider(
            new ExtensionAwareEvaluationContextProvider(List.of(new TenantQueryExtension(TENANT_CONTEXT))));
        return factory.getRepository(RestorableMemoRepository.class);
    }

    private static <T> T inTransaction(final Function<EntityManager, T> work) {

        return entityManagerFactory.callInTransaction(work);
    }
}
