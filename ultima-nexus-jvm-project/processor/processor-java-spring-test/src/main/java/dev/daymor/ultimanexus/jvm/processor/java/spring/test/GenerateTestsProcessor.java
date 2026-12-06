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
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.SourceBulkConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationshipResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance.PerformanceApplicationClassResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor for {@code @GenerateTests}.
 *
 * <p>
 * Resolves a minimal entity metadata view from the annotated type
 * (sourced from {@code @GenerateStack} when present, defaults
 * otherwise), detects the structural controller surface, and
 * dispatches to the per-tier emitters via
 * {@link TestSuiteEmissionOrchestrator}.
 * </p>
 *
 * <p>
 * The processor follows the same lifecycle pattern as
 * {@code ApplicationProcessor} and {@code StackProcessor}: it
 * filters out generated types via {@link ElementInspector}, skips
 * entities without a resolvable metadata view, and quietly produces
 * nothing when the structural surface is empty.
 * </p>
 *
 * <p>
 * When {@code @GenerateTests} is present on a type that lacks
 * {@code @GenerateStack}, the processor emits a single
 * {@link Diagnostic.Kind#WARNING} explaining that only the entity
 * test-data builder will be generated (the other tiers need a
 * resolved CRUD surface).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public final class GenerateTestsProcessor extends AbstractProcessor {

    /** SpotBugs filter base name owning the generated test-class exemptions. */
    private static final String FILTER_BASE_NAME = "generate-tests";

    /**
     * Round-spanning SpotBugs filter writer. The generated test
     * classes live in the consumer's main annotation-processor output,
     * so SpotBugs' main analysis scans their test-base getters and
     * flags {@code EI_EXPOSE_REP}; this filter exempts them.
     */
    private final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(FILTER_BASE_NAME);

    /**
     * Vendor extensions discovered on the processor path during
     * {@link #init}. The generated tests must see an entity exactly as the
     * entity generator does, so a user-declared {@code @Embeddable} is not
     * mistaken for a value the entity generator wraps.
     */
    private EntityGenerationExtensions extensionRegistry = EntityGenerationExtensions.empty();

    /** Whether the tenant-resolver option names a resolver; read once in {@link #init}. */
    private boolean tenantResolverDeclared;

    // The extensions ship beside this processor on the annotation-processor path, which is this class's
    // loader; the thread context loader is javac's and cannot see them.
    @SuppressWarnings("PMD.UseProperClassLoader")
    @Override
    public void init(final ProcessingEnvironment processingEnvironment) {

        super.init(processingEnvironment);
        extensionRegistry = EntityGenerationExtensions.load(GenerateTestsProcessor.class.getClassLoader());
        tenantResolverDeclared = declaresTenantResolver();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return Set.of(TriggeredTypes.ANY_ANNOTATION);
    }

    @Override
    public Set<String> getSupportedOptions() {

        return Set.of(PersistPhase.OPTION, DefaultPersistence.OPTION, JooqTablesPackage.OPTION,
            PerformanceApplicationClassResolver.APPLICATION_CLASS_OPTION, TenantResolverOption.OPTION);
    }

    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        // A migrations-phase compile exists only to harvest the schema the entity processor emits.
        // Generating the test suites there would emit sources referencing a stack that phase never
        // produces, so javac reports resolution errors for code nothing in that phase consumes.
        if (PersistPhase.from(processingEnv.getOptions()) == PersistPhase.MIGRATIONS) {

            return false;
        }
        final TypeElement annotationType
            = processingEnv.getElementUtils().getTypeElement(GenerateTestsConfig.ANNOTATION_FQN);

        if (annotationType == null || !tenantResolverDeclared) {

            return false;
        }
        // The javac elements are wrapped once, here at the front-end boundary: everything downstream
        // reads the neutral declaration, so the same generators serve any source language.
        final SourceEnvironment environment = new JavacSourceEnvironment(processingEnv);
        final List<SourceType> roundTypes = JavacSourceType.wrapAll(roundTypeElements(roundEnv));
        final TestSuiteEmissionOrchestrator orchestrator = new TestSuiteEmissionOrchestrator(environment,
            getClass().getCanonicalName(), filterWriter, roundTypes, extensionRegistry);
        final List<SourceType> roundEntities = JavacSourceType
            .wrapAll(TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(), annotationType))
            .stream()
            .filter(type -> !ElementInspector.isGenerated(type))
            .toList();
        final SourceInverseRelationshipResolver inverseResolver
            = SourceInverseRelationshipResolver.scan(roundEntities, extensionRegistry);

        for (final SourceType typeElement: roundEntities) {

            processOne(typeElement, orchestrator, inverseResolver, roundTypes, environment);
        }

        if (roundEnv.processingOver()) {

            filterWriter.writeIfNotEmpty(environment);
        }
        return false;
    }

    private void processOne(
        final SourceType typeElement, final TestSuiteEmissionOrchestrator orchestrator,
        final SourceInverseRelationshipResolver inverseResolver, final List<SourceType> roundTypes,
        final SourceEnvironment environment) {

        if (typeElement.hasAnnotation(GenerateApplicationLocator.GENERATE_APPLICATION_FQN)) {

            final GenerateTestsConfig applicationConfig = GenerateTestsConfig.resolve(typeElement);

            if (applicationConfig.anyEnabled()) {

                orchestrator.emitApplicationScoped(typeElement, applicationConfig);
            }
            return;
        }
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(typeElement, roundTypes);

        // A declared page is not an entity: it has no CRUD surface to resolve, only its rendering to test.
        if (config.anyEnabled() && !orchestrator.emitIfPage(typeElement, config)) {

            processEntity(typeElement, config, orchestrator, inverseResolver, roundTypes, environment);
        }
    }

    private void processEntity(
        final SourceType typeElement, final GenerateTestsConfig config,
        final TestSuiteEmissionOrchestrator orchestrator, final SourceInverseRelationshipResolver inverseResolver,
        final List<SourceType> roundTypes, final SourceEnvironment environment) {

        if (TestEntityMetadataResolver.isInheritanceChild(typeElement)) {

            noteSkippedChild(typeElement, environment);
            return;
        }
        final EntityMetadata metadata = TestEntityMetadataResolver.resolve(typeElement, environment, extensionRegistry);

        if (metadata == null) {

            warnMissingCrud(typeElement, environment);
            return;
        }
        final QueryConfig queryConfig
            = TestEntityMetadataResolver.resolveQuery(typeElement, metadata, inverseResolver, extensionRegistry);
        final BulkConfig bulkConfig = SourceBulkConfigResolver.resolve(typeElement, environment);
        final ClassName applicationClass
            = PerformanceApplicationClassResolver.resolve(typeElement, roundTypes, environment.options());
        final String versioningStrategy = TestVersioningStrategyResolver.resolve(typeElement, roundTypes);

        if (config.functional() && UnseedableRows.reported(typeElement, metadata, environment)) {

            return;
        }
        orchestrator.emit(typeElement, metadata, queryConfig, bulkConfig, config, versioningStrategy, applicationClass);
    }

    // Every suite names its tenant the way the option says, so a value naming no resolver fails the
    // compilation once, here, instead of generating suites for a guess.
    private boolean declaresTenantResolver() {

        try {

            TenantResolverOption.from(processingEnv.getOptions());
            return true;
        } catch (final IllegalArgumentException invalid) {

            processingEnv.getMessager().printError(invalid.getMessage());
            return false;
        }
    }

    private static List<TypeElement> roundTypeElements(final RoundEnvironment roundEnv) {

        final List<TypeElement> types = new ArrayList<>();

        for (final Element element: roundEnv.getRootElements()) {

            if (element instanceof final TypeElement typeElement) {

                types.add(typeElement);
            }
        }
        return types;
    }

    private static void warnMissingCrud(final SourceType typeElement, final SourceEnvironment environment) {

        environment.note(
            "@GenerateTests requires @GenerateStack (or @GenerateApplication) on the same type to resolve the CRUD"
                + " surface. Only the {Entity}TestDataBuilder will be considered.",
            typeElement);
    }

    private static void noteSkippedChild(final SourceType typeElement, final SourceEnvironment environment) {

        environment.note("@GenerateTests skipped for inheritance-child entity — the framework emits no per-child"
            + " controller / repository / service, so no per-child test classes can be generated."
            + " Tests against the inheritance hierarchy belong on the parent entity.", typeElement);
    }
}
