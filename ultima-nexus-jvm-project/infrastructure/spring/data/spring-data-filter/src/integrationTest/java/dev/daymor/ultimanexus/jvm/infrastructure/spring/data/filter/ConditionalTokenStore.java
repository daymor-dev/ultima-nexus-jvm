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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * The tokens {@link JpaConditionalWriterIT} writes, each operation in its own
 * transaction.
 *
 * {@snippet :
 *
 * ConditionalToken issued = store.seed();
 *
 * Optional<ConditionalToken> spent = store.spend(issued.getId());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ConditionalTokenStore {

    /** The note every seeded token starts with. */
    static final String ISSUED = "issued";

    /** The property holding the note. */
    static final String NOTE = "note";

    /** The note a spending write stores. */
    static final String SPENT_NOTE = "spent";

    /** Why a seeded token is always found. */
    private static final String SEEDED = "the seeded token is stored";

    /** The persistence unit over the live database. */
    private final EntityManagerFactory entityManagerFactory;

    /**
     * Creates the store.
     *
     * @param factory the persistence unit over the live database.
     */
    ConditionalTokenStore(final EntityManagerFactory factory) {

        this.entityManagerFactory = factory;
    }

    /** Removes every token. */
    void clear() {

        entityManagerFactory.runInTransaction(entityManager -> {

            entityManager.createQuery("delete from ConditionalToken").executeUpdate();
            entityManager.createQuery("delete from VersionedConditionalToken").executeUpdate();
        });
    }

    Optional<ConditionalToken> spend(final UUID id) {

        return entityManagerFactory.callInTransaction(entityManager -> JpaConditionalWriter.updateIf(entityManager,
            ConditionalToken.class, id, unspent(), spent(id), locked -> entityManager.merge(spent(id))));
    }

    Optional<ConditionalToken> spendFields(final ConditionalToken replacement, final Set<String> fields) {

        return entityManagerFactory
            .callInTransaction(entityManager -> JpaConditionalWriter.updateFieldsIf(entityManager,
                ConditionalToken.class, replacement.getId(), unspent(), replacement, fields));
    }

    Optional<VersionedConditionalToken>
        writeVersionedFields(final VersionedConditionalToken readAt, final String note) {

        final VersionedConditionalToken replacement
            = new VersionedConditionalToken(readAt.getId(), note, readAt.getVersion());

        return entityManagerFactory
            .callInTransaction(entityManager -> JpaConditionalWriter.updateFieldsIf(entityManager,
                VersionedConditionalToken.class, readAt.getId(), FilterRequest.empty(), replacement, Set.of(NOTE)));
    }

    Optional<VersionedConditionalToken> writeFields(final VersionedConditionalToken readAt, final Set<String> fields) {

        return entityManagerFactory
            .callInTransaction(entityManager -> JpaConditionalWriter.updateFieldsIf(entityManager,
                VersionedConditionalToken.class, readAt.getId(), FilterRequest.empty(), readAt, fields));
    }

    void editNote(final UUID id, final String note) {

        entityManagerFactory.runInTransaction(
            entityManager -> entityManager.createQuery("update ConditionalToken set note = :note where id = :id")
                .setParameter(NOTE, note)
                .setParameter("id", id)
                .executeUpdate());
    }

    Optional<VersionedConditionalToken> replaceVersioned(final VersionedConditionalToken readAt, final String note) {

        final VersionedConditionalToken replacement
            = new VersionedConditionalToken(readAt.getId(), note, readAt.getVersion());

        return entityManagerFactory.callInTransaction(entityManager -> JpaConditionalWriter.updateIf(entityManager,
            VersionedConditionalToken.class, readAt.getId(), FilterRequest.empty(), replacement,
            locked -> entityManager.merge(new VersionedConditionalToken(readAt.getId(), note, locked.getVersion()))));
    }

    static FilterRequest unspent() {

        return FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
    }

    static ConditionalToken spent(final UUID id) {

        return new ConditionalToken(id, SPENT_NOTE, now());
    }

    static Instant now() {

        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    ConditionalToken seed() {

        final ConditionalToken token = new ConditionalToken(UUID.randomUUID(), ISSUED, null);
        entityManagerFactory.runInTransaction(entityManager -> entityManager.persist(token));
        return stored(token.getId());
    }

    VersionedConditionalToken seedVersioned() {

        final VersionedConditionalToken token = new VersionedConditionalToken(UUID.randomUUID(), ISSUED, null);
        entityManagerFactory.runInTransaction(entityManager -> entityManager.persist(token));
        return storedVersioned(token.getId());
    }

    ConditionalToken stored(final UUID id) {

        return Objects.requireNonNull(
            entityManagerFactory.callInTransaction(entityManager -> entityManager.find(ConditionalToken.class, id)),
            SEEDED);
    }

    VersionedConditionalToken storedVersioned(final UUID id) {

        return Objects.requireNonNull(entityManagerFactory
            .callInTransaction(entityManager -> entityManager.find(VersionedConditionalToken.class, id)), SEEDED);
    }
}
