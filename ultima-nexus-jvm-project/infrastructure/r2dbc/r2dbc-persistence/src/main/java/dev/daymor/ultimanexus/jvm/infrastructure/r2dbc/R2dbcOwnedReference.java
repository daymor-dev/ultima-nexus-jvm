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

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * Refuses a write whose to-one reference points at a row of an owned entity the
 * caller may not read.
 *
 * <p>
 * A write names the row it references by identifier alone, so nothing in the
 * request proves the caller may see that row. The row is looked up by its
 * identifier inside the caller's read scope of the referenced entity, with the same
 * predicate that narrows every read of it: a row private to another subject is
 * refused exactly as one that does not exist, with a {@link NotFoundException}.
 * Nothing here opens a transaction: the returned publisher joins the one of the
 * subscription it is composed into.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> checked = playlistReference.require(scopes.scopeFor(playlistPolicy), follow.playlistId());
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOwnershipResolver
 * @since  0.9.0
 */
public final class R2dbcOwnedReference {

    /** The scope argument's name. */
    private static final String SCOPE_ARG = "scope";

    /** The identifier column every generated entity declares. */
    private static final String ID_COLUMN = "id";

    /** The template the lookup runs on. */
    private final R2dbcEntityOperations template;

    /** Renders the referenced entity's ownership predicate. */
    private final R2dbcOwnershipResolver ownership;

    /** The referenced entity's simple name, which keys its policy and names a refusal. */
    private final String targetName;

    /** The referenced entity's class. */
    private final Class<?> targetType;

    /** The column holding the referenced row's owner. */
    private final String ownerColumn;

    /** The column holding the referenced row's published flag, empty when it has none. */
    private final String publishedColumn;

    /**
     * Creates the check for one reference.
     *
     * @param entityTemplate    the entity template of the surrounding transaction.
     * @param ownershipResolver renders the referenced entity's ownership predicate.
     * @param name              the referenced entity's simple name.
     * @param type              the referenced entity's class.
     * @param owner             the column holding the referenced row's owner.
     * @param published         the column holding its published flag, empty when it has none.
     */
    public R2dbcOwnedReference(
        final R2dbcEntityOperations entityTemplate, final R2dbcOwnershipResolver ownershipResolver, final String name,
        final Class<?> type, final String owner, final String published) {

        this.template = Objects.requireNonNull(entityTemplate, "entityTemplate");
        this.ownership = Objects.requireNonNull(ownershipResolver, "ownershipResolver");
        this.targetName = Objects.requireNonNull(name, "name");
        this.targetType = Objects.requireNonNull(type, "type");
        this.ownerColumn = Objects.requireNonNull(owner, "owner");
        this.publishedColumn = Objects.requireNonNull(published, "published");
    }

    /**
     * Completes empty when the referenced row is readable, and fails with a
     * not-found when it is not.
     *
     * @param  scope the caller's scope on the referenced entity, resolved when
     *               subscribed.
     * @param  id    the identifier the write names, {@code null} for no reference.
     * @return       a publisher completing when the reference may be stored.
     */
    public Mono<Void> require(final Mono<OwnershipScope> scope, final @Nullable Object id) {

        Objects.requireNonNull(scope, SCOPE_ARG);

        return check(scope, id);
    }

    /**
     * Completes empty when the referenced row may be changed by the caller, and fails with a not-found when it
     * may not.
     *
     * <p>
     * The row must be one the caller may <em>change</em>, not merely read. A write that stores a read grant is
     * such a write: it opens the referenced row to someone else, so a grantee, or a reader of a published row,
     * must not be able to issue one, and is answered as for a row that does not exist.
     * </p>
     *
     * @param  scope the caller's scope on the referenced entity, resolved when subscribed.
     * @param  id    the identifier the write names, {@code null} for no reference.
     * @return       a publisher completing when the reference may be stored.
     */
    public Mono<Void> requireOwned(final Mono<OwnershipScope> scope, final @Nullable Object id) {

        Objects.requireNonNull(scope, SCOPE_ARG);

        return check(scope.map(OwnershipScope::writable), id);
    }

    private Mono<Void> check(final Mono<OwnershipScope> scope, final @Nullable Object id) {

        if (id == null) {

            return Mono.empty();
        }

        return scope.flatMap(readable -> template.exists(Query.query(inScope(id, readable)), targetType))
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new NotFoundException(targetName, id)))
            .then();
    }

    private Criteria inScope(final Object id, final OwnershipScope scope) {

        return Criteria.where(ID_COLUMN).is(id).and(ownership.scoped(targetName, ownerColumn, publishedColumn, scope));
    }
}
