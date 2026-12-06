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

import java.util.Collections;
import java.util.Objects;
import java.util.Set;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.ConversionService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PersistentPropertyAccessor;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalFieldSelection;

/**
 * Writes an entity over its stored row only while that row matches a
 * condition, in one statement — the compare-and-set a generated reactive R2DBC
 * output adapter offers.
 *
 * <p>
 * The write is a single {@code UPDATE … WHERE id = ? AND <condition>}, and the
 * number of rows it changed is the answer: one means the row matched and now
 * holds the entity, none means it did not. Deciding in the statement, rather
 * than reading the row and checking it first, is what makes two concurrent
 * callers safe — the database serialises the two updates on the row, and the
 * second one's condition no longer holds.
 * </p>
 *
 * <p>
 * Every writable column is set, as a full replacement through
 * {@code R2dbcEntityOperations.update(entity)} would set it: the identifier and
 * insert-only columns are left alone, and each value goes through the mapping
 * the entity's own properties declare. For an entity with a version property the
 * stored version must also equal the entity's, and the entity is written with
 * the next version, as an optimistic-locking update does — so a replacement
 * built from a stale read never matches, and the version never moves backwards.
 * </p>
 *
 * <p>
 * Spring Data's entity callbacks do not run for this write, because it is a
 * statement rather than an entity save; values the server owns belong in the
 * model before it reaches here.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcConditionalWriter<TokenEntity> writer = new R2dbcConditionalWriter<>(template, TokenEntity.class);
 *
 * Mono<TokenEntity> spent
 *     = writer.updateIf(token.toBuilder().consumedAt(now).build(), Criteria.where("consumedAt").isNull());
 * }
 *
 * @param  <E> the mapped entity type.
 * @author     Malcolm Rozé
 * @see        R2dbcQueryExecutor
 * @since      0.9.0
 */
public final class R2dbcConditionalWriter<E> {

    /** The template the statement runs through. */
    private final R2dbcEntityOperations template;

    /** The mapped entity type. */
    private final Class<E> entityType;

    /** The criteria every written row must also satisfy, such as the soft-delete restriction; empty for none. */
    private final Criteria standing;

    /**
     * Creates a writer for one mapped entity type.
     *
     * @param entityTemplate the shared template.
     * @param entityClass    the mapped entity type.
     */
    public R2dbcConditionalWriter(final R2dbcEntityOperations entityTemplate, final Class<E> entityClass) {

        this(entityTemplate, entityClass, Criteria.empty());
    }

    /**
     * Creates a writer that only ever writes rows satisfying a standing criteria.
     *
     * <p>
     * The criteria sits in the same {@code UPDATE} as the id, the version and the caller's condition, so a row the
     * restriction hides — a soft-deleted one — is neither written nor reported as written: it completes empty,
     * the answer an absent id gives.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcConditionalWriter<NoteEntity> writer
     *     = new R2dbcConditionalWriter<>(template, NoteEntity.class, R2dbcSoftDelete.visible());
     * }
     *
     * @param entityTemplate the shared template.
     * @param entityClass    the mapped entity type.
     * @param standingFilter the criteria every written row must also satisfy.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The R2dbcEntityOperations is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public R2dbcConditionalWriter(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Criteria standingFilter) {

        R2dbcTenancy.requireConfined(entityTemplate, entityClass);
        this.template = entityTemplate;
        this.entityType = entityClass;
        this.standing = standingFilter;
    }

    /**
     * Writes the entity over its stored row while the row matches the
     * condition.
     *
     * {@snippet :
     *
     * Mono<JobEntity> claimed
     *     = writer.updateIf(job.toBuilder().state("RUNNING").build(), Criteria.where("state").is("PENDING"));
     * }
     *
     * @param  entity    the replacement, carrying the identifier of the row
     *                   it replaces.
     * @param  condition what the stored row must still match; an empty
     *                   criteria only requires the row to exist.
     * @return           the written entity (with its next version, when
     *                   versioned), or empty when no row matched.
     */
    public Mono<E> updateIf(final E entity, final Criteria condition) {

        return write(entity, null, condition, false);
    }

    /**
     * Writes only the named properties of the entity over its stored row while the row matches the condition.
     *
     * <p>
     * One {@code UPDATE … SET <named columns> WHERE id = ? AND <condition>}: a column that is not named is not
     * part of the statement, so a concurrent change to it survives, where {@link #updateIf} would write back
     * the value the caller read. The id, the version, a column the store only inserts and a property that is
     * not a plain column (a collection or a nested entity) cannot be named. For an entity with a version
     * property the stored version must also equal the entity's (when it carries one) and the statement sets the
     * next version, exactly as {@link #updateIf} does. The row is read back once the statement matched, so the
     * result is the row as stored, other columns included.
     * </p>
     *
     * {@snippet :
     *
     * Mono<TokenEntity> revoked
     *     = writer.updateFieldsIf(token.toBuilder().revokedAt(now).build(), Set.of("revokedAt"), unrevoked);
     * }
     *
     * @param  entity    carries the identifier of the row and the new values of the named properties.
     * @param  fields    the names of the mapped properties to write; never empty.
     * @param  condition what the stored row must still match; an empty criteria only requires the row to
     *                   exist.
     * @return           the row as stored after the write, or empty when no row matched; fails with an
     *                   {@link IllegalArgumentException} when a name cannot be written this way.
     */
    public Mono<E> updateFieldsIf(final E entity, final Set<String> fields, final Criteria condition) {

        return Mono.defer(() -> write(entity, RelationalFieldSelection.of(mappedEntity(), fields), condition, true));
    }

    /**
     * Writes the entity over its stored row only while that row lies within a scope, in the one
     * {@code UPDATE} that writes it.
     *
     * <p>
     * The write a by-id update of an owned entity makes: checking the row is in scope and then writing it by
     * id would let the row change owner in between, so the scope sits in the writing statement and the
     * database decides both together. A row outside the scope, or absent, completes empty. An entity with a
     * version property is still written under optimistic locking; when that write matches nothing, one
     * read within the same scope tells a stale version — reported as Spring Data reports it, with an
     * {@link OptimisticLockingFailureException} — from a row out of reach, which completes empty. An entity
     * that carries no version is a replacement the caller did not read first: it is written over the version
     * the row holds, as a last-writer-wins update.
     * </p>
     *
     * {@snippet :
     *
     * Mono<NoteEntity> written = writer.updateWithin(note, ownership.scoped("Note", "owner", scope.writable()));
     * }
     *
     * @param  entity the entity to write, carrying its id and, when versioned, the version it was read at.
     * @param  scope  the criteria selecting the rows the caller may change.
     * @return        the written entity, empty when no row in scope has its id.
     */
    public Mono<E> updateWithin(final E entity, final Criteria scope) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final RelationalPersistentProperty versionProperty = mapped.getVersionProperty();

        if (versionProperty == null) {

            return updateIf(entity, scope);
        }
        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();
        final Criteria inScope = RelationalConjunction.conjoin(
            RelationalConjunction.conjoin(Criteria.where(mapped.getRequiredIdProperty().getName()).is(id), scope),
            standing);
        final PersistentPropertyAccessor<E> accessor = mapped.getPropertyAccessor(entity);
        final Mono<E> versioned;

        if (accessor.getProperty(versionProperty) == null) {

            versioned = template.select(entityType)
                .matching(Query.query(inScope))
                .one()
                .doOnNext(stored -> accessor.setProperty(versionProperty,
                    mapped.getPropertyAccessor(stored).getProperty(versionProperty)))
                .map(stored -> accessor.getBean());
        } else {

            versioned = Mono.just(entity);
        }

        return versioned.flatMap(current -> updateIf(current, scope))
            .switchIfEmpty(Mono.defer(() -> template.exists(Query.query(inScope), entityType)
                .filter(Boolean::booleanValue)
                .flatMap(stale -> Mono.error(() -> new OptimisticLockingFailureException("Failed to update versioned "
                    + entityType.getSimpleName()
                    + " with id '"
                    + id
                    + "': it was updated or deleted concurrently")))));
    }

    private Mono<E> write(
        final E entity, final @Nullable Set<RelationalPersistentProperty> selection, final Criteria condition,
        final boolean readBack) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final RelationalPersistentProperty idProperty = mapped.getRequiredIdProperty();
        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();
        final Criteria byId = Criteria.where(idProperty.getName()).is(id);
        final RelationalPersistentProperty versionProperty = mapped.getVersionProperty();
        final Criteria confined = RelationalConjunction.conjoin(condition, standing);

        if (versionProperty == null) {

            return write(mapped, entity, selection, RelationalConjunction.conjoin(byId, confined),
                readBack(readBack, byId));
        }
        final PersistentPropertyAccessor<E> accessor = mapped.getPropertyAccessor(entity);
        final @Nullable Object currentVersion = accessor.getProperty(versionProperty);
        final Criteria sameVersion = sameVersion(byId, versionProperty, currentVersion);
        accessor.setProperty(versionProperty, nextVersion(versionProperty, currentVersion));

        return write(mapped, accessor.getBean(), selection, RelationalConjunction.conjoin(sameVersion, confined),
            readBack(readBack, byId));
    }

    private Mono<E> write(
        final RelationalPersistentEntity<?> mapped, final E written,
        final @Nullable Set<RelationalPersistentProperty> selection, final Criteria matching,
        final @Nullable Criteria readBack) {

        final Mono<E> changed = template.update(entityType)
            .matching(Query.query(matching))
            .apply(assignments(mapped, written, selection))
            .filter(rows -> rows > 0)
            .map(rows -> written);

        if (readBack == null) {

            return changed;
        }
        return changed.flatMap(rowWritten -> template.selectOne(Query.query(readBack), entityType));
    }

    private @Nullable Criteria readBack(final boolean readBack, final Criteria byId) {

        if (readBack) {

            return byId;
        }
        return null;
    }

    private static Update assignments(
        final RelationalPersistentEntity<?> mapped, final Object written,
        final @Nullable Set<RelationalPersistentProperty> selection) {

        final PersistentPropertyAccessor<Object> accessor = mapped.getPropertyAccessor(written);
        Update update = Update.from(Collections.emptyMap());

        for (final RelationalPersistentProperty property: mapped) {

            if (property.isIdProperty() || property.isInsertOnly() || !property.isWritable()) {

                continue;
            }

            if (selection != null && !selection.contains(property) && !property.isVersionProperty()) {

                continue;
            }
            update = update.set(property.getName(), accessor.getProperty(property));
        }

        return update;
    }

    private static Criteria sameVersion(
        final Criteria byId, final RelationalPersistentProperty versionProperty, final @Nullable Object version) {

        if (version == null) {

            return byId;
        }

        return byId.and(versionProperty.getName()).is(version);
    }

    private Object nextVersion(final RelationalPersistentProperty versionProperty, final @Nullable Object current) {

        final ConversionService conversions = template.getConverter().getConversionService();

        if (current == null) {

            return Objects.requireNonNull(conversions.convert(1L, versionProperty.getType()));
        }
        final long stored = Objects.requireNonNull(conversions.convert(current, Long.class));

        return Objects.requireNonNull(conversions.convert(stored + 1, versionProperty.getType()));
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
    }
}
