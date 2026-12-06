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

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

/**
 * Spring Data repository fragment backing the body-driven
 * bulk full-replacement-update batch primitive.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #updateAll(List)}. It composes on top of the single-row
 * {@link RepositorySave} fragment and merges each item in turn —
 * each carries its identifier, so a {@code merge} (not a
 * {@code persist}) is issued per row, batched by Hibernate inside
 * the service-layer transaction when JDBC batching is enabled.
 * Items whose identifier is {@code null} are the service layer's
 * responsibility to reject before this fragment is reached; this
 * is the all-or-nothing batch call.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryUpdateAll<UUID, CompanyEntity> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateAll
 * @see        RepositorySave
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryUpdateAll<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositorySave<I, E>, OutputPortUpdateAll<I, E> {

    @Override
    default List<E> updateAll(final List<? extends E> items) {

        final List<E> updated = new ArrayList<>(items.size());

        for (final E item: items) {

            updated.add(save(item));
        }
        return updated;
    }
}
