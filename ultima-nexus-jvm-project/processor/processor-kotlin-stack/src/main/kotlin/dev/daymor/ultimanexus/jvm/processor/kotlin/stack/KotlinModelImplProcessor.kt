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
import dev.daymor.ultimanexus.jvm.processor.java.dto.ModelImplEmitter
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Generates the instantiable model implementation for a Kotlin `interface` or
 * abstract class carrying `@GenerateEntity`.
 *
 * A Kotlin `data class` is already instantiable and produces nothing here, the
 * same way a Java record does. An interface is not, so the mapper layer needs a
 * concrete subtype to construct — that class is what this emits. Both front
 * ends drive the same [ModelImplEmitter], so the model a consumer gets does not
 * depend on the language the contract was written in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinModelImplProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    /** Renders the model implementation, shared with the Java front end. */
    private val emitter = ModelImplEmitter(javaClass.canonicalName)

    /** Finds the declarations the trigger applies to, directly or through a bundle. */
    private val bundledSymbols = BundledSymbols()

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        val deferred = mutableListOf<KSAnnotated>()

        bundledSymbols.annotatedWith(resolver, sourceEnvironment, ENTITY_ANNOTATION)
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
        return deferred
    }

    private companion object {

        /** The annotation a contract declares to ask for its model implementation. */
        const val ENTITY_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity"
    }
}
