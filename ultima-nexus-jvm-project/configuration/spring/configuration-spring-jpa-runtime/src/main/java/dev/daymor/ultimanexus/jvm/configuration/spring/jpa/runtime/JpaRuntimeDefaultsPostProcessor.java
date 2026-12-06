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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.runtime;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Ships the framework's JPA runtime defaults: Open-Session-In-View off, and
 * lazy associations fetched in batches.
 *
 * <p>
 * Spring Boot enables Open-Session-In-View by default, which keeps the
 * persistence context open for the whole web request so a controller or
 * serializer can trigger lazy loads after the service returns. The
 * framework's hexagonal design loads every value a response needs
 * inside the {@code @Transactional} service boundary (the PATCH and
 * relationship paths initialise lazy associations there on purpose), so
 * leaving the session open past the service only hides accidental lazy
 * loads on the rendering thread and holds a database connection for the
 * duration of view rendering. Turning the pattern off makes those
 * accidents fail loudly during development and frees the connection as
 * soon as the transaction commits.
 * </p>
 *
 * <p>
 * With the session closed at the service boundary, everything a response needs
 * is read inside it — including the to-one reference of every row in a page.
 * Read one by one, that is a query per row. The default batch fetch size makes
 * Hibernate initialise the pending lazy references of a page together, so a
 * page of fifty costs two statements for the rows and their references rather
 * than fifty-one. It is the safety net for every association nothing fetched
 * explicitly, not a substitute for a fetch join where one is always needed.
 * </p>
 *
 * <p>
 * The properties are contributed through a {@link MapPropertySource}
 * registered at {@link Ordered#LOWEST_PRECEDENCE the lowest precedence},
 * so any value the application supplies — in
 * {@code application.properties}, {@code application.yml}, an
 * environment variable, a command-line argument, or a profile —
 * overrides it. An application that genuinely needs the open session
 * sets {@code spring.jpa.open-in-view=true}.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories
 * // — no application code needed. Users override by setting the
 * // property: spring.jpa.open-in-view=true
 * // or: spring.jpa.properties.hibernate.default_batch_fetch_size=16
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JpaRuntimeDefaultsPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * Name under which the defaults {@link MapPropertySource} is
     * registered in the environment. Used by tests to assert the
     * source is present.
     */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusJpaRuntimeDefaults";

    /** The Spring Data JPA Open-Session-In-View property. */
    public static final String OPEN_IN_VIEW_PROPERTY = "spring.jpa.open-in-view";

    /** Hibernate's default batch size for initialising lazy associations and proxies. */
    public static final String BATCH_FETCH_SIZE_PROPERTY = "spring.jpa.properties.hibernate.default_batch_fetch_size";

    /**
     * How many pending lazy references are initialised per statement — large enough to cover an ordinary
     * page in one round trip, small enough to keep the IN list well inside every database's bind limit.
     */
    private static final int BATCH_FETCH_SIZE = 64;

    /** The backing map of JPA persistence-runtime defaults. */
    private static final Map<String, Object> DEFAULTS
        = Map.of(OPEN_IN_VIEW_PROPERTY, Boolean.FALSE, BATCH_FETCH_SIZE_PROPERTY, BATCH_FETCH_SIZE);

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, DEFAULTS));
    }

    @Override
    public int getOrder() {

        // Run last so any EnvironmentPostProcessor that adds a
        // higher-precedence source (e.g. profile-specific overrides)
        // still takes precedence over these defaults.
        return LOWEST_PRECEDENCE;
    }
}
