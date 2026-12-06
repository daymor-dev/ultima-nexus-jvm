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
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityEmitter
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Generates the persistent entity for a Kotlin declaration carrying
 * `@GenerateEntity`.
 *
 * The entity tier stands on its own, below the CRUD stack: a declaration can
 * ask for the mapped entity without the surrounding ports, adapters, and
 * controller. Both front ends drive the same [EntityEmitter], so a Kotlin
 * declaration and an equivalent Java record produce the same entity and the
 * same diagnostics.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinEntityProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    /**
     * Emits the entity and holds the static-analysis filters accumulated across the compilation.
     *
     * The persistence-backend extensions are discovered from the processor's own classpath so a
     * Kotlin-authored entity resolves the same backend contributions a Java-authored one does.
     *
     * It is created on the first round rather than at construction because it needs the round's
     * environment, and KSP supplies that only once processing starts. The same instance then serves
     * every later round, so the accumulated filters survive to the end-of-processing flush.
     */
    private var emitter: EntityEmitter? = null

    /** Finds the declarations the trigger applies to, directly or through a bundle. */
    private val bundledSymbols = BundledSymbols()

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        val entityEmitter =
            emitter ?: EntityEmitter(
                javaClass.canonicalName,
                EntityGenerationExtensions.load(javaClass.classLoader),
                sourceEnvironment,
            ).also { created -> emitter = created }
        val deferred = mutableListOf<KSAnnotated>()

        bundledSymbols.annotatedWith(resolver, sourceEnvironment, ENTITY_ANNOTATION)
            .forEach { declaration ->
                if (declaration.isResolvable()) {
                    val type = KspSourceType(declaration)

                    if (!ElementInspector.isGenerated(type)) {
                        entityEmitter.emit(type)
                    }
                } else {
                    deferred.add(declaration)
                }
            }
        return deferred
    }

    override fun finish() {
        emitter?.flush()
    }

    private companion object {

        /** The annotation asking for the persistent entity on its own. */
        const val ENTITY_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity"
    }
}
