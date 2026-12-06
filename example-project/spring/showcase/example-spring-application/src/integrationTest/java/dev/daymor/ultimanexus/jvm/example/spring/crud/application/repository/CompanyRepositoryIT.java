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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application.repository;

import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyEntity;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyRepository;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable.RepositoryExistsByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable.RepositoryFindByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.writable.RepositoryDeleteByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.writable.RepositorySaveTest;

/**
 * Integration test for {@link CompanyRepository} verifying Spring
 * Data JPA find-by-ID, exists-by-ID, save, and delete-by-ID
 * operations against a real database using {@link DataJpaTest}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataJpaTest
@Transactional
class CompanyRepositoryIT
    implements RepositoryFindByIdTest<UUID, CompanyEntity>, RepositoryExistsByIdTest<UUID, CompanyEntity>,
    RepositorySaveTest<UUID, CompanyEntity>, RepositoryDeleteByIdTest<UUID, CompanyEntity> {

    /** Default company name for test entities. */
    private static final String COMPANY_NAME = "Acme";

    /** The repository under test. */
    @Autowired
    private CompanyRepository repository;

    /** The test entity manager for persisting test data. */
    @Autowired
    private TestEntityManager testEntityManager;

    /** The JPA entity manager for flush and find operations. */
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public RepositoryFindById<UUID, CompanyEntity> getRepositoryFindById() {

        return repository;
    }

    @Override
    public RepositoryExistsById<UUID, CompanyEntity> getRepositoryExistsById() {

        return repository;
    }

    @Override
    public RepositorySave<UUID, CompanyEntity> getRepositorySave() {

        return repository;
    }

    @Override
    public RepositoryDeleteById<UUID, CompanyEntity> getRepositoryDeleteById() {

        return repository;
    }

    @Override
    public CompanyEntity createEntity() {

        return CompanyEntity.builder().name(COMPANY_NAME).status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity createEntityWithoutId() {

        return CompanyEntity.builder().name(COMPANY_NAME).status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity persistEntity(final CompanyEntity entity) {

        return testEntityManager.persistFlushFind(entity);
    }

    @Override
    public UUID getNonExistentId() {

        return UUID.fromString("00000000-0000-0000-0000-000000000000");
    }

    @Override
    public EntityManager getEntityManager() {

        return entityManager;
    }

    @Override
    public Class<CompanyEntity> getEntityClass() {

        return CompanyEntity.class;
    }
}
