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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.link;

import java.io.Serializable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment for the join entity
 * backing a many-to-many link.
 *
 * <p>
 * Extend this interface in the generated join repository to
 * expose the {@link JpaRepository#deleteById(Object)} and
 * {@link JpaRepository#existsById(Object)} operations needed by
 * the unlink / exists-link vocabulary. A new link row is inserted
 * by the {@code {Owner}{Target}OutputPort} through
 * {@code EntityManager.persist} rather than
 * {@link JpaRepository#save(Object)}: the link operation is
 * existence-guarded, so the row is always new, and a plain insert
 * avoids the detached-entity {@code merge} that a {@code @MapsId}
 * join would otherwise cascade onto an optimistic-lock-versioned
 * owner. The repository remains a pure Spring Data type; the
 * {@code dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink}
 * application contract is implemented by the dedicated
 * {@code {Owner}{Target}OutputPort} {@code @Component} class
 * that delegates to this repository — mirroring the regular CRUD
 * chain where the {@code RepositorySave} / {@code RepositoryFindById}
 * fragments are pure Spring Data and a separate
 * {@code {Entity}OutputPort} bridges to the application-layer
 * ports.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyTagRepository extends RepositoryLink<CompanyTagEntity, CompanyTagId> {}
 * }
 *
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        JpaRepository
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryLink<J extends Identifiable<K>, K extends Comparable<? super K> & Serializable>
    extends JpaRepository<J, K> {}
