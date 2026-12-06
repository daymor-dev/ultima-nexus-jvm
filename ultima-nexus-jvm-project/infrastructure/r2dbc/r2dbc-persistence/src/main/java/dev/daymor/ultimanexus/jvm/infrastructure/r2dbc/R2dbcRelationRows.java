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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.ChildLinks;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalLinks;

/**
 * Rewrites the collection relationships Spring Data R2DBC does not map: a many-to-many join table and a one-to-many
 * collection stored by the child's foreign key.
 *
 * <p>
 * Spring Data R2DBC maps no association, so a membership the caller supplied (a created or replaced owner, or a
 * patched {@code patchable} collection) is written here, by the generated adapter, as one more step of the write's
 * own reactive chain; the statements join the transaction of the subscription. The supplied collection is the owner's
 * whole desired set of ids: a many-to-many's links are deleted and inserted again, a one-to-many's other children are
 * detached and the given ones attached. Callers pass only ids the caller may reach: the adapter refuses a member
 * outside the caller's tenant before calling.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcRelationRows rows = new R2dbcRelationRows(template.getDatabaseClient());
 *
 * Mono<Void> written = rows.replaceLinks(new RelationalLinks("track_tag", "track_id", "tag_id"), trackId, tagIds);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalLinks
 * @see    ChildLinks
 * @since  0.9.0
 */
public final class R2dbcRelationRows {

    /** The client the statements run through. */
    private final DatabaseClient client;

    /**
     * Creates the writer over the template's client.
     *
     * @param databaseClient the client the statements run through.
     */
    public R2dbcRelationRows(final DatabaseClient databaseClient) {

        this.client = Objects.requireNonNull(databaseClient, "databaseClient");
    }

    /**
     * Replaces the owner's whole membership of a join table.
     *
     * @param  links     the join table.
     * @param  ownerId   the owning row's id.
     * @param  targetIds the ids of the related rows the owner must be linked to; empty clears the membership.
     * @return           completes when the membership is rewritten.
     */
    public Mono<Void> replaceLinks(final RelationalLinks links, final Object ownerId, final Collection<?> targetIds) {

        final Set<Object> distinct = new LinkedHashSet<>(targetIds);
        final Mono<Void> cleared = client.sql(links.deleteSql()).bind(RelationalLinks.OWNER_PARAM, ownerId).then();
        final Flux<Void> inserted = Flux.fromIterable(distinct)
            .concatMap(target -> client.sql(links.insertSql())
                .bind(RelationalLinks.OWNER_PARAM, ownerId)
                .bind(RelationalLinks.TARGET_PARAM, target)
                .then());
        return cleared.thenMany(inserted).then();
    }

    /**
     * Makes the given rows the whole set of the owner's children.
     *
     * @param  children the child table.
     * @param  ownerId  the owning row's id.
     * @param  childIds the ids of the children the owner must have; empty detaches every child.
     * @return          completes when the children are re-parented.
     */
    public Mono<Void> replaceChildren(final ChildLinks children, final Object ownerId, final Collection<?> childIds) {

        final Set<Object> distinct = new LinkedHashSet<>(childIds);

        if (distinct.isEmpty()) {

            return client.sql(children.detachAllSql()).bind(ChildLinks.OWNER_PARAM, ownerId).then();
        }
        final List<Object> ids = List.copyOf(distinct);
        final Mono<Void> detached = client.sql(children.detachOthersSql())
            .bind(ChildLinks.OWNER_PARAM, ownerId)
            .bind(ChildLinks.TARGETS_PARAM, ids)
            .then();
        final Mono<Void> attached = client.sql(children.attachSql())
            .bind(ChildLinks.OWNER_PARAM, ownerId)
            .bind(ChildLinks.TARGETS_PARAM, ids)
            .then();
        return detached.then(attached);
    }
}
