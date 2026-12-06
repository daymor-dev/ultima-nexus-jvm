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

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

/**
 * Spring Data repository fragment backing the body-driven
 * bulk partial-update batch primitive.
 *
 * <p>
 * The service layer loads each target row, applies its patch
 * document via the entity's {@code PatchApplier}, collects the
 * mutated managed entities, and hands the list here; this fragment
 * composes on top of the single-row {@link RepositorySave}
 * fragment and merges each entity in turn so the pending changes
 * flush in a single batch inside the service-layer transaction
 * when JDBC batching is enabled. This is the all-or-nothing batch
 * call.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryPatchAll<UUID, CompanyEntity> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortPatchAll
 * @see        RepositorySave
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryPatchAll<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositorySave<I, E>, OutputPortPatchAll<I, E> {

    @Override
    default List<E> patchAll(final List<? extends E> patchedEntities) {

        final List<E> saved = new ArrayList<>(patchedEntities.size());

        for (final E patchedEntity: patchedEntities) {

            saved.add(save(patchedEntity));
        }
        return saved;
    }
}
