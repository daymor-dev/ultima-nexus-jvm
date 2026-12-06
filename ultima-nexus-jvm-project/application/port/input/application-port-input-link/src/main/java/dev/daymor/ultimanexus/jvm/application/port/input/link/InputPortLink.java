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

package dev.daymor.ultimanexus.jvm.application.port.input.link;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.link.JoinFactory;
import dev.daymor.ultimanexus.jvm.application.contract.link.Linkable;
import dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for the link / unlink vocabulary on a
 * join entity.
 *
 * <p>
 * {@code InputPortLink} provides a default implementation of the
 * {@link Linkable} contract that delegates to an
 * {@link OutputPortLink} after materialising the join entity via
 * a {@link JoinFactory}. The link operation is idempotent: it
 * tests {@link dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink#existsLinkById(Comparable)}
 * before
 * persisting, so a duplicate call is a no-op.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyTagService implements InputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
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
 * @see        Linkable
 * @see        OutputPortLink
 * @since      0.9.0
 */
public interface InputPortLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> extends Linkable<O, T, K> {

    /**
     * Returns the output port used to persist or remove links.
     *
     * @return The output port; never {@code null}.
     */
    OutputPortLink<O, T, J, K> getOutputPortLink();

    /**
     * Returns the factory used to materialise join entities from
     * an owner / target pair.
     *
     * @return The join factory; never {@code null}.
     */
    JoinFactory<O, T, J> getJoinFactory();

    /**
     * Returns the composite key for the given owner / target
     * pair. Default implementation derives the key from the
     * supplied join entity, by constructing it via the
     * {@link JoinFactory} and reading
     * {@link Identifiable#getId()}. Override when a cheaper path
     * is available.
     *
     * @param  owner  The owner entity; never {@code null}.
     * @param  target The target entity; never {@code null}.
     * @return        The composite key; never {@code null}.
     */
    default K toKey(final O owner, final T target) {

        final K key = getJoinFactory().create(owner, target).getId();

        if (key == null) {

            throw new IllegalStateException(
                "JoinFactory produced a join entity with a null id for owner " + owner + " and target " + target);
        }
        return key;
    }

    @Override
    default void link(final O owner, final T target) {

        final OutputPortLink<O, T, J, K> port = getOutputPortLink();
        final K key = toKey(owner, target);

        if (!port.existsLinkById(key)) {

            port.saveLink(getJoinFactory().create(owner, target));
        }
    }

    @Override
    default void unlink(final K key) {

        getOutputPortLink().deleteLinkById(key);
    }

    @Override
    default boolean existsLink(final K key) {

        return getOutputPortLink().existsLinkById(key);
    }
}
