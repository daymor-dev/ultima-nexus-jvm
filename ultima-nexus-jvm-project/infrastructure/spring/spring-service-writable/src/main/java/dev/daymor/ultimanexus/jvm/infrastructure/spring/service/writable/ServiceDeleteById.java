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
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for deleting an entity by its
 * identifier, extending {@link InputPortDeleteById} with
 * {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at
 * the type level and overrides the {@link #deleteById(Comparable)}
 * method with a writable {@code @Transactional} so that the
 * deletion runs within a read-write transaction.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements ServiceDeleteById<Long, Company> {
 *
 *     @Override
 *     public void deleteModelById(Long id) {
 *
 *         repository.deleteById(id);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortDeleteById
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceDeleteById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortDeleteById<I, M>, ServiceWriteGuarded<I, M>, ServiceDeleteCascade<I> {

    @Override
    @Transactional
    default void deleteById(final I id) {

        InputPortDeleteById.super.deleteById(id);
    }

    @Override
    @Transactional
    default void deleteById(final I id, final Predicate<VersionSnapshot> precondition) {

        checkWrite(new WriteAttempt.Delete<>(id));
        cascadeDelete(id, () -> InputPortDeleteById.super.deleteById(id, precondition));
    }
}
