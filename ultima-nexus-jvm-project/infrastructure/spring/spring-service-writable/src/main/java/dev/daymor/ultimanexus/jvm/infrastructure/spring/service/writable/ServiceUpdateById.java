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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for fully updating an entity by
 * its identifier, extending {@link InputPortUpdateById} with
 * {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at
 * the type level and overrides the
 * {@link #updateById(Comparable, Identifiable)} method with a
 * writable {@code @Transactional} so that the update runs within a
 * read-write transaction.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class MyService implements ServiceUpdateById<Long, Item> {
 *
 *     @Override
 *     public Item updateModelById(Long id, Item model) {
 *
 *         return repository.save(model);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortUpdateById
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceUpdateById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortUpdateById<I, M>, ServiceWriteGuarded<I, M>, ServiceWritePreparation<I, M> {

    @Override
    @Transactional
    default M updateById(final I id, final M model) {

        return InputPortUpdateById.super.updateById(id, model);
    }

    @Override
    @Transactional
    default M updateById(final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        return InputPortUpdateById.super.updateById(id, model, precondition);
    }

    @Override
    @Transactional
    default VersionedResult<M> updateByIdVersioned(
        final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        final M prepared = prepareUpdate(id, model);

        checkWrite(new WriteAttempt.Update<>(prepared));
        return InputPortUpdateById.super.updateByIdVersioned(id, prepared, precondition);
    }
}
