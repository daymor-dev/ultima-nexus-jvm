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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup;

import java.time.Duration;
import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.env.Environment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.r2dbc.connection.init.ResourceDatabasePopulator;
import reactor.core.publisher.Mono;

/**
 * Waits on the database at startup, for a bounded time.
 *
 * <p>
 * A startup initializer must block until its script has run, and a blocking
 * wait with no limit turns an unreachable database into a hang that never
 * reports why. This helper is the one place that wait is made: it fails after
 * {@code ultima-nexus.startup.timeout} (60 seconds by default) with a message
 * naming what was being initialised, the database without credentials and the
 * property to raise, and it reports any other failure with the same context.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # Give a slow database more time before startup is abandoned:
 * ultima-nexus.startup.timeout=120s
 * }
 *
 * {@snippet :
 *
 * StartupBlocking startup = StartupBlocking.from(environment);
 * startup.runScript("the background-job schema", connectionFactory, "classpath:schema.sql");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StartupBlocking {

    /** The property holding the startup timeout. */
    public static final String TIMEOUT_PROPERTY = "ultima-nexus.startup.timeout";

    /** The timeout applied when the property is not set. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);

    /** The property holding the R2DBC URL, read only to name the database in a failure. */
    static final String URL_PROPERTY = "spring.r2dbc.url";

    /** Names the database when no URL is configured. */
    static final String UNKNOWN_TARGET = "the application's R2DBC connection factory (" + URL_PROPERTY + " is not set)";

    /** The separator between what is initialised and the database. */
    private static final String AGAINST = " against ";

    /** How much longer than the timeout the final blocking wait lasts. */
    private static final Duration BACKSTOP = Duration.ofSeconds(5);

    /** The longest a step may wait. */
    private final Duration limit;

    /** The database, without credentials. */
    private final String database;

    /**
     * Creates a helper.
     *
     * @param  timeout                  the longest a step may wait, positive.
     * @param  target                   the database as shown in a failure.
     * @throws IllegalArgumentException when the timeout is not positive.
     */
    public StartupBlocking(final Duration timeout, final String target) {

        Objects.requireNonNull(timeout, "timeout");

        if (timeout.isZero() || timeout.isNegative()) {

            throw new IllegalArgumentException(TIMEOUT_PROPERTY + " must be positive but was " + timeout);
        }
        this.limit = timeout;
        this.database = Objects.requireNonNull(target, "target");
    }

    /**
     * Creates a helper with the default timeout and no database named.
     *
     * @return the helper.
     */
    public static StartupBlocking defaults() {

        return new StartupBlocking(DEFAULT_TIMEOUT, UNKNOWN_TARGET);
    }

    /**
     * Creates a helper from the application's configuration.
     *
     * @param  environment the application's environment.
     * @return             the helper, bounded by {@value #TIMEOUT_PROPERTY} and naming {@value #URL_PROPERTY}.
     */
    public static StartupBlocking from(final Environment environment) {

        final Binder binder = Binder.get(environment);
        final Duration timeout = binder.bindOrCreate("ultima-nexus.startup", StartupProperties.class).timeout();
        final String url = binder.bind(URL_PROPERTY, String.class).orElse(null);

        return new StartupBlocking(timeout, describe(url));
    }

    /**
     * The longest a step may wait.
     *
     * @return the timeout.
     */
    public Duration timeout() {

        return limit;
    }

    /**
     * The database as shown in a failure.
     *
     * @return the URL without credentials and query, or a description when none is configured.
     */
    public String target() {

        return database;
    }

    /**
     * Waits for a step, failing when it takes longer than the timeout.
     *
     * @param  <T>                      the step's result type.
     * @param  what                     what is being initialised, for the failure message.
     * @param  work                     the step.
     * @return                          the step's result, or {@code null} when it completes empty.
     * @throws StartupBlockingException when the step times out or fails.
     */
    public <T> @Nullable T await(final String what, final Mono<T> work) {

        Objects.requireNonNull(what, "what");

        // The operator names the timeout in the message; block(Duration) is the backstop that guarantees the
        // calling thread is released even if the operator's own timer never fires.
        return work.timeout(limit, Mono.error(() -> new StartupBlockingException(timeoutMessage(what))))
            .onErrorMap(failure -> !(failure instanceof StartupBlockingException),
                failure -> new StartupBlockingException(failureMessage(what, failure), failure))
            .block(limit.plus(BACKSTOP));
    }

    /**
     * Runs a SQL script over a connection factory, waiting for a bounded time.
     *
     * @param  what                     what the script initialises, for the failure message.
     * @param  connectionFactory        the connection factory to run it over.
     * @param  location                 the script's resource location, such as {@code classpath:schema.sql}.
     * @throws StartupBlockingException when the script times out or fails.
     */
    public void runScript(final String what, final ConnectionFactory connectionFactory, final String location) {

        final Resource script = new DefaultResourceLoader().getResource(location);
        final ResourceDatabasePopulator populator = new ResourceDatabasePopulator(false, false, null, script);

        await(what, populator.populate(connectionFactory));
    }

    private String timeoutMessage(final String what) {

        return "Startup gave up initialising "
            + what
            + AGAINST
            + database
            + ": the database did not answer within "
            + limit.toMillis()
            + "ms. Check that the database is reachable, or raise "
            + TIMEOUT_PROPERTY
            + ".";
    }

    private String failureMessage(final String what, final Throwable failure) {

        return "Startup could not initialise " + what + AGAINST + database + ": " + describe(failure);
    }

    private static String describe(final Throwable failure) {

        final Throwable root = NestedExceptionUtils.getMostSpecificCause(failure);

        if (root.equals(failure)) {

            return String.valueOf(failure.getMessage());
        }
        return failure.getMessage() + " (" + root.getClass().getSimpleName() + ": " + root.getMessage() + ")";
    }

    private static String describe(final @Nullable String url) {

        if (url == null || url.isBlank()) {

            return UNKNOWN_TARGET;
        }
        return url.replaceFirst("\\?.*$", "").replaceFirst("//[^/@]*@", "//");
    }
}
