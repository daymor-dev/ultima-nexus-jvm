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
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator
import dev.daymor.ultimanexus.jvm.processor.java.spring.InputAdapterClassGenerator
import dev.daymor.ultimanexus.jvm.processor.java.spring.OutputPortClassGenerator
import dev.daymor.ultimanexus.jvm.processor.java.spring.RepositoryClassGenerator
import dev.daymor.ultimanexus.jvm.processor.java.spring.ServiceClassGenerator
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringLayerEmitter
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Generates one hexagonal layer class per Kotlin declaration carrying a
 * per-layer annotation.
 *
 * The five layer annotations are one tier below `@GenerateStack`: rather than
 * the whole stack, a declaration asks for a single repository, output port,
 * service, input adapter, or controller. All five share one
 * [SpringLayerEmitter] and differ only in the spec they hand it, so a Kotlin
 * declaration and an equivalent Java one produce the same class.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinSpringLayerProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    /**
     * The persistence extensions, discovered from the processor's own classpath so a
     * Kotlin-authored declaration resolves the same backend contributions a Java-authored one does.
     */
    private val extensions = EntityGenerationExtensions.load(javaClass.classLoader)

    /** Finds the declarations the trigger applies to, directly or through a bundle. */
    private val bundledSymbols = BundledSymbols()

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        val deferred = mutableListOf<KSAnnotated>()
        val processorName = javaClass.canonicalName

        for (layer in layers(processorName)) {
            val emitter = SpringLayerEmitter(layer, extensions)
            val trigger = ANNOTATION_PACKAGE + "." + layer.annotationSimpleName()
            bundledSymbols.annotatedWith(resolver, sourceEnvironment, trigger)
                .forEach { declaration ->
                    if (declaration.isResolvable()) {
                        val type = KspSourceType(declaration)

                        if (!ElementInspector.isGenerated(type)) {
                            emitter.emit(type, sourceEnvironment)
                        }
                    } else {
                        deferred.add(declaration)
                    }
                }
        }
        return deferred
    }

    private fun layers(processorName: String): List<SpringLayerEmitter.LayerSpec> =
        listOf(
            SpringLayerEmitter.LayerSpec("GenerateRepository", "Repository") { metadata ->
                RepositoryClassGenerator(metadata, processorName).generate()
            },
            SpringLayerEmitter.LayerSpec("GenerateOutputPort", "OutputPort") { metadata ->
                // @GenerateOutputPort is only ever placed on a user-supplied custom base type, so
                // no composed port interface is generated (the base type is the port) and the
                // generator yields exactly the single adapter file.
                OutputPortClassGenerator(metadata, processorName).generate().first()
            },
            SpringLayerEmitter.LayerSpec("GenerateService", "Service") { metadata ->
                ServiceClassGenerator(metadata, processorName).generate()
            },
            SpringLayerEmitter.LayerSpec("GenerateInputAdapter", "InputAdapter") { metadata ->
                InputAdapterClassGenerator(metadata, processorName).generate()
            },
            SpringLayerEmitter.LayerSpec("GenerateController", "Controller") { metadata ->
                ControllerClassGenerator(metadata, processorName).generate()
            },
        )

    private companion object {

        /** The package every framework annotation is declared in. */
        const val ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation"
    }
}
