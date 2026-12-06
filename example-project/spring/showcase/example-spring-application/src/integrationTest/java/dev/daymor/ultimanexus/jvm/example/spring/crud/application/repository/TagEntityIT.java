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

import dev.daymor.ultimanexus.jvm.example.spring.crud.application.TagEntity;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable.EntityIdentityTest;

/**
 * Integration test for {@link TagEntity} verifying that
 * {@code equals}, {@code hashCode}, and {@code compareTo} behave
 * correctly across JPA persistence boundaries, including proxy
 * handling and identity after flush-and-find cycles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataJpaTest
@Transactional
class TagEntityIT implements EntityIdentityTest<UUID, TagEntity> {

    /** The test entity manager for persisting test data. */
    @Autowired
    private TestEntityManager entityManager;

    @Override
    public TagEntity createEntity() {

        return TagEntity.builder().label("priority").build();
    }

    @Override
    public TagEntity createSecondEntity() {

        return TagEntity.builder().label("urgent").build();
    }

    @Override
    public TagEntity persistEntity(final TagEntity entity) {

        return entityManager.persistFlushFind(entity);
    }

    @Override
    public TagEntity findEntity(final UUID id) {

        return entityManager.find(TagEntity.class, id);
    }
}
