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

import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReport
import org.assertj.core.api.Assertions.assertThat
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.OutputStream

/**
 * Compiles one Kotlin entity declaration twice, as a top-level `@GenerateStack` type and as an entity declared inside
 * `@GenerateApplication`, with the metadata report switched on, and proves both front ends read the same facets.
 *
 * Both front ends read through one neutral reader, so a facet that differs here is a front end that stopped applying a
 * declared annotation, or applied it differently. The DTO topology is the one facet that differs by design: the
 * application front end writes no DTO layer, so an entity inside it is its own domain model whatever trigger it
 * carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@OptIn(ExperimentalCompilerApi::class)
class FrontEndMetadataParityTest {

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    fun shouldReadTheSameMetadataWhenTheEntityIsTopLevelOrInsideAnApplication(case: ParityCase) {
        val standalone = facetsOf(KotlinStackProcessorProvider(), case.standalone())
        val application = facetsOf(KotlinApplicationProcessorProvider(), case.application())

        assertThat(standalone).describedAs("the facets of the top-level entity").isNotEmpty()
        assertThat(application.filterNot(::isTopology))
            .describedAs("the facets of the entity inside @GenerateApplication")
            .containsExactlyElementsOf(standalone.filterNot(::isTopology))
        assertThat(application.filter(::isTopology).single())
            .describedAs("the application front end keeps the entity as its domain model")
            .contains(SAME_TOPOLOGY)
    }

    private fun isTopology(facet: String): Boolean = facet.startsWith(TOPOLOGY_FACET)

    /**
     * One declaration shape.
     *
     * @property name       what the case exercises.
     * @property stackAttrs the attributes of the `@GenerateStack` the entity carries.
     * @property annotation further annotations on the entity.
     * @property properties the primary-constructor properties of the entity.
     */
    data class ParityCase(val name: String, val stackAttrs: String, val annotation: String, val properties: String) {

        fun standalone(): String =
            "$PRELUDE\n@GenerateStack($stackAttrs)\n$annotation\ndata class Voucher($properties)\n$VALUE"

        fun application(): String =
            "$PRELUDE\n@GenerateApplication\nclass Shop {\n@GenerateStack($stackAttrs)\n$annotation\n" +
                "data class Voucher($properties)\n}\n$VALUE"

        override fun toString(): String = name
    }

    private companion object {

        /** The facet naming the DTO topology. */
        const val TOPOLOGY_FACET = "typology"

        /** The topology of an entity that is its own domain model. */
        const val SAME_TOPOLOGY = "isSame=true"

        /** The lines every probe starts with. */
        const val PRELUDE = "package probe\n" +
            "import dev.daymor.ultimanexus.jvm.annotation.*\n" +
            "import java.util.UUID"

        /** The value type of the nested-value case. */
        const val VALUE = "data class Address(val street: String)"

        /** The properties of an entity with an id and a code. */
        const val CODED = "val id: UUID?, val code: String"

        /** The line of a report that carries one facet. */
        val FACET = Regex("^\\s*(id|typology|properties|operations|patch|apiMeta|rateLimit|featureFlag|sourceKind|" +
            "flags|inheritance|config|hierarchy|dto|adapters|businessKey|actions|stateMachine): .*")

        @JvmStatic
        fun cases(): List<ParityCase> = listOf(
            ParityCase("plain", "", "", CODED),
            ParityCase(
                "capabilities", "entity = EntityConfig(versioned = true, auditable = true, softDelete = true)", "",
                CODED,
            ),
            ParityCase(
                "operations", "operations = [CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL]",
                "", CODED,
            ),
            ParityCase("row ownership", "", "@OwnedBy(\"owner\")", "$CODED, val owner: String"),
            ParityCase("tenant scope", "", "@TenantScoped", CODED),
            ParityCase("persistence tuning", "", "@Persistence(immutable = true)", CODED),
            ParityCase("nested value", "", "", "$CODED, val address: Address"),
        )

        fun facetsOf(provider: SymbolProcessorProvider, source: String): List<String> {
            val compilation = KotlinCompilation().apply {
                sources = listOf(SourceFile.kotlin("Probe.kt", source))
                inheritClassPath = true
                verbose = true
                messageOutputStream = OutputStream.nullOutputStream()
                configureKsp {
                    symbolProcessorProviders += provider
                    processorOptions[EntityMetadataReport.OPTION] = "true"
                }
            }
            return compilation.compile().messages.lines().filter { FACET.matches(it) }.map(String::trim)
        }
    }
}
