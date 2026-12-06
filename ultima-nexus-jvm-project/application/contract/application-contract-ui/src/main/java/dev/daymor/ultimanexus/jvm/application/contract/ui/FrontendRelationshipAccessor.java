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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

/**
 * The neutral seam a generated frontend uses to attach and detach an entity's
 * linkable relationships — the manageable {@code link}/{@code unlink}
 * sub-resources a row exposes, and linking or unlinking a related entity by id.
 *
 * <p>
 * A view renders, per row, one control per linkable relationship — an input for
 * the related entity's id plus a link and an unlink action — exactly as the REST
 * surface exposes each relationship as a {@code PUT}/{@code DELETE}
 * {@code /{id}/<relation>/{targetId}} sub-resource. Keeping the seam here lets the
 * reusable list view drive links without naming a rendering backend or a
 * data-access type: a generated {@code {Entity}FrontendRelationshipAccessor}
 * implements it over the generated typed client, mapping each relation onto the
 * client's {@code link<Relation>} / {@code unlink<Relation>} methods.
 * </p>
 *
 * {@snippet :
 *
 * for (String relation: relationshipAccessor.linkableRelations()) {
 *
 *     // render an input + link/unlink controls for the relation
 * }
 * }
 *
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendRelationshipAccessor<I> {

    /**
     * Returns the names of the relationships that can be linked and unlinked from
     * a row, in declaration order.
     *
     * @return the linkable relation names, empty when the entity declares none
     */
    List<String> linkableRelations();

    /**
     * Links the related entity with the given id into the named relationship of the
     * owning entity.
     *
     * @param ownerId  the owning entity identifier
     * @param relation the relationship name
     * @param targetId the related entity identifier, in its submitted string form
     */
    void link(I ownerId, String relation, String targetId);

    /**
     * Unlinks the related entity with the given id from the named relationship of
     * the owning entity.
     *
     * @param ownerId  the owning entity identifier
     * @param relation the relationship name
     * @param targetId the related entity identifier, in its submitted string form
     */
    void unlink(I ownerId, String relation, String targetId);
}
