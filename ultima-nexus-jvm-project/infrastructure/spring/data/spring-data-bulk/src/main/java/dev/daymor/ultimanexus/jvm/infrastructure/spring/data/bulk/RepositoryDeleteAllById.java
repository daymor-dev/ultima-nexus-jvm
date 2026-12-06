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
import java.util.List;

import org.springframework.data.repository.NoRepositoryBean;

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryDeleteById;

/**
 * Spring Data repository fragment backing the body-driven
 * bulk delete-by-IDs batch primitive.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #deleteAllById(List)}. It composes on top of the
 * single-row {@link RepositoryDeleteById} fragment and removes each
 * identified row in turn — going through {@code deleteById} keeps
 * cascade, orphan removal, and {@code @Pre*}/{@code @Post*}
 * callbacks running, and Hibernate coalesces the deletes into a
 * single JDBC batch inside the service-layer transaction when
 * batching is enabled.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryDeleteAllById<UUID, CompanyEntity> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortDeleteAllById
 * @see        RepositoryDeleteById
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryDeleteAllById<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryDeleteById<I, E>, OutputPortDeleteAllById<I> {

    @Override
    default void deleteAllById(final List<I> ids) {

        for (final I id: ids) {

            deleteById(id);
        }
    }
}
