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

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for saving an entity, extending
 * {@link InputPortSave} with {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at
 * the type level and overrides the {@link #save(Identifiable)} method
 * with a writable {@code @Transactional} so that the save operation
 * runs within a read-write transaction.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements ServiceSave<Long, Company> {
 *
 *     @Override
 *     public Company saveModel(Company model) {
 *
 *         return repository.save(model);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortSave
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceSave<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortSave<I, M>, ServiceWriteGuarded<I, M>, ServiceWritePreparation<I, M> {

    @Override
    @Transactional
    default M save(final M model) {

        return InputPortSave.super.save(model);
    }

    @Override
    @Transactional
    default VersionedResult<M> saveVersioned(final M model) {

        final M prepared = prepareCreate(model);

        checkWrite(new WriteAttempt.Create<>(prepared));
        return InputPortSave.super.saveVersioned(prepared);
    }
}
