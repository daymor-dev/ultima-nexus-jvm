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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.metamodel.EntityType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Startup diagnostics that warn when the persistence configuration
 * defeats JDBC batching for bulk inserts.
 *
 * <p>
 * Registered by {@link BulkAutoConfig} when an
 * {@link EntityManagerFactory} is present. On context refresh it
 * inspects two things:
 * </p>
 * <ul>
 * <li>The effective {@code hibernate.jdbc.batch_size}. The framework's
 * {@code configuration-spring-jpa-batching} module defaults it to a
 * useful value, but an application that excludes that module or sets
 * the property too low gets one INSERT per row; a value below
 * {@value #MIN_USEFUL_BATCH_SIZE} (the documented minimum for
 * batching to deliver a measurable benefit) — or no value at all —
 * triggers a warning.</li>
 * <li>The {@code @Id} generation strategy of every managed entity.
 * {@code GenerationType.IDENTITY} forces Hibernate to issue each
 * INSERT immediately to read the generated key back, so it cannot
 * batch inserts at all (a documented Hibernate limitation); entities
 * that bulk-create rows should use {@code SEQUENCE}. The diagnostic
 * lists the offending entities once at startup.</li>
 * </ul>
 *
 * <p>
 * Both checks are reflective and run once; nothing is logged when the
 * configuration is sound. The diagnostics never fail startup — a
 * managed entity whose id field cannot be inspected is simply
 * skipped.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * BulkBatchingDiagnostics bulkBatchingDiagnostics(EntityManagerFactory emf) {
 *
 *     return new BulkBatchingDiagnostics(emf);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkAutoConfig
 * @since  0.9.0
 */
public class BulkBatchingDiagnostics {

    /** The documented minimum {@code hibernate.jdbc.batch_size} for batching to help. */
    public static final int MIN_USEFUL_BATCH_SIZE = 25;

    /** The Hibernate property carrying the JDBC batch size. */
    private static final String BATCH_SIZE_PROPERTY = "hibernate.jdbc.batch_size";

    /** Diagnostic logger; warnings only. */
    private static final Logger LOGGER = LoggerFactory.getLogger(BulkBatchingDiagnostics.class);

    /** Wall-clock instant when the diagnostic checks ran — kept for test introspection. */
    private final Instant checkedAt;

    /**
     * Creates the diagnostics and runs the startup checks against
     * the given factory. The factory reference is not retained — the
     * checks are reflective, run once at construction, and never
     * fail startup.
     *
     * @param entityManagerFactory The application's JPA factory;
     *                             never {@code null}.
     */
    public BulkBatchingDiagnostics(final EntityManagerFactory entityManagerFactory) {

        if (LOGGER.isWarnEnabled()) {

            warnIfBatchSizeTooLow(entityManagerFactory);
            warnAboutIdentityEntities(entityManagerFactory);
        }
        this.checkedAt = Instant.now();
    }

    /**
     * The instant at which the diagnostic checks ran. Useful for
     * test assertions verifying the bean was constructed.
     *
     * @return The wall-clock check instant.
     */
    public Instant getCheckedAt() {

        return checkedAt;
    }

    private static void warnIfBatchSizeTooLow(final EntityManagerFactory entityManagerFactory) {

        final Integer batchSize = resolveBatchSize(entityManagerFactory);

        if (batchSize == null) {

            LOGGER.warn(
                "Bulk SAVE_ALL inserts are not batched: hibernate.jdbc.batch_size is not set — set"
                    + " spring.jpa.properties.hibernate.jdbc.batch_size to at least {} (the"
                    + " configuration-spring-jpa-batching module sets a useful default if you don't exclude it)",
                MIN_USEFUL_BATCH_SIZE);
            return;
        }

        if (batchSize < MIN_USEFUL_BATCH_SIZE) {

            LOGGER.warn("Bulk SAVE_ALL inserts are barely batched: hibernate.jdbc.batch_size is {}, below the"
                + " recommended minimum of {} — raise spring.jpa.properties.hibernate.jdbc.batch_size for bulk"
                + " inserts to deliver a measurable benefit", batchSize, MIN_USEFUL_BATCH_SIZE);
        }
    }

    private static Integer resolveBatchSize(final EntityManagerFactory entityManagerFactory) {

        final Object raw = entityManagerFactory.getProperties().get(BATCH_SIZE_PROPERTY);

        if (raw instanceof final Number number) {

            return number.intValue();
        }

        if (raw == null) {

            return null;
        }
        return parseBatchSize(raw.toString().trim());
    }

    private static Integer parseBatchSize(final String text) {

        try {

            return Integer.valueOf(text);
        } catch (final NumberFormatException ignored) {

            return null;
        }
    }

    private static void warnAboutIdentityEntities(final EntityManagerFactory entityManagerFactory) {

        final List<String> identityEntities = new ArrayList<>();

        for (final EntityType<?> entityType: entityManagerFactory.getMetamodel().getEntities()) {

            if (usesIdentityGeneration(entityType.getJavaType())) {

                identityEntities.add(entityType.getName());
            }
        }

        if (!identityEntities.isEmpty() && LOGGER.isWarnEnabled()) {

            LOGGER.warn("These entities use GenerationType.IDENTITY for their @Id, which Hibernate cannot batch INSERTs"
                + " for — switch to GenerationType.SEQUENCE if you bulk-create them via @Bulk(operations = SAVE_ALL):"
                + " {}", String.join(", ", identityEntities));
        }
    }

    private static boolean usesIdentityGeneration(final Class<?> entityClass) {

        Class<?> current = entityClass;

        while (current != null && current != Object.class) {

            if (declaresIdentityId(current)) {

                return true;
            }
            current = current.getSuperclass();
        }
        return false;
    }

    private static boolean declaresIdentityId(final Class<?> type) {

        for (final Field field: type.getDeclaredFields()) {

            if (field.isAnnotationPresent(Id.class) && isIdentityGenerated(field.getAnnotation(GeneratedValue.class))) {

                return true;
            }
        }

        for (final Method method: type.getDeclaredMethods()) {

            if (method.isAnnotationPresent(Id.class)
                && isIdentityGenerated(method.getAnnotation(GeneratedValue.class))) {

                return true;
            }
        }
        return false;
    }

    private static boolean isIdentityGenerated(final GeneratedValue generatedValue) {

        return generatedValue != null && generatedValue.strategy() == GenerationType.IDENTITY;
    }
}
