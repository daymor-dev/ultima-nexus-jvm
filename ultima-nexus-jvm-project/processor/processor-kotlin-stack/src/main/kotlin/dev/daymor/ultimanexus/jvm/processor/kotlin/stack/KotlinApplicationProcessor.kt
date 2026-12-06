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

import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.symbol.KSAnnotated
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions
import dev.daymor.ultimanexus.jvm.processor.java.spring.application.ApplicationEmitter
import dev.daymor.ultimanexus.jvm.processor.java.spring.application.HostFreeApplication
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Generates a full application from Kotlin declarations annotated
 * `@GenerateApplication`.
 *
 * This is the Kotlin peer of the javac application processor. Both are only
 * front ends over the same [ApplicationEmitter], so a Kotlin application and an
 * equivalent Java one generate the same stack, the same OpenAPI declarations,
 * and the same per-compilation artefacts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinApplicationProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    /**
     * Generates the application and holds the artefacts accumulated across the compilation.
     *
     * The persistence-backend extensions are discovered from the processor's own classpath so a
     * Kotlin-authored application resolves the same backend contributions a Java-authored one
     * does.
     */
    private val emitter =
        ApplicationEmitter(
            javaClass.canonicalName,
            EntityGenerationExtensions.load(javaClass.classLoader),
            // KSP hands every processor of a run the same code generator, so keying on it shares one
            // migration with the stack processor instead of two writers both numbering from V001.
            MigrationRegistrar.forCompilation(environment.codeGenerator, options),
        )

    /**
     * The environment from the most recent round, kept so the end-of-processing flush can reach the
     * code generator. KSP calls `finish()` without a `Resolver`, and an aggregate artefact is written
     * by path with no originating declaration, so nothing the flush needs is round-specific.
     */
    private var lastEnvironment: KspSourceEnvironment? = null

    /** Finds the declarations the trigger applies to, directly or through a bundle. */
    private val bundledSymbols = BundledSymbols()

    /** Whether the host-free main class was already considered; it is generated in the first round only. */
    private var hostFreeConsidered = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        lastEnvironment = sourceEnvironment

        if (!hostFreeConsidered) {
            hostFreeConsidered = true
            emitHostFreeApplication(sourceEnvironment)
        }
        val deferred = mutableListOf<KSAnnotated>()

        bundledSymbols.annotatedWith(resolver, sourceEnvironment, GENERATE_APPLICATION_FQN)
            .forEach { declaration ->
                if (declaration.isResolvable()) {
                    emitter.emit(KspSourceType(declaration), sourceEnvironment)
                } else {
                    deferred.add(declaration)
                }
            }
        return deferred
    }

    /**
     * Generates the main class the build names through `ultimanexus.application.class`, so a Kotlin
     * application needs no hand-written host either. The same generator the javac processor uses writes
     * a Java source, which the module's Java compilation picks up like any other generated class.
     */
    private fun emitHostFreeApplication(sourceEnvironment: KspSourceEnvironment) {
        HostFreeApplication(
            javaClass.canonicalName,
            options,
            { name -> sourceEnvironment.findType(name).isPresent },
            { file ->
                codeGenerator.createNewFile(Dependencies(true), file.packageName, file.typeSpec.name, "java")
                    .bufferedWriter()
                    .use { writer -> file.writeTo(writer) }
            },
            { message -> logger.error(message) },
        ).emit()
    }

    override fun finish() {
        lastEnvironment?.let { environment -> emitter.flush(environment) }
    }

    private companion object {

        /** Fully qualified name of the annotation this processor triggers on. */
        const val GENERATE_APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication"
    }
}
