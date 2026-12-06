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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder.EntityEmbeddables;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder.TestDataBuilderEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.FrontendTestCollector;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.PageTestCollector;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.ApplicationFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.EntityFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.EntityGraphQlFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.FtCapabilityConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.JooqSeeding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.ReadSidePlans;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.IntegrationTestCollector;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance.PerformanceTestCollector;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit.UnitTestCollector;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Dispatches per-entity test emission across the unit, integration,
 * functional, performance and builder tiers.
 *
 * <p>
 * The orchestrator owns:
 * </p>
 * <ul>
 * <li><strong>Suite gating</strong> — each suite's emitter is only
 * called when both the user-facing toggle on
 * {@link GenerateTestsConfig} is on AND the structural surface
 * detector reports at least one applicable method.</li>
 * <li><strong>Escape-hatch detection</strong> — every emitted file
 * is first probed with
 * {@link EscapeHatchDetector#exists(String, String, SourceEnvironment)};
 * if a hand-authored override is found the emission is skipped
 * and the user is notified.</li>
 * <li><strong>Writing</strong> — generated files go through
 * {@link dev.daymor.ultimanexus.jvm.processor.source.SourceOutput#write(com.squareup.javapoet.JavaFile, dev.daymor.ultimanexus.jvm.processor.source.SourceElement)},
 * so the same suites are emitted whatever language the entity is
 * declared in.</li>
 * </ul>
 *
 * <p>
 * The orchestrator is intentionally a thin sequencer. Each emitter
 * is a value-object stateless factory: the orchestrator calls
 * {@code emit(...)} and writes the returned {@link JavaFile}
 * verbatim. This keeps the dispatch logic free of any per-suite
 * special cases.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public final class TestSuiteEmissionOrchestrator {

    /** The processor name stamped into {@code @Generated}. */
    private final String processorName;

    /** The application types of the current round, used to detect hand-written routes. */
    private final List<SourceType> roundTypes;

    /** The neutral view of {@link #env}, so resolvers read the declaration language-independently. */
    private final SourceEnvironment environment;

    /** Writes each generated file unless a hand-authored class already claims its name. */
    private final GeneratedTestWriter writer;

    /** The vendor extensions the entity generator applies, so the suites read each entity as it does. */
    private final EntityGenerationExtensions extensions;

    /** The round's declarations read as the entity generator reads them, a suite resolves other entities from. */
    private final RoundDeclarations round;

    /**
     * Creates a new orchestrator bound to a processing environment.
     *
     * @param environment   the source environment
     * @param processorName the canonical name of the owning
     *                      processor — stamped into the
     *                      {@code @Generated(value)} of each
     *                      emitted file
     * @param filterWriter  the round-spanning SpotBugs filter writer
     *                      the owning processor flushes when
     *                      processing is over
     * @param roundTypes    the application types of the current round
     * @param extensions    the vendor extensions discovered on the
     *                      processor path
     */
    public TestSuiteEmissionOrchestrator(
        final SourceEnvironment environment, final String processorName, final SpotBugsFilterWriter filterWriter,
        final List<? extends SourceType> roundTypes, final EntityGenerationExtensions extensions) {

        this.environment = Objects.requireNonNull(environment, "environment");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.roundTypes = List.copyOf(roundTypes);
        this.writer = new GeneratedTestWriter(environment, filterWriter);
        this.extensions = Objects.requireNonNull(extensions, "extensions");
        this.round = new RoundDeclarations(this.roundTypes, environment, extensions);
    }

    /**
     * Emits every gated suite for a single entity.
     *
     * @param element            the entity's source element (for
     *                           diagnostics and originating-element
     *                           tracking)
     * @param metadata           the resolved entity metadata
     * @param queryConfig        the resolved {@code @Queryable} block
     * @param bulkConfig         the resolved {@code @Bulk} block
     * @param config             the resolved {@code @GenerateTests}
     *                           block
     * @param versioningStrategy the application-wide versioning
     *                           strategy resolved from
     *                           {@code @ApiInfo(versioning = ...)}
     * @param applicationClass   the resolved boot-application class
     *                           the generated performance benchmark
     *                           starts, or {@code null} when none
     *                           could be resolved
     */
    public void emit(
        final SourceType element, final EntityMetadata metadata, final QueryConfig queryConfig,
        final BulkConfig bulkConfig, final GenerateTestsConfig config, final String versioningStrategy,
        @Nullable final ClassName applicationClass) {

        if (!config.anyEnabled()) {

            return;
        }
        final EntityTestInputs inputs = EntityTestInputs.resolve(element, metadata, queryConfig, bulkConfig,
            versioningStrategy, environment, roundTypes);
        final List<JavaFile> files = collectFiles(element, metadata, queryConfig, config, inputs, applicationClass);

        for (final JavaFile file: files) {

            writer.writeIfNoEscape(file, element);
        }
    }

    /**
     * Emits the functional tests of a {@code @GeneratePage} declaration, and
     * reports whether the declaration was a page.
     *
     * <p>
     * A declared page binds to no entity, so only its rendering is tested: the
     * Vaadin view browserless and the htmx route over HTTP, each for the backends
     * the declaration targets. Any other declaration is left to the entity path.
     * </p>
     *
     * {@snippet :
     *
     * if (!orchestrator.emitIfPage(type, config)) {
     *
     *     // resolve the entity and emit its suites
     * }
     * }
     *
     * @param  element the declaration carrying {@code @GenerateTests}
     * @param  config  the resolved {@code @GenerateTests} block
     * @return         {@code true} when the declaration is a page and its tests
     *                 were emitted
     */
    public boolean emitIfPage(final SourceType element, final GenerateTestsConfig config) {

        if (!PageTestCollector.isPage(element)) {

            return false;
        }

        for (final JavaFile file: PageTestCollector.collect(element, config, processorName, roundTypes,
            TenantResolverOption.from(environment.options()))) {

            writer.writeIfNoEscape(file, element);
        }
        return true;
    }

    /**
     * Emits the application-scoped test suite for a type carrying
     * {@code @GenerateApplication}.
     *
     * <p>
     * The actuator endpoints ({@code /actuator/health},
     * {@code /actuator/info}) are global, so they are tested once for
     * the application rather than once per entity. Only the functional
     * tier participates — there is no unit / integration / performance
     * counterpart for the actuator surface.
     * </p>
     *
     * @param appElement the application type element
     * @param config     the resolved {@code @GenerateTests} block
     */
    public void emitApplicationScoped(final SourceType appElement, final GenerateTestsConfig config) {

        if (!config.functional()) {

            return;
        }
        final JavaFile file = ApplicationFunctionalTestEmitter.emit(appElement,
            SuiteWebStack.servingApplication(appElement, roundTypes, environment), processorName, config.profile(),
            environment);
        writer.writeIfNoEscape(file, appElement);
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private List<JavaFile> collectFiles(
        final SourceType element, final EntityMetadata metadata, final QueryConfig queryConfig,
        final GenerateTestsConfig config, final EntityTestInputs inputs, @Nullable final ClassName applicationClass) {

        final List<JavaFile> files = new ArrayList<>();

        // A frontend-only entity (a @GenerateClient / @GenerateFrontend app with no @GenerateStack) emits
        // its wire records, typed client and views but no domain entity, mapper, specification, validator,
        // repository, service or controller. Every backend tier — data builder, unit, integration,
        // functional, performance — targets one of those absent artefacts, so only the frontend tier
        // applies; its suite mirrors exactly what the frontend-only application generates.
        if (!FrontendOnlyTestDetector.isFrontendOnly(element)) {

            collectBuilderFiles(files, element, metadata, config, inputs.keyShapes());
            UnitTestCollector.collect(files, element, metadata, queryConfig, config, processorName);
            IntegrationTestCollector.collect(files, element, metadata, queryConfig, config, inputs.flags(),
                inputs.keyShapes().persistenceKey(), processorName);
            collectFunctionalFiles(files, element, metadata, queryConfig, config, inputs);
            TransportFunctionalTestCollector.collect(files, element, metadata, config, processorName, round);
            collectGraphQlFunctionalFile(files, metadata, queryConfig, config, inputs);
            PerformanceTestCollector.collect(files, metadata, queryConfig, config, inputs.flags(), processorName,
                environment, inputs.securityRoles(), applicationClass);
        }
        FrontendTestCollector.collect(files, element, metadata, config, processorName, roundTypes,
            inputs.securityRoles(), JooqTablesPackage.resolve(environment.options(), metadata.packageName()));
        return files;
    }

    private void collectBuilderFiles(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final GenerateTestsConfig config, final TestKeyShapeResolver.KeyShapes keyShapes) {

        if (!config.dataBuilder()) {

            return;
        }
        addIfNonNull(files, TestDataBuilderEmitter.emit(metadata, processorName, keyShapes.persistenceKey(),
            EntityEmbeddables.of(element, metadata, environment, extensions)));
    }

    private void collectGraphQlFunctionalFile(
        final List<JavaFile> files, final EntityMetadata metadata, final QueryConfig queryConfig,
        final GenerateTestsConfig config, final EntityTestInputs inputs) {

        if (config.functional()) {

            addIfNonNull(files, EntityGraphQlFunctionalTestEmitter.emit(metadata, queryConfig, processorName,
                config.profile(), inputs.securityRoles()));
        }
    }

    private void collectFunctionalFiles(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final QueryConfig queryConfig, final GenerateTestsConfig config, final EntityTestInputs inputs) {

        if (!config.functional() || !drivenOverHttp(metadata) || !inputs.flags().hasAnyFunctionalSurface()) {

            return;
        }
        final ReadSidePlans plans = ReadSidePlans.resolve(element, metadata, queryConfig, environment, round);
        final FtCapabilityConfigs capabilities = FtCapabilityConfigs.resolve(element, environment,
            inputs.filterRequiredPolicy(), metadata.adapterPlan().hasReactiveRestInput());
        addIfNonNull(files,
            EntityFunctionalTestEmitter.emit(metadata, inputs.flags(), queryConfig, processorName, config.profile(),
                inputs.securityRoles(), plans, inputs.keyShapes().compositeKey(), inputs.keyShapes().stronglyTypedKey(),
                inputs.asyncConfig(), capabilities,
                new JooqSeeding(JooqTablesPackage.resolve(environment.options(), metadata.packageName()),
                    seedEntityMapper(metadata, element))));
    }

    /**
     * Returns the entity mapper a jOOQ- or Spring Data JDBC-seeded functional
     * test needs to turn the test-data builder's entity into the domain model
     * its output port accepts, or {@code null} when no mapping applies —
     * the entity is persisted by neither, or its model and entity are one
     * type.
     *
     * <p>
     * The test metadata's own typology models only whether the request
     * type carries an id, so the domain/mapper pair is resolved from
     * the entity's declarations through the shared factory — the same
     * authority the application generator uses, rather than a second
     * copy of the naming rules.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @param  element  the entity source element.
     * @return          the mapper type, or {@code null}.
     */
    private static @Nullable ClassName seedEntityMapper(final EntityMetadata metadata, final SourceType element) {

        if (!metadata.adapterPlan().hasJooqOutput() && !metadata.adapterPlan().hasJdbcOutput()) {

            return null;
        }
        final DtoTypology typology
            = DtoTypologyFactory.forSource(element, element.className().packageName(), element.simpleName());
        final ClassName entityType = metadata.entityTypeName();

        if (entityType.equals(typology.domainTypeOr(entityType))) {

            return null;
        }
        return typology.entityMapperType();
    }

    /**
     * Returns whether the generated functional test has an HTTP endpoint to exercise.
     *
     * <p>
     * The test drives the entity through the framework's stack-neutral test client, which speaks to
     * a blocking and a reactive server alike — so either kind of REST controller can be exercised.
     * Naming a non-REST input transport — a command, a message listener — replaces the conventional
     * REST default, and the application then publishes no controller at all for a test to call.
     * </p>
     *
     * @param  metadata the resolved entity metadata
     * @return          {@code true} when a REST controller, blocking or reactive, is generated
     */
    private static boolean drivenOverHttp(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasRestInput() || metadata.adapterPlan().hasReactiveRestInput();
    }

    private static void addIfNonNull(final List<JavaFile> files, @Nullable final JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
