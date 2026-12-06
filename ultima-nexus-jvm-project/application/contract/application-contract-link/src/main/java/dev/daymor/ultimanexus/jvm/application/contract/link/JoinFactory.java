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

package dev.daymor.ultimanexus.jvm.application.contract.link;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Strategy for materialising a join entity {@code J} from an
 * owner {@code O} and a target {@code T}.
 *
 * <p>
 * {@code JoinFactory} lets the {@link Linkable} default
 * implementations construct the join entity without compile-time
 * knowledge of the join type's constructor. Adapters and
 * services bind a concrete factory once at construction time
 * (typically as a method reference on the generated join entity:
 * {@code CompanyTagEntity::new}).
 * </p>
 *
 * {@snippet :
 *
 * JoinFactory<CompanyEntity, TagEntity, CompanyTagEntity> factory = CompanyTagEntity::new;
 *
 * CompanyTagEntity entity = factory.create(owner, target);
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type produced by this factory.
 * @author     Malcolm Rozé
 * @see        Linkable
 * @since      0.9.0
 */
@FunctionalInterface
public interface JoinFactory<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<?>> {

    /**
     * Creates a fresh join entity binding the given owner and
     * target.
     *
     * @param  owner  The owner entity; never {@code null}.
     * @param  target The target entity; never {@code null}.
     * @return        A new join entity; never {@code null}.
     */
    J create(O owner, T target);
}
