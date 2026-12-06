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

package dev.daymor.ultimanexus.jvm.processor.kotlin.stack

import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfigResolver
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.bulk.SourceBulkConfigResolver
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfigResolver
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyReader
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.projection.SourceProjectionConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceQueryConfigResolver
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceReader
import dev.daymor.ultimanexus.jvm.processor.common.resolve.BundleRetention
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirectiveReader
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfigReader
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSchemaWriter
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcProtoWriter
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder
import dev.daymor.ultimanexus.jvm.processor.common.filter.PmdFilterWriter
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar
import dev.daymor.ultimanexus.jvm.processor.common.querying.InverseConflictMessage
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationshipResolver
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.SchedulableActions
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.CheckedEntity
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.DeleteEventWarning
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntityChecks
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EmissionOptions
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntitySchemaArtefacts
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.FrontendIndexWriter
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.OperationOptions
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.PatchRequestMembers
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.PolicyOptions
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackFrontEnd
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackGenerationOrchestrator
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackPreconditions
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance.PerformanceApplicationClassResolver
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestEntityMetadataResolver
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestSuiteEmissionOrchestrator
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestVersioningStrategyResolver
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Generates the CRUD stack for Kotlin declarations annotated
 * `@GenerateStack`.
 *
 * This is the Kotlin peer of the javac annotation processor, and it is only a
 * front end: it reads Kotlin symbols into the language-neutral
 * [dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata] and hands that
 * to the same generators the Java path uses. A Kotlin class and an equivalent
 * Java record therefore generate the same stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinStackProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files and reports diagnostics through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    /** The base name every static-analysis filter fragment this processor writes is derived from. */
    private val filterBaseName = "kotlin-stack"

    /** Exempts the generated stack from the false positives its shape provokes. */
    private val filterWriter = SpotBugsFilterWriter(filterBaseName)

    /** Exempts the generated stack from the PMD rules its shape provokes. */
    private val pmdFilterWriter = PmdFilterWriter(filterBaseName)

    /** Accumulates the once-per-app frontend landing index. */
    private val frontendIndexWriter = FrontendIndexWriter(javaClass.canonicalName)

    /**
     * The persistence-backend extensions contributing the framework-injected columns, the
     * annotations a generated entity carries, and the detections a backend infers from a
     * declaration. They are discovered from the processor's own classpath so a Kotlin-authored
     * entity resolves the same backend contributions a Java-authored one does.
     */
    private val extensions = EntityGenerationExtensions.load(javaClass.classLoader)

    /**
     * The schema documentation, migration tables, and schema check every generated entity
     * contributes to. KSP hands every processor of a run the same code generator, so keying the
     * migration on it shares one migration — and one schema check — with the application processor.
     */
    private val schemaArtefacts = EntitySchemaArtefacts(
        "schema-$filterBaseName",
        MigrationRegistrar.forCompilation(environment.codeGenerator, environment.options),
        extensions,
    )

    /** Emits the generated stack from resolved metadata. */
    private val orchestrator =
        StackGenerationOrchestrator(
            extensions.resolveIdentityMethodBuilder() ?: DefaultIdentityMethodBuilder(),
            javaClass.canonicalName,
            extensions,
        )

    /**
     * The environment from the most recent round, kept so the end-of-processing flush can reach the
     * code generator. KSP calls `finish()` without a `Resolver`, and an aggregate artefact is written
     * by path with no originating declaration, so nothing the flush needs is round-specific.
     */
    private var lastEnvironment: KspSourceEnvironment? = null

    /**
     * This round's response records, resolved before any record is written.
     *
     * A to-one response component names the related entity's response record, and that entity's own
     * DTOs may be generated later in the same round.
     */
    private var relatedResponseTypes: RelatedResponseTypes = RelatedResponseTypes.empty()

    /** Finds the declarations a trigger applies to, directly or through a bundle. */
    private val bundledSymbols = BundledSymbols()

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        lastEnvironment = sourceEnvironment
        BundleRetention.report(
            BundledSymbols.newClassDeclarations(resolver).filter { it.classKind == ClassKind.ANNOTATION_CLASS }
                .map { KspSourceType(it) }.toList(),
            sourceEnvironment,
        )
        val deferred = mutableListOf<KSAnnotated>()
        val ready = mutableListOf<KSClassDeclaration>()

        bundledSymbols.annotatedWith(resolver, sourceEnvironment, KotlinEntityMetadataReader.STACK_ANNOTATION)
            .forEach { declaration ->
                if (declaration.isResolvable()) {
                    ready.add(declaration)
                } else {
                    deferred.add(declaration)
                }
            }
        val roundTypes = ready.map { KspSourceType(it) }
        relatedResponseTypes = RelatedResponseTypes.scan(roundTypes)
        val inverseResolver = SourceInverseRelationshipResolver.scan(roundTypes, extensions)

        for (conflict in inverseResolver.conflicts()) {
            sourceEnvironment.error(InverseConflictMessage.of(conflict), conflict.ownerSource())
        }
        for (type in roundTypes) {
            filterWriter.addClass(type)
            generate(type, sourceEnvironment, inverseResolver)
        }
        emitTests(roundTypes, allRoundTypes(resolver), sourceEnvironment, inverseResolver)
        roundTypes.firstOrNull()?.let { origin -> frontendIndexWriter.writeOnceIfReady(sourceEnvironment, origin) }
        return deferred
    }

    override fun finish() {
        val environment = lastEnvironment ?: return
        filterWriter.writeIfNotEmpty(environment)
        pmdFilterWriter.writeIfNotEmpty(environment)
        schemaArtefacts.flush(environment)
    }

    /**
     * Every type declared in this round, annotated or not.
     *
     * A resolver that answers "which declarations carry the trigger" cannot see the application
     * class, because that class carries no framework annotation — yet the generated performance
     * suite needs it to boot a context. This is the peer of the Java front end's
     * `RoundEnvironment.getRootElements()`, and it must stay a separate list from the triggered
     * entities: the two answer different questions.
     */
    private fun allRoundTypes(resolver: Resolver): List<KspSourceType> =
        resolver.getAllFiles()
            .flatMap { file -> file.declarations }
            .filterIsInstance<KSClassDeclaration>()
            .map { KspSourceType(it) }
            .toList()

    private fun emitTests(
        roundTypes: List<KspSourceType>,
        allTypes: List<KspSourceType>,
        environment: KspSourceEnvironment,
        inverseResolver: SourceInverseRelationshipResolver,
    ) {
        val testOrchestrator =
            TestSuiteEmissionOrchestrator(environment, javaClass.canonicalName, filterWriter, allTypes, extensions)

        for (type in roundTypes) {
            val config = GenerateTestsConfig.resolve(type, allTypes)

            if (!config.anyEnabled()) {
                continue
            }
            val metadata = TestEntityMetadataResolver.resolve(type, environment, extensions) ?: continue
            testOrchestrator.emit(
                type,
                metadata,
                TestEntityMetadataResolver.resolveQuery(type, metadata, inverseResolver, extensions),
                SourceBulkConfigResolver.resolve(type, environment),
                config,
                TestVersioningStrategyResolver.resolve(type, allTypes),
                PerformanceApplicationClassResolver.resolve(type, allTypes, environment.options()),
            )
        }
    }

    private fun generate(
        type: KspSourceType,
        environment: KspSourceEnvironment,
        inverseResolver: SourceInverseRelationshipResolver,
    ) {
        val detections =
            EntityJpaDetections.resolve(type, environment, javaClass.canonicalName, extensions)
        val entity =
            KotlinEntityMetadataReader.read(type, environment, extensions, detections) ?: return
        val metadata = entity.metadata
        val queryConfig =
            SourceQueryConfigResolver.resolve(
                type, metadata.packageName(), metadata.entitySimpleName(), extensions, inverseResolver,
            )
        val bulkConfig = SourceBulkConfigResolver.resolve(type, environment)
        val surfaces = StackPreconditions.Surfaces(queryConfig, bulkConfig, HistoryConfigResolver.resolve(type))
        val checked = CheckedEntity(
            StackFrontEnd.KOTLIN_STACK, type, metadata, entity.declaredProperties, detections.businessKeyConfig(),
            surfaces,
        )
        if (!EntityChecks.passed(checked, environment)) {
            return
        }
        val projectionConfig = SourceProjectionConfigReader.read(type, metadata, queryConfig, environment)

        val files = orchestrator.generateAll(
            metadata,
            detections,
            queryConfig,
            bulkConfig,
            projectionConfig,
            environment,
            emissionOptionsOf(type, metadata, environment),
        )

        schemaArtefacts.registerMapping(metadata, detections, type, files)

        for (file in files) {
            environment.output().write(file, type)
        }
        orchestrator.writeRecordSources(environment, type, queryConfig, metadata)
        orchestrator.writeStronglyTypedCompanions(environment, type, metadata, detections)
        orchestrator.writeDtoArtefacts(
            environment, metadata, metadata.dtoContext().dtoConfig(), type, bulkConfig, relatedResponseTypes,
        )
        orchestrator.writeSecurityContribution(environment, metadata, type)
        DeleteEventWarning.warnIfUnsupported(environment, metadata, type)
        GrpcProtoWriter.writeIfExposed(environment, metadata, type, bulkConfig)
        GraphQlSchemaWriter.writeIfExposed(environment, metadata, queryConfig, type)
        schemaArtefacts.registerTables(metadata, type, detections, environment)
        frontendIndexWriter.record(metadata, SourceStoreFileConfigReader.readAll(type))
    }

    private fun emissionOptionsOf(
        type: KspSourceType,
        metadata: EntityMetadata,
        environment: KspSourceEnvironment,
    ): EmissionOptions = EmissionOptions.standalone(
        PatchRequestMembers.resolve(type, metadata),
        AsyncConfigResolver.resolve(type),
        SourceStoreFileConfigReader.readAll(type),
        SourceBatchConfigReader.read(type),
        PolicyOptions(PersistencePolicyReader.resolve(type), ResilienceReader.resolve(type)),
        OperationOptions(
            ExportConfigResolver.resolve(type),
            SchedulableActions.resolve(
                metadata.actions().actions(), ScheduleDirectiveReader.read(type), type, environment,
            ),
            HistoryConfigResolver.resolve(type),
            SourcePersonalDataConfigReader.read(type, environment),
            WebhookSubscribableConfigReader.resolve(type, environment),
            ExpiryConfigReader.read(
                type, metadata.entitySimpleName(), metadata.tableName(), metadata.adapterPlan(), environment,
            ).orElse(null),
            ChildlessConfigReader.read(type, metadata, environment).orElse(null),
        ),
    )
}
