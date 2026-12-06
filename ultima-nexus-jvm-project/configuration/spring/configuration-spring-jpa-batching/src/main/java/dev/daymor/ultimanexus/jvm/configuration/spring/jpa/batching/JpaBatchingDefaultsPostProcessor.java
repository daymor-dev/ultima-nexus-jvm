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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.batching;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Contributes sensible Hibernate JDBC batching defaults to the
 * Spring {@link ConfigurableEnvironment} so generated entities and
 * repositories benefit from batched DML without requiring every
 * application to set the properties by hand.
 *
 * <p>
 * Writes four Hibernate properties via a {@link MapPropertySource}
 * registered with the <b>lowest precedence</b>: any value a user
 * sets in {@code application.yml}, {@code application.properties},
 * environment variables, command-line arguments, or a
 * {@code @PropertySource} override naturally wins because Spring
 * Boot evaluates higher-precedence sources first. No conditional
 * annotation is needed — property resolution order handles the
 * override semantics.
 * </p>
 *
 * <p>
 * The defaults applied are:
 * </p>
 * <table>
 * <caption>Hibernate JDBC batching defaults</caption>
 * <tr>
 * <th>Property</th>
 * <th>Default</th>
 * <th>Rationale</th>
 * </tr>
 * <tr>
 * <td>{@code spring.jpa.properties.hibernate.jdbc.batch_size}</td>
 * <td>{@code 50}</td>
 * <td>Middle of the commonly-recommended {@code 20–100} range;
 * amortises network round-trips without over-buffering driver
 * memory.</td>
 * </tr>
 * <tr>
 * <td>{@code spring.jpa.properties.hibernate.order_inserts}</td>
 * <td>{@code true}</td>
 * <td>Groups {@code INSERT} statements by table so Hibernate can
 * build larger batches. Required for {@code batch_size} to help
 * across mixed entity writes.</td>
 * </tr>
 * <tr>
 * <td>{@code spring.jpa.properties.hibernate.order_updates}</td>
 * <td>{@code true}</td>
 * <td>Equivalent to {@code order_inserts} for {@code UPDATE}
 * statements.</td>
 * </tr>
 * <tr>
 * <td>{@code spring.jpa.properties.hibernate.jdbc.batch_versioned_data}</td>
 * <td>{@code true}</td>
 * <td>Enables batching for entities under optimistic locking
 * ({@code @Version}). Safe on Hibernate 7 — all modern JDBC
 * drivers report accurate per-row update counts.</td>
 * </tr>
 * </table>
 *
 * <p>
 * <b>Note on {@code GenerationType.IDENTITY}:</b> Hibernate cannot
 * batch inserts for entities using database-side identity columns
 * because each insert must round-trip to retrieve the generated
 * key. The framework's default {@code UUIDv7} strategy
 * (via {@code @UuidGenerator}) and the {@code SEQUENCE} / {@code TSID}
 * strategies all work with batching. Entities that explicitly use
 * {@code @Id(strategy = IDENTITY)} will simply not be batched —
 * the defaults remain harmless in that case.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories
 * // — no application code needed. Users override by setting the
 * // property: spring.jpa.properties.hibernate.jdbc.batch_size=100
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JpaBatchingDefaultsPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * Name under which the defaults {@link MapPropertySource} is
     * registered in the environment. Used by tests to assert the
     * source is present.
     */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusJpaBatchingDefaults";

    /** The Hibernate JDBC batch-size property. */
    public static final String BATCH_SIZE_PROPERTY = "spring.jpa.properties.hibernate.jdbc.batch_size";

    /** The Hibernate order-inserts property. */
    public static final String ORDER_INSERTS_PROPERTY = "spring.jpa.properties.hibernate.order_inserts";

    /** The Hibernate order-updates property. */
    public static final String ORDER_UPDATES_PROPERTY = "spring.jpa.properties.hibernate.order_updates";

    /** The Hibernate batch-versioned-data property. */
    public static final String BATCH_VERSIONED_DATA_PROPERTY
        = "spring.jpa.properties.hibernate.jdbc.batch_versioned_data";

    /** Default JDBC batch size. */
    public static final int DEFAULT_BATCH_SIZE = 50;

    /** The backing map of Hibernate batching defaults. */
    private static final Map<String, Object> DEFAULTS
        = Map.of(BATCH_SIZE_PROPERTY, DEFAULT_BATCH_SIZE, ORDER_INSERTS_PROPERTY, Boolean.TRUE, ORDER_UPDATES_PROPERTY,
            Boolean.TRUE, BATCH_VERSIONED_DATA_PROPERTY, Boolean.TRUE);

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
