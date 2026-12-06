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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.flyway.autoconfigure.FlywayConnectionDetails;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.liquibase.autoconfigure.LiquibaseConnectionDetails;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Ready-to-use test configuration that provides the PostgreSQL container
 * shared by every functional-test context, with automatic Spring Boot
 * {@link ServiceConnection} wiring.
 *
 * <p>
 * Import this configuration in your functional test class to get a
 * PostgreSQL database without writing any container boilerplate. The
 * container uses the {@code postgres:alpine} image for fast startup, or the
 * image selected through {@link PostgresImage#IMAGE_PROPERTY}.
 * </p>
 *
 * <p>
 * If you need a pristine, empty database that no other test has touched —
 * a schema-migration test, typically — import
 * {@link IsolatedPostgresContainerTestConfig} instead. If you need a
 * extension image, select it with {@link PostgresImage}. If you need custom
 * environment variables, or a different database
 * entirely, skip this import and provide your own
 * {@code @TestConfiguration}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.context.annotation.Import;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTFindByIdTest {
 *
 *     // PostgreSQL is automatically started and wired
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    IsolatedPostgresContainerTestConfig
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerTestConfig {

    /**
     * Server-side connection ceiling for the shared container.
     *
     * <p>
     * Each cached context keeps its own connection pool open — a pool
     * drains only when its context is evicted and closed — so with
     * HikariCP's default {@code maximumPoolSize} of 10 a large suite can
     * hold many more connections than PostgreSQL's own default ceiling of
     * 100 allows, and the overflow surfaces as
     * {@code FATAL: sorry, too many clients already}. Raising the ceiling
     * on the shared server keeps the pools themselves at
     * production-realistic defaults, which matters because the tests
     * exercise real pool behaviour.
     * </p>
     */
    private static final int MAX_CONNECTIONS = 340;

    /**
     * System property expressing the intent to reuse the shared container
     * across Gradle test runs. Set by the test convention plugin when the
     * build is invoked with the reuse flag; absent (so {@code false}) on
     * CI, which always wants a fresh container.
     *
     * <p>
     * This flag only <em>opts in</em>; Testcontainers additionally requires
     * {@code testcontainers.reuse.enable=true} in the developer's own
     * {@code ~/.testcontainers.properties} to physically reuse. The two
     * together mean reuse happens only when both the build intends it and
     * the machine permits it — a container is never left running behind an
     * unwitting CI agent.
     * </p>
     */
    private static final String REUSE_PROPERTY = "test.container.reuse";

    /** The property the per-application database name is derived from. */
    private static final String APPLICATION_NAME_PROPERTY = "spring.application.name";

    /** Prefix marking a database this configuration provisioned. */
    private static final String DATABASE_NAME_PREFIX = "un_";

    /** The Gradle-supplied identifier of the forked test worker, when there is one. */
    private static final String WORKER_ID_PROPERTY = "org.gradle.test.worker";

    /**
     * How many databases the worker suffix spreads across.
     *
     * <p>
     * Comfortably above the parallel workers any single machine runs, so
     * concurrent workers keep landing on different databases, while staying small
     * enough that a reused container holds a bounded set rather than one database
     * per run for ever.
     * </p>
     */
    private static final int WORKER_SLOTS = 32;

    /**
     * Distinguishes these slot locks from any other advisory lock in the database.
     *
     * <p>
     * The value spells {@code UN} in ASCII, so a lock seen in
     * {@code pg_locks} is recognisable as this configuration's.
     * </p>
     */
    private static final int SLOT_LOCK_NAMESPACE = 0x554e;

    /** Claims a slot for the calling session, returning whether the claim succeeded. */
    private static final String CLAIM_SLOT_SQL = "SELECT pg_try_advisory_lock(?, ?)";

    /** Holds the connection whose session owns this worker's slot for the JVM's lifetime. */
    private static final AtomicReference<Connection> SLOT_CLAIM = new AtomicReference<>();

    /**
     * The worker suffix, claimed once and reused by every caller.
     *
     * <p>
     * The JDBC, Flyway, and Liquibase connection details all resolve the
     * database name, and each claim takes a fresh slot because the earlier
     * claim's session still holds its lock. Without this memo the three
     * would land on three different databases — the migration in one, the
     * application in another — and every table would be missing from where
     * the tests look.
     * </p>
     */
    private static final AtomicReference<String> WORKER_SUFFIX = new AtomicReference<>();

    /** Guards the one-time worker-slot claim. */
    private static final ReentrantLock SLOT_CLAIM_LOCK = new ReentrantLock();

    /**
     * The shape a provisioned database name must have.
     *
     * <p>
     * PostgreSQL accepts no bind parameter in {@code CREATE DATABASE}, so the name
     * is concatenated into the statement. Requiring it to match this pattern keeps
     * that concatenation safe: only lower-case letters, digits and underscores can
     * reach the statement, so no name can carry SQL of its own.
     * </p>
     */
    private static final Pattern SAFE_DATABASE_NAME = Pattern.compile("[a-z0-9_]+");

    /**
     * Drops a database left behind by an earlier run; the validated name is appended by the caller.
     *
     * <p>
     * {@code WITH (FORCE)} terminates any session a crashed earlier run left open, which would otherwise
     * block the drop.
     * </p>
     */
    private static final String DROP_DATABASE_SQL = "DROP DATABASE IF EXISTS %s WITH (FORCE)";

    /** Creates a database; the validated name is appended by the caller. */
    private static final String CREATE_DATABASE_SQL = "CREATE DATABASE ";

    /**
     * The databases this JVM has already provisioned.
     *
     * <p>
     * The JDBC, Flyway, Liquibase, and R2DBC connection details all resolve the database, and every
     * functional-test context resolves them again; only the first resolution in a JVM may reset it, or a
     * later context would wipe the schema an earlier one migrated and is still using.
     * </p>
     */
    private static final Set<String> PROVISIONED = ConcurrentHashMap.newKeySet();

    /**
     * The single PostgreSQL container shared by every functional-test
     * context, for the lifetime of the JVM.
     *
     * <p>
     * A functional-test suite builds many distinct Spring contexts (one
     * per unique {@code @SpringBootTest} configuration), and the
     * TestContext cache is bounded (default
     * {@code spring.test.context.cache.maxSize = 32}), evicting
     * least-recently-used contexts once it overflows. Starting the
     * container here rather than inside the bean method keeps it out of
     * any single context's lifecycle, so an eviction cannot take it with
     * it. {@code fsync=off} is what Testcontainers itself applies and is
     * kept.
     * </p>
     *
     * <p>
     * When reuse is requested (see {@link #REUSE_PROPERTY}) the container
     * is marked reusable, so it survives the JVM and the next run binds to
     * the already-running instance instead of booting a fresh one — a large
     * local-iteration and peak-memory win. Reuse is off by default, so a
     * fresh container is used everywhere the flag is not set.
     * </p>
     */
    @SuppressWarnings("resource")
    private static final PostgreSQLContainer CONTAINER = new SharedPostgresContainer(PostgresImage.resolve())
        .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=" + MAX_CONNECTIONS)
        .withReuse(reuseRequested());

    static {

        CONTAINER.start();
    }

    private static boolean reuseRequested() {

        return Boolean.parseBoolean(System.getProperty(REUSE_PROPERTY, "false"));
    }

    /**
     * Wires the shared container as a Spring Boot
     * {@link ServiceConnection}.
     *
     * <p>
     * <strong>The container must ignore {@code close()}.</strong> A container is
     * a {@code Startable}, and Spring Boot's Testcontainers support closes every
     * such bean when its context is destroyed, whatever {@code destroyMethod}
     * the bean declares. The TestContext cache destroys its least recently used
     * context once it overflows, so the first eviction would stop this container
     * out from under every other context still sharing it, and the next context
     * would start it again — empty, on a new port, while {@code PROVISIONED}
     * still lists the databases the stopped server held — failing with
     * {@code database "..." does not exist}. {@link SharedPostgresContainer}
     * makes {@code stop()} a no-op, which gives the container the JVM-scoped
     * lifetime a shared container needs; Testcontainers' Ryuk sidecar removes
     * it when the JVM exits.
     * </p>
     *
     * @return The running PostgreSQL container.
     */
    @Bean
    @ServiceConnection
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP",
        justification = "The shared container is an intentional JVM-wide singleton wired into every functional-test "
            + "context; returning the same running instance is the point, so it survives TestContext cache eviction.")
    public PostgreSQLContainer postgres() {

        return CONTAINER;
    }

    /**
     * Gives the importing application its own database inside the shared
     * container, so applications never share a schema.
     *
     * <p>
     * The container serves every functional-test context, and each application
     * builds its schema on startup. Pointed at one database they would overwrite
     * each other's tables — the second application to start drops and recreates
     * what the first one is still using. Because a
     * {@link JdbcConnectionDetails} bean takes precedence over the details
     * derived from {@link ServiceConnection}, this one redirects the application
     * to a database named after it, created on demand. Applications then share
     * only the server process, which is all the sharing that saves time; their
     * schemas stay independent.
     * </p>
     *
     * <p>
     * The name is derived from {@code spring.application.name} and the forked test
     * worker, so it is stable across runs and distinct between the parallel workers
     * of one suite. The database is recreated empty the first time a JVM reaches
     * it, so the schema is always the one this run's migrations or {@code ddl-auto}
     * build, never one left behind in a reused container; within the run, the
     * truncation each test performs is all the reset a test needs.
     * </p>
     *
     * @param  environment the environment the application name is read from.
     * @return             the connection details pointing at this application's
     *                     own database.
     */
    @Bean
    public JdbcConnectionDetails ultimaNexusIsolatedDatabase(final Environment environment) {

        final String jdbcUrl = isolatedJdbcUrl(environment);

        return new JdbcConnectionDetails() {

            @Override
            public String getJdbcUrl() {

                return jdbcUrl;
            }

            @Override
            public String getUsername() {

                return CONTAINER.getUsername();
            }

            @Override
            public String getPassword() {

                return CONTAINER.getPassword();
            }
        };
    }

    /**
     * Resolves the application's own database, provisioning it on first
     * use, and returns the URL reaching it.
     *
     * @param  environment the environment the application name is read
     *                     from.
     * @return             the JDBC URL of this application's own database.
     */
    private static String isolatedJdbcUrl(final Environment environment) {

        return jdbcUrlFor(isolatedDatabaseName(environment));
    }

    /**
     * Resolves the application's own database, provisioning it on first
     * use, and returns its name.
     *
     * @param  environment the environment the application name is read
     *                     from.
     * @return             the name of this application's own database.
     */
    private static String isolatedDatabaseName(final Environment environment) {

        final String database = databaseNameFor(environment);

        if (PROVISIONED.add(database)) {

            recreateDatabase(database);
        }
        return database;
    }

    private static String jdbcUrlFor(final String database) {

        return "jdbc:postgresql://" + CONTAINER.getHost() + ":" + CONTAINER.getFirstMappedPort() + "/" + database;
    }

    private static String databaseNameFor(final Environment environment) {

        final String applicationName = environment.getProperty(APPLICATION_NAME_PROPERTY, "");

        if (applicationName.isBlank()) {

            return CONTAINER.getDatabaseName();
        }
        final String sanitized = applicationName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return DATABASE_NAME_PREFIX + sanitized + workerSuffix();
    }

    /**
     * Returns the suffix separating one parallel test worker's database from
     * another's.
     *
     * <p>
     * A suite runs its classes in parallel JVMs, and each class truncates the
     * tables it owns before every test. Sharing one database, a class would
     * truncate rows another class had just written and is still asserting on.
     * Giving each worker its own database keeps that isolation.
     * </p>
     *
     * <p>
     * The suffix is a slot claimed at startup rather than the worker's own
     * identifier, because Gradle's identifier climbs across the build instead of
     * restarting at one: naming the database after it would mint a new database
     * every run and leave a reused container accumulating them without end.
     * Claiming the lowest slot no live worker holds keeps the set as small as the
     * machine's actual parallelism, and the same few databases are reused run after
     * run. The claim is a session-scoped advisory lock, so it is released with the
     * connection however the worker exits.
     * </p>
     *
     * @return the worker suffix, or an empty string outside a forked worker.
     */
    private static String workerSuffix() {

        if (System.getProperty(WORKER_ID_PROPERTY, "").isBlank()) {

            return "";
        }
        String suffix = WORKER_SUFFIX.get();

        if (suffix == null) {

            SLOT_CLAIM_LOCK.lock();

            try {

                suffix = WORKER_SUFFIX.get();

                if (suffix == null) {

                    suffix = "_w" + claimSlot();
                    WORKER_SUFFIX.set(suffix);
                }
            } finally {

                SLOT_CLAIM_LOCK.unlock();
            }
        }
        return suffix;
    }

    // The claiming connection is deliberately held open for the JVM's lifetime: the advisory lock marking this
    // worker's slot lives on its session, so closing it would free the slot to another worker.
    @SuppressWarnings("PMD.CloseResource")
    private static int claimSlot() {

        try {

            final Connection connection = CONTAINER.createConnection("");

            for (int slot = 0; slot < WORKER_SLOTS; slot++) {

                if (tryClaim(connection, slot)) {

                    SLOT_CLAIM.set(connection);
                    return slot;
                }
            }
            connection.close();
        } catch (final SQLException exception) {

            throw new IllegalStateException("Could not claim a test database slot", exception);
        }
        throw new IllegalStateException("No free test database slot among " + WORKER_SLOTS);
    }

    private static boolean tryClaim(final Connection connection, final int slot) throws SQLException {

        try (PreparedStatement claim = connection.prepareStatement(CLAIM_SLOT_SQL)) {

            claim.setInt(1, SLOT_LOCK_NAMESPACE);
            claim.setInt(2, slot);

            try (ResultSet claimed = claim.executeQuery()) {

                return claimed.next() && claimed.getBoolean(1);
            }
        }
    }

    /**
     * Gives this JVM an empty database to build its schema in.
     *
     * <p>
     * A reused container keeps the database an earlier run built, together with that run's migration
     * history. Starting from it would make the application's own schema policy lie: {@code validate}
     * would check the old run's tables, and Flyway or Liquibase would refuse, or silently skip, scripts
     * the generator has since changed. Dropping and recreating the database once per JVM lets every
     * run build its schema exactly as a fresh container would — through the application's migrations
     * or its {@code ddl-auto} setting, whichever it declares — while the running server is still what
     * gets reused. The slot claimed in {@link #workerSuffix()} makes the database this worker's alone,
     * so the drop cannot reach another worker's schema.
     * </p>
     *
     * @param database the database to reset.
     */
    @SuppressFBWarnings(
        value = "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE",
        justification = "PostgreSQL accepts no bind parameter in DROP or CREATE DATABASE, so the name is "
            + "concatenated. It is rejected first unless it matches [a-z0-9_]+, which leaves no character that "
            + "could carry SQL of its own.")
    private static void recreateDatabase(final String database) {

        if (database.equals(CONTAINER.getDatabaseName())) {

            return;
        }

        if (!SAFE_DATABASE_NAME.matcher(database).matches()) {

            throw new IllegalStateException("Refusing to provision a database with the unsafe name " + database);
        }

        try (Connection connection = CONTAINER.createConnection("");
            Statement statement = connection.createStatement()) {

            statement.executeUpdate(String.format(Locale.ROOT, DROP_DATABASE_SQL, database));
            statement.executeUpdate(CREATE_DATABASE_SQL + database);
        } catch (final SQLException exception) {

            throw new IllegalStateException("Could not provision the test database " + database, exception);
        }
    }

    /**
     * Redirects Flyway to the same per-application database the data source
     * uses.
     *
     * <p>
     * {@code @ServiceConnection} on the shared container also derives
     * Flyway's connection details, and those point at the container's
     * default database. Left alone, Flyway would migrate that default
     * database while the application works in its own one — the migrated
     * tables exist, but never where the application looks for them. This
     * override keeps the migration and the application in the same
     * database.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @ConditionalOnClass(FlywayConnectionDetails.class)
    public static class FlywayIsolatedDatabaseTestConfig {

        /**
         * Points Flyway at the application's own database.
         *
         * @param  environment the environment the application name is read
         *                     from.
         * @return             the connection details pointing at this
         *                     application's own database.
         */
        @Bean
        public FlywayConnectionDetails ultimaNexusIsolatedFlywayDatabase(final Environment environment) {

            final String jdbcUrl = isolatedJdbcUrl(environment);

            return new FlywayConnectionDetails() {

                @Override
                public String getJdbcUrl() {

                    return jdbcUrl;
                }

                @Override
                public String getUsername() {

                    return CONTAINER.getUsername();
                }

                @Override
                public String getPassword() {

                    return CONTAINER.getPassword();
                }
            };
        }
    }

    /**
     * Redirects R2DBC to the same per-application database the data source
     * and the migration runner use.
     *
     * <p>
     * A reactive application reads its data over R2DBC while its schema is
     * still applied over JDBC, so the two must name the same database. Left
     * to {@link ServiceConnection} alone, R2DBC would reach the container's
     * default database while the migration ran against this application's
     * own one, and every query would fail with a missing relation against a
     * schema that had, in fact, been built.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @ConditionalOnClass(R2dbcConnectionDetails.class)
    public static class R2dbcIsolatedDatabaseTestConfig {

        /**
         * Points R2DBC at the application's own database.
         *
         * @param  environment the environment the application name is read
         *                     from.
         * @return             the connection details pointing at this
         *                     application's own database.
         */
        @Bean
        public R2dbcConnectionDetails ultimaNexusIsolatedR2dbcDatabase(final Environment environment) {

            final ConnectionFactoryOptions options = ConnectionFactoryOptions.builder()
                .option(ConnectionFactoryOptions.DRIVER, "postgresql")
                .option(ConnectionFactoryOptions.HOST, CONTAINER.getHost())
                .option(ConnectionFactoryOptions.PORT, CONTAINER.getFirstMappedPort())
                .option(ConnectionFactoryOptions.DATABASE, isolatedDatabaseName(environment))
                .option(ConnectionFactoryOptions.USER, CONTAINER.getUsername())
                .option(ConnectionFactoryOptions.PASSWORD, CONTAINER.getPassword())
                .build();

            return () -> options;
        }
    }

    /**
     * Redirects Liquibase to the same per-application database the data
     * source uses, for the same reason as the Flyway override.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @ConditionalOnClass(LiquibaseConnectionDetails.class)
    public static class LiquibaseIsolatedDatabaseTestConfig {

        /**
         * Points Liquibase at the application's own database.
         *
         * @param  environment the environment the application name is read
         *                     from.
         * @return             the connection details pointing at this
         *                     application's own database.
         */
        @Bean
        public LiquibaseConnectionDetails ultimaNexusIsolatedLiquibaseDatabase(final Environment environment) {

            final String jdbcUrl = isolatedJdbcUrl(environment);

            return new LiquibaseConnectionDetails() {

                @Override
                public String getJdbcUrl() {

                    return jdbcUrl;
                }

                @Override
                public String getUsername() {

                    return CONTAINER.getUsername();
                }

                @Override
                public String getPassword() {

                    return CONTAINER.getPassword();
                }
            };
        }
    }
}
