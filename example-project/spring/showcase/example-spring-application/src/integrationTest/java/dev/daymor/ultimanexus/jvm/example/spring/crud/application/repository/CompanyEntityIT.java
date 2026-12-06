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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyEntity;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyStatus;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable.EntityIdentityTest;

/**
 * Integration test for {@link CompanyEntity} verifying that
 * {@code equals}, {@code hashCode}, and {@code compareTo} behave
 * correctly across JPA persistence boundaries, including proxy
 * handling and identity after flush-and-find cycles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataJpaTest
@Transactional
class CompanyEntityIT implements EntityIdentityTest<UUID, CompanyEntity> {

    /** The test entity manager for persisting test data. */
    @Autowired
    private TestEntityManager entityManager;

    @Override
    public CompanyEntity createEntity() {

        return CompanyEntity.builder().name("Acme").status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity createSecondEntity() {

        return CompanyEntity.builder().name("Globex").status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity persistEntity(final CompanyEntity entity) {

        return entityManager.persistFlushFind(entity);
    }

    @Override
    public CompanyEntity findEntity(final UUID id) {

        return entityManager.find(CompanyEntity.class, id);
    }
}
