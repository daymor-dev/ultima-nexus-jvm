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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter;

import java.io.Serializable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortCountFiltered;

/**
 * Spring-managed service interface for counting entities matching
 * a structured filter, extending {@link InputPortCountFiltered}
 * with a read-only {@link Transactional} boundary.
 *
 * <p>
 * Implement this interface in a {@code @Service} bean to obtain
 * automatic read-only transaction demarcation for filter-aware
 * count operations.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements ServiceCountFiltered<UUID> {
 *
 *     @Override
 *     public OutputPortCountFiltered<UUID> getOutputPortCountFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        InputPortCountFiltered
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceCountFiltered<I extends Comparable<? super I> & Serializable>
    extends InputPortCountFiltered<I> {

    // Re-declared so the transaction applies: Spring resolves @Transactional from the method's declaring
    // type and the target class, never from an interface in between, so the annotation on this type
    // alone leaves a method declared by the port running outside any transaction.
    @Override
    @Transactional(readOnly = true)
    default long count(final FilterRequest filter) {

        return InputPortCountFiltered.super.count(filter);
    }

    @Override
    @Transactional(readOnly = true)
    default long count() {

        return InputPortCountFiltered.super.count();
    }
}
