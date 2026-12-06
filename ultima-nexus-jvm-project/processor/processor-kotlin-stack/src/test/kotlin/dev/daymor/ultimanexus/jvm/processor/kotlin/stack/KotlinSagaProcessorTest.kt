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

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspSourcesDir
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.jupiter.api.Test
import java.io.File
import java.io.OutputStream

/**
 * Verifies the Kotlin saga processor against a real Kotlin compiler.
 *
 * A saga declared in Kotlin must produce the same definition a Java one does,
 * and must be rejected for the same reasons; only a real compilation can judge
 * that, because a hand-built symbol would assert the test's idea of Kotlin
 * rather than the compiler's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class KotlinSagaProcessorTest {

    /** A saga declaring one compensatable step. */
    private val saga = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.Saga
        import dev.daymor.ultimanexus.jvm.annotation.SagaStep

        @Saga("checkout")
        class Checkout {

            @SagaStep(compensate = "releaseStock")
            fun reserveStock(sku: String): String = sku

            fun releaseStock(reservation: String) {
            }
        }
    """.trimIndent()

    @Test
    fun shouldGenerateTheSagaDefinitionWhenTheClassDeclaresAStep() {
        assertThat(generatedNamesOf(saga)).contains("CheckoutSagaConfig.java")
    }

    @Test
    fun shouldNameTheSagaAfterTheAnnotationWhenOneIsDeclared() {
        val definition = generatedFileOf(saga, "CheckoutSagaConfig.java")

        assertThat(definition).contains("checkout").contains("reserve-stock")
    }

    @Test
    fun shouldReportAnErrorWhenACompensatableStepNamesNoCompensation() {
        val result = compile(
            """
            package com.example

            import dev.daymor.ultimanexus.jvm.annotation.Saga
            import dev.daymor.ultimanexus.jvm.annotation.SagaStep

            @Saga
            class Unwindable {

                @SagaStep
                fun charge(amount: String): String = amount
            }
            """.trimIndent(),
        )

        assertThat(result.messages).contains("names no compensation")
    }

    @Test
    fun shouldGenerateNothingWhenNoTypeIsAnnotated() {
        assertThat(
            generatedNamesOf(
                """
                package com.example

                class Plain
                """.trimIndent(),
            ),
        ).isEmpty()
    }

    private fun generatedNamesOf(source: String): List<String> =
        generatedFiles(source).map(File::getName)

    private fun generatedFileOf(source: String, fileName: String): String {
        val file = generatedFiles(source).firstOrNull { it.name == fileName }
        assertThat(file).describedAs("generated %s", fileName).isNotNull()
        return file!!.readText()
    }

    private fun generatedFiles(source: String): List<File> {
        val compilation = newCompilation(source)
        // The generated Java is asserted as SOURCE: compiling it would additionally require the
        // saga runtime on the test classpath, making this a test of the classpath rather than of
        // the processor.
        compilation.compile()
        return compilation.kspSourcesDir.walkTopDown().filter { it.isFile && it.extension == "java" }.toList()
    }

    private fun compile(source: String) = newCompilation(source).compile()

    private fun newCompilation(source: String) = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin("Subject.kt", source))
        inheritClassPath = true
        messageOutputStream = OutputStream.nullOutputStream()
        configureKsp {
            symbolProcessorProviders += KotlinSagaProcessorProvider()
        }
    }
}
