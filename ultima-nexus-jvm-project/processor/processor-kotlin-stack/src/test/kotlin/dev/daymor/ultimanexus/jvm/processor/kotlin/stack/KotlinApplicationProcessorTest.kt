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
 * Verifies the Kotlin application processor against a real Kotlin compiler.
 *
 * An application declared in Kotlin must generate the same stack a Java one
 * does — the application class and the full stack of every nested entity; only
 * a real compilation can judge that, because a hand-built symbol would assert
 * the test's idea of Kotlin rather than the compiler's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class KotlinApplicationProcessorTest {

    /** An application declaring one nested entity. */
    private val application = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication
        import java.util.UUID

        @GenerateApplication
        class Shop {

            data class Product(val id: UUID?, val label: String)
        }
    """.trimIndent()

    /** An application declaring one nested entity mapped read-only. */
    private val readOnlyApplication = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication
        import dev.daymor.ultimanexus.jvm.annotation.Persistence
        import java.util.UUID

        @GenerateApplication
        class Ledger {

            @Persistence(immutable = true)
            data class Rate(val id: UUID?, val code: String)
        }
    """.trimIndent()

    /** An application declaring one nested entity reachable by its business key. */
    private val keyedApplication = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.BusinessKey
        import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication
        import java.util.UUID

        @GenerateApplication
        class Catalog {

            data class Item(val id: UUID?, @field:BusinessKey val sku: String)
        }
    """.trimIndent()

    /** An application declaring one nested entity behind a rate limit and a feature flag. */
    private val gatedApplication = """
        package com.example

        import dev.daymor.ultimanexus.jvm.annotation.FeatureFlag
        import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication
        import dev.daymor.ultimanexus.jvm.annotation.RateLimit
        import java.util.UUID

        @GenerateApplication
        class Store {

            @RateLimit("100/minute")
            @FeatureFlag("orders")
            data class Order(val id: UUID?, val reference: String)
        }
    """.trimIndent()

    @Test
    fun shouldGateAndLimitTheControllerWhenTheNestedEntityDeclaresIt() {
        val controller = generatedFileOf(gatedApplication, "OrderController.java")

        // Both declarations used to be read for a top-level entity only, so a nested one was neither limited nor gated.
        assertThat(controller).contains("@RateLimited").contains("@FeatureGated(\"orders\")")
    }

    @Test
    fun shouldGenerateTheBusinessKeyLookupWhenTheNestedEntityDeclaresOne() {
        val repository = generatedFileOf(keyedApplication, "ItemRepository.java")

        // The unique constraint alone would leave the declared lookup missing, a declaration accepted and not honoured.
        assertThat(repository).contains("RepositoryFindByBusinessKey<String, ItemEntity>")
    }

    @Test
    fun shouldGenerateNoWriteWhenTheNestedEntityIsMappedReadOnly() {
        val controller = generatedFileOf(readOnlyApplication, "RateController.java")

        // A nested entity narrows its operations against its persistence configuration exactly as a top-level one
        // does: a POST would reach an entity Hibernate refuses to insert through.
        assertThat(controller).contains("MvcControllerFindById").doesNotContain("MvcControllerSave")
    }

    @Test
    fun shouldGenerateTheApplicationClassWhenTheTypeIsAnnotated() {
        assertThat(generatedNamesOf(application)).contains("ShopApplication.java")
    }

    @Test
    fun shouldGenerateTheFullStackForEveryNestedEntity() {
        // A nested declaration is the application's entity: it must generate the same stack a
        // top-level `@GenerateStack` record does, or a Kotlin application would boot with no
        // persistence or web layer at all.
        assertThat(generatedNamesOf(application)).contains(
            "ProductEntity.java",
            "ProductRepository.java",
            "ProductService.java",
            "ProductController.java",
        )
    }

    @Test
    fun shouldMapKotlinBuiltInsToTheirJvmTypesWhenGeneratingTheNestedEntity() {
        val entity = generatedFileOf(application, "ProductEntity.java")

        assertThat(entity).contains("private String label;").doesNotContain("kotlin.String")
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

    @Test
    fun shouldGenerateTheNamedMainClassWithoutAnyHostType() {
        val plain = "package com.example\n\nclass Plain"

        val main = generatedFileOf(plain, "ShopApplication.java", mapOf(MAIN_OPTION to "com.example.ShopApplication"))

        assertThat(main)
            .contains("package com.example;")
            .contains("@SpringBootApplication")
            .contains("SpringApplication.run(ShopApplication.class, args)")
            .doesNotContain("ExceptionHandler")
    }

    @Test
    fun shouldGenerateNoMainClassWhenTheBuildNamesNone() {
        assertThat(generatedNamesOf("package com.example\n\nclass Plain")).doesNotContain("ShopApplication.java")
    }

    private fun generatedNamesOf(source: String): List<String> =
        generatedFiles(source).map(File::getName)

    private fun generatedFileOf(source: String, fileName: String, options: Map<String, String> = emptyMap()): String {
        val file = generatedFiles(source, options).firstOrNull { it.name == fileName }
        assertThat(file).describedAs("generated %s", fileName).isNotNull()
        return file!!.readText()
    }

    private fun generatedFiles(source: String, options: Map<String, String> = emptyMap()): List<File> {
        val compilation = newCompilation(source, options)
        // The generated Java is asserted as SOURCE: compiling it would additionally require every
        // framework runtime module the stack imports on the test classpath, making this a test of
        // the classpath rather than of the processor.
        compilation.compile()
        return compilation.kspSourcesDir.walkTopDown().filter { it.isFile && it.extension == "java" }.toList()
    }

    private fun newCompilation(source: String, options: Map<String, String>) = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin("Subject.kt", source))
        inheritClassPath = true
        messageOutputStream = OutputStream.nullOutputStream()
        configureKsp {
            symbolProcessorProviders += KotlinApplicationProcessorProvider()
            processorOptions.putAll(options)
        }
    }

    private companion object {

        /** The build option naming the main class to generate. */
        const val MAIN_OPTION = "ultimanexus.application.class"
    }
}
