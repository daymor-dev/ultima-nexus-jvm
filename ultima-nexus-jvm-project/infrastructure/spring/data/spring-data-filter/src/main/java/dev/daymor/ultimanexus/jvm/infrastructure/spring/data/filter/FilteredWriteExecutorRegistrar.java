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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.Objects;

import jakarta.persistence.EntityManagerFactory;

/**
 * Publishes an application context's {@link EntityManagerFactory} to
 * {@link FilteredWriteExecutorHolder}, the static bridge the
 * predicate-driven bulk-write repository fragments resolve their
 * entity manager through.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use constructor
 * injection, so the fragments cannot hold a factory of their own and
 * reach it through a static bridge instead. Something must put it
 * there: this is that bean. Keeping the registration in its own type
 * lets the bridge stay a pure static registry rather than a class that
 * is instantiated only for the side effect of its constructor.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * @ConditionalOnBean(EntityManagerFactory.class)
 * public FilteredWriteExecutorRegistrar filteredWriteExecutorRegistrar(final EntityManagerFactory factory) {
 *
 *     return new FilteredWriteExecutorRegistrar(factory);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FilteredWriteExecutorHolder
 * @since  0.9.0
 */
public final class FilteredWriteExecutorRegistrar {

    /**
     * Registers the given factory with the bridge.
     *
     * @param entityManagerFactory The factory owning a persistence
     *                             context the filtered writes may
     *                             participate in.
     */
    public FilteredWriteExecutorRegistrar(final EntityManagerFactory entityManagerFactory) {

        FilteredWriteExecutorHolder.register(Objects.requireNonNull(entityManagerFactory, "entityManagerFactory"));
    }
}
