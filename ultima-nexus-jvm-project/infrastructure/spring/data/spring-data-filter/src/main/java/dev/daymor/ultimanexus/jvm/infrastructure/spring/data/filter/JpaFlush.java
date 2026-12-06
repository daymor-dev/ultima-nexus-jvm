/*
 * Copyright (C) 2026 daymor.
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

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.springframework.dao.DataAccessException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.orm.jpa.vendor.HibernateJpaDialect;

/**
 * Flushes the persistence context of a generated JPA adapter and reports a store failure as Spring's
 * {@link DataAccessException}.
 *
 * <p>
 * A generated adapter flushes after a write so the row it answers carries the values the store assigned. The flush
 * writes the statements the context deferred, so a constraint violation, a value too long for its column or a
 * deadlock surfaces there as the provider's own exception. Left raw, it is no data-access failure to the code that
 * records one against a bulk item or maps one to a status; translated, it is the same exception the repository's own
 * writes raise.
 * </p>
 *
 * {@snippet :
 *
 * ReminderEntity managed = reminderRepository.save(entity);
 * JpaFlush.flush(entityManager);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JpaFlush {

    /** Translates the provider's exceptions the way every Spring Data JPA repository does. */
    private static final HibernateJpaDialect DIALECT = new HibernateJpaDialect();

    private JpaFlush() {

        // Not instantiable
    }

    /**
     * Flushes the persistence context of the current transaction.
     *
     * {@snippet :
     *
     * JpaFlush.flush(entityManager);
     * }
     *
     * @param  entityManager       the adapter's shared entity manager.
     * @throws DataAccessException when the store refuses a deferred statement.
     */
    public static void flush(final EntityManager entityManager) {

        try {

            entityManager.flush();
        } catch (final PersistenceException failure) {

            final DataAccessException translated = DIALECT.translateExceptionIfPossible(failure);

            if (translated == null) {

                throw new JpaSystemException(failure);
            }
            throw translated;
        }
    }
}
