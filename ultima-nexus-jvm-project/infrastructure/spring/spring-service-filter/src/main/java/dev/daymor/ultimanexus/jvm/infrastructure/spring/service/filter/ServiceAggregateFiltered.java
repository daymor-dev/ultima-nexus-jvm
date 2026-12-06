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
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortAggregateFiltered;

/**
 * Spring-managed service interface for filter-aware aggregation,
 * extending {@link InputPortAggregateFiltered} with a read-only
 * {@link Transactional} boundary.
 *
 * <p>
 * Implement this interface in a {@code @Service} bean to obtain
 * automatic read-only transaction demarcation for filter-aware
 * aggregate operations.
 * </p>
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        InputPortAggregateFiltered
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceAggregateFiltered<I extends Comparable<? super I> & Serializable>
    extends InputPortAggregateFiltered<I> {

    // Re-declared so the transaction applies: Spring resolves @Transactional from the method's declaring
    // type and the target class, never from an interface in between, so the annotation on this type
    // alone leaves a method declared by the port running outside any transaction.
    @Override
    @Transactional(readOnly = true)
    default
        List<Map<String, @Nullable Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        return InputPortAggregateFiltered.super.aggregate(aggregate, filter);
    }
}
