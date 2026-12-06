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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.bulk;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.repository.NoRepositoryBean;

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

/**
 * Spring Data repository fragment backing the body-driven
 * bulk-create batch primitive.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #saveAll(List)}. It composes on top of the single-row
 * {@link RepositorySave} fragment and persists each item in turn;
 * because the service layer runs the whole batch inside one
 * transaction, Hibernate flushes the inserts as a single JDBC
 * batch when the persistence unit has batching enabled (the
 * framework's JPA-batching defaults set
 * {@code hibernate.jdbc.batch_size} and {@code order_inserts}).
 * The per-item failure isolation and transaction-strategy
 * choreography live in the service layer; this fragment is the
 * all-or-nothing batch call.
 * </p>
 *
 * <p>
 * Reusing {@link RepositorySave} rather than Spring Data's
 * {@code ListCrudRepository} keeps the fragment composable with
 * the rest of the framework's single-method repository
 * interfaces — a generated repository that extends both
 * {@code RepositorySave} and {@code RepositorySaveAll} inherits a
 * single, unambiguous {@code save} method.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositorySaveAll<UUID, CompanyEntity> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortSaveAll
 * @see        RepositorySave
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositorySaveAll<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositorySave<I, E>, OutputPortSaveAll<E> {

    @Override
    default List<E> saveAll(final List<? extends E> items) {

        final List<E> saved = new ArrayList<>(items.size());

        for (final E item: items) {

            saved.add(save(item));
        }
        return saved;
    }
}
