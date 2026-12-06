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

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.squareup.javapoet.JavaFile
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput
import java.io.IOException

/**
 * [SourceOutput] backed by Kotlin symbol processing.
 *
 * Generated files are written through KSP's [CodeGenerator] rather than
 * straight to disk, so KSP tracks them for incremental builds and recompiles
 * them when the originating declaration changes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
internal class KspSourceOutput(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val declarations: KspDeclarations,
) : SourceOutput {

    override fun write(javaFile: JavaFile, origin: SourceElement) {
        runCatching {
            codeGenerator.createNewFile(
                dependenciesOf(origin),
                javaFile.packageName,
                javaFile.typeSpec.name,
                "java",
            ).bufferedWriter().use { writer -> javaFile.writeTo(writer) }
        }.onFailure { failure -> failed(failure, origin) }
    }

    override fun writeSource(qualifiedName: String, source: String, origin: SourceElement) {
        runCatching {
            codeGenerator.createNewFile(
                dependenciesOf(origin),
                qualifiedName.substringBeforeLast('.', ""),
                qualifiedName.substringAfterLast('.'),
                "java",
            ).bufferedWriter().use { writer -> writer.write(source) }
        }.onFailure { failure -> failed(failure, origin) }
    }

    override fun writeResource(path: String, content: String, origin: SourceElement) {
        runCatching { writeResourceFile(path, content, origin) }.onFailure { failure -> failed(failure, origin) }
    }

    override fun writeResourceOnce(path: String, content: String, origin: SourceElement): Boolean =
        // KSP rejects a second file at the same path, which is the signal another declaration already
        // contributed this shared resource. Its content is fixed, so there is nothing to reconcile.
        runCatching { writeResourceFile(path, content, origin) }.isSuccess

    // An aggregate artefact is derived from every processed declaration, so it is invalidated by any
    // source change rather than by one file — which is exactly what `aggregating = true` declares.
    override fun writeAggregateResource(path: String, content: String) {
        try {
            writeAggregateFile(path, content)
        } catch (_: IOException) {
            // Best-effort by contract: advisory build output must never fail the build.
        }
    }

    override fun writeRequiredAggregateResource(path: String, content: String) {
        runCatching { writeAggregateFile(path, content) }.onFailure { failure ->
            logger.error("Failed to generate: $path: ${failure.message}")
        }
    }

    private fun writeAggregateFile(path: String, content: String) {
        codeGenerator.createNewFileByPath(
            Dependencies(true),
            path.substringBeforeLast('.'),
            path.substringAfterLast('.', ""),
        ).bufferedWriter().use { writer -> writer.write(content) }
    }

    // A resource keeps its path verbatim rather than being addressed by (package, name, extension):
    // `createNewFileByPath` is the sink that takes a path, and it appends the extension itself, so the
    // path is handed over without its own.
    private fun writeResourceFile(path: String, content: String, origin: SourceElement) {
        codeGenerator.createNewFileByPath(
            dependenciesOf(origin),
            path.substringBeforeLast('.'),
            path.substringAfterLast('.', ""),
        ).bufferedWriter().use { writer -> writer.write(content) }
    }

    private fun dependenciesOf(origin: SourceElement): Dependencies {
        val originating = declarations.sourceFileOf(origin)
        return if (originating == null) {
            Dependencies(true)
        } else {
            Dependencies(false, originating)
        }
    }

    private fun failed(failure: Throwable, origin: SourceElement) {
        logger.error("Failed to generate: ${failure.message}", declarations.nodeOf(origin))
    }
}
