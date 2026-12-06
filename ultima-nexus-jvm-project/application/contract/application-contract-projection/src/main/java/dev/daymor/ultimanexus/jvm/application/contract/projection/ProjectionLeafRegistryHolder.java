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

package dev.daymor.ultimanexus.jvm.application.contract.projection;

import java.util.Objects;

/**
 * Pairs a {@link ProjectionLeafRegistry} with the entity class it
 * applies to, so {@link ProjectionLeafRegistries} can build the
 * lookup map by collecting every holder bean Spring discovers
 * at startup.
 *
 * <p>
 * Generated code emits one holder bean per {@code @Queryable}
 * entity, supplying the entity class literal and the per-entity
 * {@code INSTANCE} constant from the generated
 * {@code {Entity}ProjectionLeafRegistry} class. Hand-written
 * controllers can inject {@link ProjectionLeafRegistries} and
 * look up the registry by entity class without knowing which
 * generated class provided it.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * public ProjectionLeafRegistryHolder<CompanyEntity> companyProjectionLeafRegistryHolder() {
 *
 *     return new ProjectionLeafRegistryHolder<>(CompanyEntity.class, CompanyProjectionLeafRegistry.INSTANCE);
 * }
 * }
 *
 * @param  entityClass the JPA entity class this holder maps the
 *                     registry to.
 * @param  registry    the per-entity projection-leaf registry.
 * @param  <E>         the entity type.
 * @author             Malcolm Rozé
 * @see                ProjectionLeafRegistries
 * @since              0.9.0
 */
public record ProjectionLeafRegistryHolder<E>(Class<E> entityClass, ProjectionLeafRegistry registry) {

    /**
     * Canonical constructor performing null validation.
     */
    public ProjectionLeafRegistryHolder {

        Objects.requireNonNull(entityClass, "entityClass");
        Objects.requireNonNull(registry, "registry");
    }
}
