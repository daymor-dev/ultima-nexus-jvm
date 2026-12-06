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
 * Verifies, against a real Kotlin compiler, that a bundle an application declares in its own
 * package drives generation exactly as a framework bundle does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class KotlinApplicationBundleTest {

    /** An application bundle carrying the stack trigger and a security declaration. */
    private val teamCrud = """
        package com.acme.bundle

        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack
        import dev.daymor.ultimanexus.jvm.annotation.Secured

        @GenerateStack
        @Secured(readRoles = ["USER"], writeRoles = ["ADMIN"])
        annotation class TeamCrud
    """.trimIndent()

    /** An application bundle carrying the stack trigger and a messaging transport instead of REST. */
    private val teamEvents = """
        package com.acme.bundle

        import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging
        import dev.daymor.ultimanexus.jvm.annotation.GenerateStack

        @GenerateStack
        @ExposeMessaging(destination = "teams")
        annotation class TeamEvents
    """.trimIndent()

    @Test
    fun shouldGenerateTheStackWhenApplicationBundleCarriesTheTrigger() {
        val generated = generatedNamesOf(teamCrud, entityUsing("TeamCrud"))

        assertThat(generated).contains("LedgerEntity.java", "LedgerRepository.java", "LedgerController.java")
    }

    @Test
    fun shouldReadTheConstituentsWhenApplicationBundleCarriesThem() {
        val generated = generatedNamesOf(teamCrud, entityUsing("TeamCrud"))

        // The security contribution exists only when @Secured is read through the bundle; the stack
        // alone would be generated even if the walk stopped at the trigger.
        assertThat(generated).contains("LedgerEntitySecurityContribution.java")
    }

    @Test
    fun shouldGenerateTheStackWhenApplicationBundleIsComposedOfAnother() {
        val audited = """
            package com.acme.bundle

            @TeamCrud
            annotation class AuditedTeamCrud
        """.trimIndent()

        val generated = generatedNamesOf(teamCrud, audited, entityUsing("AuditedTeamCrud"))

        assertThat(generated).contains("LedgerEntity.java", "LedgerEntitySecurityContribution.java")
    }

    @Test
    fun shouldReadTheRestExposureWhenApplicationBundleIsCompiledInAnotherModule() {
        val teamApi = """
            package com.acme.bundle

            import dev.daymor.ultimanexus.jvm.annotation.ExposeRest
            import dev.daymor.ultimanexus.jvm.annotation.GenerateStack

            @GenerateStack
            @ExposeRest("/teams")
            annotation class TeamApi
        """.trimIndent()
        val bundleClasses = compiledLibrary(teamApi)
        val compilation = compilation(entityUsing("TeamApi")).apply { classpaths = classpaths + bundleClasses }

        compilation.compile()
        val controller = compilation.kspSourcesDir.walkTopDown().first { it.name == "LedgerController.java" }

        // The path is declared only on the bundle, and the bundle reaches this compilation as a class
        // file: the default path derived from the entity would be /ledgers.
        assertThat(controller.readText()).contains("/teams")
    }

    @Test
    fun shouldSelectTheTransportWhenApplicationBundleCarriesIt() {
        val generated = generatedNamesOf(teamEvents, entityUsing("TeamEvents"))

        // Messaging names a request-driven input, so the REST default — and its controller — is not applied.
        assertThat(generated).contains("LedgerEntity.java").doesNotContain("LedgerController.java")
    }

    @Test
    fun shouldSelectTheTransportWhenApplicationBundleIsCompiledInAnotherModule() {
        val bundleClasses = compiledLibrary(teamEvents)
        val compilation = compilation(entityUsing("TeamEvents")).apply { classpaths = classpaths + bundleClasses }

        val generated = generatedNamesOf(compilation)

        assertThat(generated).contains("LedgerEntity.java").doesNotContain("LedgerController.java")
    }

    @Test
    fun shouldReportErrorWhenApplicationBundleIsSourceRetained() {
        val sourceRetained = teamCrud.replace(DECLARATION, "@Retention(AnnotationRetention.SOURCE)\n$DECLARATION")

        val result = compilation(sourceRetained, entityUsing("TeamCrud")).compile()

        assertThat(result.messages).contains("@TeamCrud bundles framework annotations")
    }

    private fun entityUsing(bundle: String): String = """
        package com.acme.ledger

        import com.acme.bundle.$bundle
        import java.util.UUID

        @$bundle
        data class Ledger(val id: UUID?, val reference: String)
    """.trimIndent()

    private fun compiledLibrary(vararg sources: String): File {
        val result = KotlinCompilation().apply {
            this.sources = sources.mapIndexed { index, source -> SourceFile.kotlin("Library$index.kt", source) }
            inheritClassPath = true
            messageOutputStream = OutputStream.nullOutputStream()
        }.compile()
        check(result.exitCode == KotlinCompilation.ExitCode.OK) { result.messages }
        return result.outputDirectory
    }

    private fun generatedNamesOf(vararg sources: String): List<String> = generatedNamesOf(compilation(*sources))

    private fun generatedNamesOf(compilation: KotlinCompilation): List<String> {
        // The generated Java is asserted as source: compiling it would need every framework runtime
        // module the stack imports on the test classpath, which tests the classpath, not the processor.
        compilation.compile()
        return compilation.kspSourcesDir.walkTopDown()
            .filter { it.isFile && it.extension == "java" }
            .map(File::getName)
            .toList()
    }

    private companion object {

        /** The keyword opening an annotation declaration. */
        const val DECLARATION = "annotation class"
    }

    private fun compilation(vararg sources: String) = KotlinCompilation().apply {
        this.sources = sources.mapIndexed { index, source -> SourceFile.kotlin("Source$index.kt", source) }
        inheritClassPath = true
        messageOutputStream = OutputStream.nullOutputStream()
        configureKsp {
            symbolProcessorProviders += KotlinStackProcessorProvider()
        }
    }
}
