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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Base class for E2E Spring endpoint performance benchmarks.
 *
 * <p>
 * Manages the Spring application context lifecycle within JMH
 * trials: boots the application in {@code @Setup(Level.Trial)}
 * and shuts it down in {@code @TearDown(Level.Trial)}. Provides a
 * {@link RestTestClient} bound to the running server for HTTP
 * benchmarks.
 * </p>
 *
 * <p>
 * The benchmark is stack-neutral: {@code bindToServer()} drives the
 * application over real HTTP rather than through a servlet container, so
 * the same benchmark measures a blocking MVC application and a
 * non-blocking WebFlux one without change. Both the JDBC and the R2DBC
 * connection properties are supplied at boot, and the context path is read
 * from whichever key the running stack uses, so neither stack needs a
 * bespoke base class.
 * </p>
 *
 * <p>
 * Subclasses must supply the application class and can override
 * {@link #getExtraApplicationArgs()} for custom arguments,
 * {@link #getDefaultRequestHeaders(Environment)} for headers every
 * request carries (the tenant of a tenant-scoped entity, say) and
 * {@link #afterContextStarted(ConfigurableApplicationContext)}
 * for data seeding.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * @Warmup(iterations = 3, time = 2)
 * @Measurement(iterations = 5, time = 2)
 * @Fork(1)
 * public class MyEndpointPT extends AbstractSpringEndpointBenchmark {
 *
 *     @Override
 *     protected Class<?> getApplicationClass() {
 *
 *         return MyApplication.class;
 *     }
 *
 *     @Override
 *     protected void afterContextStarted(ConfigurableApplicationContext ctx) {
 *
 *         // Seed test data
 *     }
 *
 *     @Benchmark
 *     public void benchmarkEndpoint(Blackhole bh) {
 *
 *         bh.consume(getClient().get().uri("/api/items").exchange().expectStatus().isOk().expectBody().returnResult());
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    RestTestClient
 * @since  0.9.0
 */
public abstract class AbstractSpringEndpointBenchmark {

    /**
     * The default server port fallback.
     */
    private static final String DEFAULT_PORT = "8080";

    /**
     * The Spring profile a benchmark boots under when its class
     * declares no {@code @ActiveProfiles}.
     */
    private static final String DEFAULT_PROFILE = "test";

    /** Hours a benchmark token stays valid, longer than any benchmark runs. */
    private static final long TOKEN_LIFETIME_HOURS = 12L;

    /**
     * The Testcontainers PostgreSQL image used for the benchmark
     * database.
     */
    private static final String POSTGRES_IMAGE = "postgres:alpine";

    /**
     * The PostgreSQL container backing the benchmarked application.
     * Started once per JMH trial and bound to the application via
     * JDBC application arguments.
     */
    private final PostgreSQLContainer postgres = new PostgreSQLContainer(POSTGRES_IMAGE);

    /**
     * The Spring application context.
     */
    @Nullable
    private ConfigurableApplicationContext context;

    /**
     * The REST test client bound to the running server.
     */
    @Nullable
    private RestTestClient client;

    /**
     * Returns the Spring Boot application class to start.
     *
     * @return The application main class.
     */
    protected abstract Class<?> getApplicationClass();

    /**
     * Returns extra command-line arguments to append to the boot
     * arguments. The base always supplies the Spring profiles the
     * benchmark class declares with {@code @ActiveProfiles} (the
     * {@code test} profile when it declares none), a random server port, the managed PostgreSQL container's JDBC
     * coordinates and Vaadin production mode (a benchmark JVM is
     * headless and carries no dev server); override this to add
     * further arguments.
     *
     * @return Extra application arguments (empty by default).
     */
    protected String[] getExtraApplicationArgs() {

        return new String[0];
    }

    /**
     * Returns the configuration classes booted together with the application.
     *
     * <p>
     * A benchmark of a secured application, or of one that reads the tenant from the token, names
     * {@link SecuredFtTestConfig} here: it registers the decoder verifying the tokens of
     * {@link #benchmarkTokens()}, the same supported mechanism the functional suite imports, so the benchmark
     * authenticates instead of answering {@code 401} to every request.
     * </p>
     *
     * {@snippet :
     *
     * @Override
     * protected Class<?>[] getExtraConfigurations() {
     *
     *     return new Class<?>[] {
     *         SecuredFtTestConfig.class
     *     };
     * }
     * }
     *
     * @return the extra configuration classes (none by default)
     */
    protected Class<?>[] getExtraConfigurations() {

        return new Class<?>[0];
    }

    /**
     * Returns the factory minting the bearer tokens a benchmark of a secured application sends.
     *
     * <p>
     * Signed with the secret of {@link SecuredFtTestConfig}, whose decoder a secured benchmark registers through
     * {@link #getExtraConfigurations()}, so the application authenticates every request exactly as it does under the
     * functional suite. A token stays valid for twelve hours, longer than any benchmark runs.
     * </p>
     *
     * {@snippet :
     *
     * return Map.of("Authorization", "Bearer " + benchmarkTokens().mintForRoles("USER"));
     * }
     *
     * @return the token factory.
     */
    protected static JwtTestFactory benchmarkTokens() {

        return new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET, Duration.ofHours(TOKEN_LIFETIME_HOURS));
    }

    static Class<?>[] bootSources(final Class<?> applicationClass, final Class<?>... extraConfigurations) {

        final Class<?>[] sources = new Class<?>[extraConfigurations.length + 1];
        sources[0] = applicationClass;
        System.arraycopy(extraConfigurations, 0, sources, 1, extraConfigurations.length);
        return sources;
    }

    /**
     * Returns the headers every request of the benchmark carries, seeding
     * included, read once the application has started so a value may come
     * from its configuration. A benchmark of a {@code @TenantScoped} entity
     * returns the tenant header the application resolves its tenant from,
     * since its store refuses, or confines to no tenant, a request that names
     * none.
     *
     * {@snippet :
     *
     * @Override
     * protected Map<String, String> getDefaultRequestHeaders(final Environment environment) {
     *
     *     return Map.of(environment.getProperty("ultima-nexus.tenancy.header-name", "X-Tenant-Id"), "bench-tenant");
     * }
     * }
     *
     * @param  environment the started application's environment
     * @return             the header names and values (none by default)
     */
    protected Map<String, String> getDefaultRequestHeaders(final Environment environment) {

        return Map.of();
    }

    /**
     * Starts the managed PostgreSQL container, boots the Spring
     * application against it and binds a {@link RestTestClient} to
     * the running server. Called once per JMH trial.
     */
    @Setup(Level.Trial)
    public void startSpringContext() {

        postgres.start();
        context = SpringApplication.run(bootSources(getApplicationClass(), getExtraConfigurations()), bootArgs());
        final int port = Integer.parseInt(context.getEnvironment().getProperty("local.server.port", DEFAULT_PORT));
        final String contextPath = contextPathOf(context);
        client
            = boundClient("http://localhost:" + port + contextPath, getDefaultRequestHeaders(context.getEnvironment()));
        afterContextStarted(context);
    }

    /**
     * Shuts down the Spring application context and stops the
     * managed PostgreSQL container. Called once per JMH trial.
     * Embedded Tomcat daemon threads ({@code container-*},
     * {@code Catalina-utility-*}) may briefly outlive the context
     * due to a known Spring Boot timing limitation; use
     * {@code -Djmh.shutdownTimeout} to control how long JMH waits
     * before force-halting the forked VM.
     */
    @TearDown(Level.Trial)
    public void stopSpringContext() {

        if (context != null) {

            context.close();
        }
        postgres.stop();
    }

    /**
     * JUnit entry point running every benchmark declared by the concrete
     * class through JMH's {@link Runner}.
     *
     * <p>
     * Declared here rather than in each subclass so a benchmark class
     * cannot exist without a discoverable test: a JMH class with no JUnit
     * entry point compiles and passes the build while its benchmarks
     * never execute.
     * </p>
     *
     * @throws RunnerException if the benchmark run fails.
     * @throws IOException     if the result directory cannot be created.
     */
    @Test
    @DisplayName("Run endpoint benchmarks")
    void runBenchmarks() throws RunnerException, IOException {

        final String className = getClass().getSimpleName();
        final Path resultFile = Path.of("build/reports/jmh/" + className + ".json");
        final Path parent = resultFile.getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }
        final Options opt = new OptionsBuilder().include(className)
            .result(resultFile.toString())
            .resultFormat(ResultFormatType.JSON)
            .build();
        new Runner(opt).run();
    }

    // The context path lives under a different key per stack — server.servlet.context-path is a
    // servlet-container setting a WebFlux app never reads, and spring.webflux.base-path is its
    // reactive peer. Reading only one silently drops the prefix on the other stack, so every
    // request 404s against an app that sets it.
    static String contextPathOf(final ConfigurableApplicationContext applicationContext) {

        final String servletPath = applicationContext.getEnvironment().getProperty("server.servlet.context-path", "");

        if (!servletPath.isEmpty()) {

            return servletPath;
        }
        return applicationContext.getEnvironment().getProperty("spring.webflux.base-path", "");
    }

    static RestTestClient boundClient(final String baseUrl, final Map<String, String> defaultHeaders) {

        final RestTestClient.Builder<?> builder = RestTestClient.bindToServer().baseUrl(baseUrl);
        defaultHeaders.forEach(builder::defaultHeader);
        return builder.build();
    }

    // Testcontainers hands back a JDBC URL; the reactive driver needs the same coordinates under
    // the r2dbc scheme, which it does not derive on its own.
    static String r2dbcUrl(final String host, final int port, final String database) {

        return "r2dbc:postgresql://" + host + ':' + port + '/' + database;
    }

    // SpringApplication.run never reads @ActiveProfiles — it is a TestContext annotation, and a
    // benchmark boots outside the TestContext. Reading it here keeps a generated benchmark on the
    // same profiles as the functional suite generated from the same settings. JMH runs a generated
    // subclass, so the lookup searches the class hierarchy.
    static List<String> activeProfilesOf(final Class<?> benchmarkClass) {

        final ActiveProfiles declared
            = AnnotatedElementUtils.findMergedAnnotation(benchmarkClass, ActiveProfiles.class);

        if (declared == null) {

            return List.of(DEFAULT_PROFILE);
        }
        return List.of(declared.profiles());
    }

    private String[] bootArgs() {

        final List<String> args = new ArrayList<>();
        final List<String> profiles = activeProfilesOf(getClass());

        if (!profiles.isEmpty()) {

            args.add("--spring.profiles.active=" + String.join(",", profiles));
        }
        args.add("--server.port=0");
        args.add("--spring.datasource.url=" + postgres.getJdbcUrl());
        args.add("--spring.datasource.username=" + postgres.getUsername());
        args.add("--spring.datasource.password=" + postgres.getPassword());
        // Both property sets are supplied because the benchmark boots the application as-is and
        // cannot know which stack it is: a blocking app binds the datasource and ignores the r2dbc
        // block, a WebFlux app does the reverse, and an app whose migrations run over JDBC while
        // its repositories are reactive needs both at once. An unread property is inert.
        args.add("--spring.r2dbc.url="
            + r2dbcUrl(postgres.getHost(), postgres.getFirstMappedPort(), postgres.getDatabaseName()));
        args.add("--spring.r2dbc.username=" + postgres.getUsername());
        args.add("--spring.r2dbc.password=" + postgres.getPassword());
        // A benchmark forks a headless JVM with no frontend toolchain on it. Vaadin's development
        // mode would start its dev server and demand the vaadin-dev-server artifact, which a
        // benchmark runtime never carries; production mode serves the pre-built bundle instead.
        // Harmless for an application without a frontend, which ignores the property.
        args.add("--vaadin.productionMode=true");
        args.addAll(List.of(getExtraApplicationArgs()));
        return args.toArray(new String[0]);
    }

    /**
     * Returns the {@link RestTestClient} bound to the running
     * server.
     *
     * @return The REST test client.
     */
    protected RestTestClient getClient() {

        if (client == null) {

            throw new IllegalStateException("Client not initialized");
        }
        return client;
    }

    /**
     * Returns the Spring application context.
     *
     * @return The application context.
     */
    protected ConfigurableApplicationContext getContext() {

        if (context == null) {

            throw new IllegalStateException("Context not initialized");
        }
        return context;
    }

    /**
     * Hook invoked after the Spring context has started.
     * Override to seed test data or perform additional setup.
     *
     * @param ctx The running application context.
     */
    @SuppressWarnings("PMD.EmptyMethodInAbstractClassShouldBeAbstract")
    protected void afterContextStarted(final ConfigurableApplicationContext ctx) {

        // No-op by default
    }
}
