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

package dev.daymor.ultimanexus.jvm.processor.source.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput
import dev.daymor.ultimanexus.jvm.processor.source.SourceType
import java.util.Optional

/**
 * [SourceEnvironment] backed by Kotlin symbol processing.
 *
 * Diagnostics are attached to the declaration an element stands for, and
 * generated files go through [KspSourceOutput], which ties each one to the
 * file it was generated from for incremental builds.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceEnvironment(
    private val resolver: Resolver,
    codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val processorOptions: Map<String, String>,
) : SourceEnvironment {

    private val declarations = KspDeclarations(resolver)

    private val sourceOutput = KspSourceOutput(codeGenerator, logger, declarations)

    override fun error(message: String, element: SourceElement) {
        logger.error(message, declarations.nodeOf(element))
    }

    override fun note(message: String, element: SourceElement) {
        logger.info(message, declarations.nodeOf(element))
    }

    override fun output(): SourceOutput = sourceOutput

    override fun findType(qualifiedName: String): Optional<SourceType> {
        val name = resolver.getKSNameFromString(qualifiedName)
        return Optional.ofNullable(resolver.getClassDeclarationByName(name)).map { KspSourceType(it) }
    }

    // Enumerating a package is the only way KSP offers to discover what the framework declares
    // rather than repeating a list here; the API carries an opt-in marker, not an instability that
    // affects this use.
    @OptIn(KspExperimental::class)
    override fun typesInPackage(packageName: String): List<SourceType> =
        resolver.getDeclarationsFromPackage(packageName)
            .filterIsInstance<KSClassDeclaration>()
            .map { declaration -> KspSourceType(declaration) }
            .toList()

    override fun docComment(element: SourceElement): Optional<String> =
        Optional.ofNullable(declarations.nodeOf(element)?.docString?.trimIndent()?.trim()?.ifEmpty { null })

    // Symbol processing exposes no `init` block, the place a Kotlin class validates its constructor
    // arguments, so a construction is never promised to succeed.
    override fun declaresConstructor(type: SourceType): Boolean = true

    override fun options(): Map<String, String> = processorOptions
}
