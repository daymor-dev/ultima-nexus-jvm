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
import com.google.devtools.ksp.symbol.KSClassDeclaration

import dev.daymor.ultimanexus.jvm.processor.java.spring.application.GatewayEmitter
import dev.daymor.ultimanexus.jvm.processor.java.spring.application.GatewayRouteReader
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.ksp.KspSourceType

/**
 * Emits the API-gateway route locator for Kotlin declarations annotated
 * `@GenerateGateway`.
 *
 * This is the Kotlin peer of the javac gateway processor. Both are only front
 * ends: each discovers the annotated declaration its own way and hands it to
 * the same emitter, so a Kotlin gateway and an equivalent Java one produce the
 * same routes and the same diagnostics.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinGatewayProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    /** Writes generated files through the compiler. */
    private val codeGenerator = environment.codeGenerator

    /** Reports diagnostics at the originating declaration. */
    private val logger = environment.logger

    /** The processor options declared by the consuming build. */
    private val options = environment.options

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val sourceEnvironment = KspSourceEnvironment(resolver, codeGenerator, logger, options)
        val deferred = mutableListOf<KSAnnotated>()

        resolver.getSymbolsWithAnnotation(GatewayRouteReader.GENERATE_GATEWAY_FQN)
            .filterIsInstance<KSClassDeclaration>()
            .forEach { declaration ->
                if (declaration.isResolvable()) {
                    GatewayEmitter.emit(KspSourceType(declaration), sourceEnvironment)
                } else {
                    deferred.add(declaration)
                }
            }
        return deferred
    }
}
