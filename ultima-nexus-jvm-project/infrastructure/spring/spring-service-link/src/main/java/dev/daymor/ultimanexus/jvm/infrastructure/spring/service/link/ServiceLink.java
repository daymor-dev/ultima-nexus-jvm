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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.link;

import java.io.Serializable;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.link.LinkAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkGuard;
import dev.daymor.ultimanexus.jvm.application.contract.link.Linkable;
import dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for the link / unlink
 * vocabulary on a join entity, extending
 * {@link InputPortLink} with {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)}
 * at the type level and overrides the {@link Linkable#link} and
 * {@link Linkable#unlink} methods with a writable
 * {@code @Transactional} so the mutating operations run within a
 * read-write transaction. The {@link Linkable#existsLink} method
 * inherits the type-level read-only boundary.
 * </p>
 *
 * <p>
 * Both writes consult the relationship's {@link LinkGuard} beans first, inside
 * that transaction; a generated service supplies them, a hand-written one
 * inherits none.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyTagService implements ServiceLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
 *
 *     private final CompanyTagOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> getOutputPortLink() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public JoinFactory<CompanyEntity, TagEntity, CompanyTagEntity> getJoinFactory() {
 *
 *         return CompanyTagEntity::new;
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        InputPortLink
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> extends InputPortLink<O, T, J, K> {

    @Override
    @Transactional
    default void link(final O owner, final T target) {

        checkLink(new LinkAttempt.Link<>(toKey(owner, target)));
        InputPortLink.super.link(owner, target);
    }

    @Override
    @Transactional
    default void unlink(final K key) {

        checkLink(new LinkAttempt.Unlink<>(key));
        InputPortLink.super.unlink(key);
    }

    /**
     * Returns the guards to consult, in the order they run.
     *
     * @return the guards; empty when the relationship declares none.
     */
    default List<LinkGuard<K>> getLinkGuards() {

        return List.of();
    }

    /**
     * Runs every guard against the attempt; the first to refuse throws.
     *
     * @param attempt the link or unlink about to be performed.
     */
    default void checkLink(final LinkAttempt<K> attempt) {

        for (final LinkGuard<K> guard: getLinkGuards()) {

            guard.check(attempt);
        }
    }
}
