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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.TransientDataAccessException;

/**
 * Maps the neutral retryable-failure-category tokens configured under
 * {@code ultima-nexus.persistence.retry.<name>.on} onto the concrete Spring
 * data-access exception types the retry engine matches against.
 *
 * <p>
 * The category tokens keep the configuration and the {@code @PersistencePolicy}
 * surface free of Spring exception names, while this class — living in the Spring
 * binding layer — resolves each token to the exception hierarchy that classifies
 * the failure. {@code deadlock} / {@code lock} map to
 * {@link ConcurrencyFailureException} (the parent of Spring's deadlock- and
 * lock-acquisition-failure types, which the store rolls back), and
 * {@code connection} / {@code transient} map to {@link TransientDataAccessException}
 * (the parent of the recoverable-by-retry connectivity failures). Unknown tokens
 * are ignored so a forward-compatible configuration never fails the build.
 * </p>
 *
 * {@snippet :
 *
 * List<Class<? extends Throwable>> types = RetryableExceptions.resolve(List.of("deadlock", "connection"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RetryableExceptions {

    private RetryableExceptions() {

        // Not instantiable
    }

    /**
     * Resolves the configured category tokens to the matching Spring data-access
     * exception types.
     *
     * @param  tokens the retryable-failure-category tokens (case-insensitive).
     * @return        the exception types a failure must match to be retried; an
     *                empty list when no token resolves (retry any failure).
     */
    public static List<Class<? extends Throwable>> resolve(final List<String> tokens) {

        final List<Class<? extends Throwable>> types = new ArrayList<>();

        for (final String token: tokens) {

            switch (token.toLowerCase(Locale.ROOT)) {

                case "deadlock", "lock" -> add(types, ConcurrencyFailureException.class);
                case "connection", "transient" -> add(types, TransientDataAccessException.class);
                default -> {

                    // Unknown category tolerated for forward compatibility.
                }
            }
        }
        return List.copyOf(types);
    }

    private static void add(final List<Class<? extends Throwable>> types, final Class<? extends Throwable> type) {

        if (!types.contains(type)) {

            types.add(type);
        }
    }
}
