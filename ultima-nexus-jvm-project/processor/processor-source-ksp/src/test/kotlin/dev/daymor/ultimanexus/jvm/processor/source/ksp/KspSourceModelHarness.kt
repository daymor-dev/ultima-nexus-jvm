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

import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.SourceType
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import java.io.OutputStream

/**
 * Compiles Kotlin source and hands the declared types to a test as the
 * neutral source model.
 *
 * The Kotlin backend can only be judged against a real compiler: its job is to
 * present `KSClassDeclaration` as [SourceType], and a hand-built fake would
 * assert the test's idea of Kotlin rather than the compiler's. This runs an
 * in-process symbol processor over the given source, which is the peer of the
 * real-javac tests on the Java side.
 *
 * The assertions run **inside** the processing round. A KSP symbol is only
 * valid while the round that produced it is open — reading one afterwards
 * throws, because the underlying compiler state is gone — so the test body is
 * passed in rather than the model being handed back out.
 */
@OptIn(ExperimentalCompilerApi::class)
object KspSourceModelHarness {

    /**
     * Compiles [source] and runs [assertions] against the model of every
     * declared type, keyed by simple name.
     *
     * @param source     the Kotlin source to compile
     * @param assertions the test body, run while the symbols are still valid
     */
    @OptIn(ExperimentalCompilerApi::class)
    fun withTypes(@Language("kotlin") source: String, assertions: (Map<String, SourceType>) -> Unit) {
        var failure: Throwable? = null
        val compilation = KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Subject.kt", source))
            inheritClassPath = true
            messageOutputStream = OutputStream.nullOutputStream()
            configureKsp {
                symbolProcessorProviders += AssertingProcessorProvider(assertions) { failure = it }
            }
        }
        val result = compilation.compile()
        failure?.let { throw it }
        check(result.exitCode == KotlinCompilation.ExitCode.OK) { "compilation failed: ${result.messages}" }
    }

    /**
     * Compiles [source] and runs [assertions] against the neutral environment.
     *
     * Cross-type lookup answers a name rather than a handed-in declaration, so
     * it can only be judged against the compiler's own symbol table.
     *
     * @param source     the Kotlin source to compile
     * @param assertions the test body, run while the round is still open
     */
    @OptIn(ExperimentalCompilerApi::class)
    fun withEnvironment(@Language("kotlin") source: String, assertions: (SourceEnvironment) -> Unit) {
        var failure: Throwable? = null
        val compilation = KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Subject.kt", source))
            inheritClassPath = true
            messageOutputStream = OutputStream.nullOutputStream()
            configureKsp {
                symbolProcessorProviders += EnvironmentProcessorProvider(assertions) { failure = it }
            }
        }
        val result = compilation.compile()
        failure?.let { throw it }
        check(result.exitCode == KotlinCompilation.ExitCode.OK) { "compilation failed: ${result.messages}" }
    }

    private class AssertingProcessorProvider(
        private val assertions: (Map<String, SourceType>) -> Unit,
        private val onFailure: (Throwable) -> Unit,
    ) : SymbolProcessorProvider {

        override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
            AssertingProcessor(assertions, onFailure)
    }

    private class EnvironmentProcessorProvider(
        private val assertions: (SourceEnvironment) -> Unit,
        private val onFailure: (Throwable) -> Unit,
    ) : SymbolProcessorProvider {

        override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
            EnvironmentProcessor(environment, assertions, onFailure)
    }

    private class EnvironmentProcessor(
        private val environment: SymbolProcessorEnvironment,
        private val assertions: (SourceEnvironment) -> Unit,
        private val onFailure: (Throwable) -> Unit,
    ) : SymbolProcessor {

        override fun process(resolver: Resolver): List<KSAnnotated> {
            val neutral =
                KspSourceEnvironment(resolver, environment.codeGenerator, environment.logger, environment.options)

            // An assertion error thrown here would surface only as a compilation failure, so it is
            // carried out to the test instead.
            runCatching { assertions(neutral) }.onFailure(onFailure)
            return emptyList()
        }
    }

    private class AssertingProcessor(
        private val assertions: (Map<String, SourceType>) -> Unit,
        private val onFailure: (Throwable) -> Unit,
    ) : SymbolProcessor {

        override fun process(resolver: Resolver): List<KSAnnotated> {
            val types = resolver.getAllFiles()
                .flatMap { it.declarations }
                .filterIsInstance<KSClassDeclaration>()
                .associate { it.simpleName.asString() to KspSourceType(it) as SourceType }

            // An assertion error thrown here would surface only as a compilation failure, so it is
            // carried out to the test instead.
            runCatching { assertions(types) }.onFailure(onFailure)
            return emptyList()
        }
    }
}
