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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enables test class generation for the annotated entity record.
 *
 * <p>
 * Bare {@code @GenerateTests} generates unit, integration and
 * functional test classes that {@code implements} the framework's
 * own template-method test interfaces (the {@code *Contract},
 * {@code *Test} and {@code FT*Test} interfaces shipped under
 * {@code test/}). Each generated suite delegates assertion logic to
 * those interfaces and only supplies the template-method hooks
 * (base path, seed dataset, expected response shape, etc.) the
 * interfaces require.
 * </p>
 *
 * <p>
 * Suite generation is fine-grained — a single boolean per tier toggles
 * the matching suite on or off. Surface detection is structural: only
 * tests whose preconditions are actually present in the generated
 * controller (PATCH only when {@code @Patch} is declared, bulk only
 * when {@code @Bulk} is declared, etc.) are emitted. Suites that
 * would have no methods are not written.
 * </p>
 *
 * <p>
 * Placed on the class carrying {@code @GenerateApplication}, it sets the
 * defaults for every entity of that application. An entity still opts in
 * with its own {@code @GenerateTests}, and each member it writes — a tier
 * flag or a single {@link TestProfile} member — overrides the application's
 * value for that member only.
 * </p>
 *
 * <p>
 * Placed on a {@code @GeneratePage} declaration, it generates the page's
 * rendering tests instead: a page binds to no entity, so it has no CRUD suite,
 * and {@code frontendRender} / {@code frontendFullstack} select the Vaadin
 * browserless test and the htmx test over HTTP for the backends the page
 * targets.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateTests
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Disable performance tests, keep everything else:
 * @GenerateStack
 * @GenerateTests(performance = false)
 * public record Department(@Nullable UUID id, String title) {}
 *
 * // Tag everything and reuse the Testcontainers Postgres instance:
 * @GenerateStack
 * @GenerateTests(profile = @TestProfile(junitTags = "fast", reuseTestcontainer = true))
 * public record Employee(@Nullable UUID id, String firstName, String lastName) {}
 *
 * // Generate the frontend views and only their fast logic tests:
 * @GenerateStack
 * @GenerateFrontend
 * @GenerateTests(frontendRender = false, frontendFullstack = false)
 * public record Note(@Nullable UUID id, String title, String body) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    TestProfile
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateTests {

    /**
     * Whether to generate unit tests (mappers, specifications,
     * validators).
     *
     * @return {@code true} to generate UTs (default {@code true})
     */
    boolean unit() default true;

    /**
     * Whether to generate integration tests (repository, service
     * and MVC controller slice tests).
     *
     * @return {@code true} to generate ITs (default {@code true})
     */
    boolean integration() default true;

    /**
     * Whether to generate functional tests (full HTTP stack via
     * Testcontainers Postgres).
     *
     * @return {@code true} to generate FTs (default {@code true})
     */
    boolean functional() default true;

    /**
     * Whether to generate a fluent test data builder
     * ({@code {Entity}TestDataBuilder.a{Entity}().with...().build()}).
     *
     * @return {@code true} to generate a builder (default
     *         {@code true})
     */
    boolean dataBuilder() default true;

    /**
     * Whether to generate frontend-logic unit tests. These exercise
     * the generated {@code {Entity}FrontendDataAccessor} binding, the
     * derived route, the selected rendering backends, and the form
     * write-path field coercion in isolation — no Spring context.
     *
     * <p>
     * Emitted only when the entity also carries
     * {@code @GenerateFrontend}. This is the presentation-independent
     * <em>logic</em> half of the generated frontend: the part fully
     * derivable from the model.
     * </p>
     *
     * @return {@code true} to generate frontend-logic UTs (default
     *         {@code true})
     */
    boolean frontendLogic() default true;

    /**
     * Whether to generate frontend-render tests. These render the
     * generated views against a slice context: the htmx controller is
     * driven over {@code MockMvc} and asserted on its returned HTML,
     * and each Vaadin view is navigated, its components located, its
     * form filled, and its save asserted through the browserless
     * UI-unit harness.
     *
     * <p>
     * Emitted only when the entity also carries
     * {@code @GenerateFrontend} and selects the Vaadin backend over
     * the default in-process binding. This is the <em>presentation</em>
     * half — it proves the rendering backend the model selects. A
     * client-bound frontend is skipped, since its render path reaches a
     * remote backend the in-process test cannot stand up.
     * </p>
     *
     * @return {@code true} to generate frontend-render tests (default
     *         {@code true})
     */
    boolean frontendRender() default true;

    /**
     * Whether to generate the frontend full-stack functional test.
     * This drives the generated views end-to-end against a running
     * application over Testcontainers Postgres: an htmx form create
     * renders the persisted row in the list, and the Vaadin view reads
     * and deletes real data through its client-or-service binding.
     *
     * <p>
     * Emitted only when the entity also carries
     * {@code @GenerateFrontend} over the default in-process binding. A
     * client-bound frontend is skipped, since its create-and-list path
     * reaches a remote backend the in-process test cannot stand up.
     * </p>
     *
     * @return {@code true} to generate the frontend full-stack FT
     *         (default {@code true})
     */
    boolean frontendFullstack() default true;

    /**
     * Whether to generate JMH micro-benchmarks. Opt-in by default
     * because JMH suites are an order of magnitude slower than
     * functional tests and the user usually wants to choose which
     * operations to benchmark for their workload.
     *
     * @return {@code true} to generate PTs (default {@code false})
     */
    boolean performance() default false;

    /**
     * Nested tuning knobs for the generated suites (JUnit tags,
     * parallel execution, JMH fork / warmup / measurement counts).
     * Default values match the framework's own
     * {@code ./gradlew allTest} configuration so generated tests
     * behave identically to hand-written tests.
     *
     * @return the test-suite profile (default values of
     *         {@link TestProfile})
     */
    TestProfile profile() default @TestProfile;
}
