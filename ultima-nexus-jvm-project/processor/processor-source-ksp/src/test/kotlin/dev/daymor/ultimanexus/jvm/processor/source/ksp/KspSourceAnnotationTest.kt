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

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Tests the Kotlin backend's annotation reads against a real compiler.
 *
 * Every ported reader consumes annotations through this surface — by
 * qualified name, then by attribute name — so an attribute that reads back
 * wrong here is a wrong generation decision for every Kotlin-authored entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceAnnotationTest {

    /** The annotation the probes declare and read back. */
    private val markerDeclaration =
        """
        package test.model

        annotation class Marker(
            val name: String = "",
            val count: Int = 0,
            val enabled: Boolean = false,
            val tags: Array<String> = [],
            val sizes: IntArray = [],
        )
        """.trimIndent()

    @Test
    @DisplayName("Should find an annotation by its qualified name")
    fun shouldFindAnnotationByQualifiedName() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(name = "voucher")
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker")

            assertThat(annotation).isPresent
        }
    }

    @Test
    @DisplayName("Should read a written string attribute")
    fun shouldReadWrittenStringAttribute() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(name = "voucher")
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker").orElseThrow()

            assertThat(annotation.stringValue("name")).contains("voucher")
        }
    }

    @Test
    @DisplayName("Should read written int and boolean attributes")
    fun shouldReadWrittenIntAndBooleanAttributes() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(count = 7, enabled = true)
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker").orElseThrow()

            assertThat(annotation.intValue("count")).contains(7)
            assertThat(annotation.booleanValue("enabled")).contains(true)
        }
    }

    @Test
    @DisplayName("Should read a string-array attribute in written order")
    fun shouldReadStringArrayAttributeInWrittenOrder() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(tags = ["zeta", "alpha"])
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker").orElseThrow()

            assertThat(annotation.stringArrayValue("tags")).containsExactly("zeta", "alpha")
        }
    }

    @Test
    @DisplayName("Should read an int-array attribute in written order")
    fun shouldReadIntArrayAttributeInWrittenOrder() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(sizes = [512, 144])
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker").orElseThrow()

            assertThat(annotation.intArrayValue("sizes")).containsExactly(512, 144)
        }
    }

    @Test
    @DisplayName("Should report an annotation that is not written as absent")
    fun shouldReportUnwrittenAnnotationAsAbsent() {
        // Arrange
        val source =
            """
            $markerDeclaration

            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker")

            assertThat(annotation).isEmpty
        }
    }

    @Test
    @DisplayName("Should read an annotation written on a property")
    fun shouldReadAnnotationWrittenOnProperty() {
        // Arrange
        val source =
            """
            $markerDeclaration

            class Product(val id: String, @Marker(name = "code") val code: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val code = types.getValue("Product").properties().first { it.simpleName() == "code" }

            assertThat(code.annotation("test.model.Marker")).isPresent
        }
    }

    @Test
    @DisplayName("Should find an annotation carried by a bundle the application declares")
    fun shouldFindAnnotationWhenApplicationBundleCarriesIt() {
        // Arrange
        val source =
            """
            $markerDeclaration

            @Marker(name = "team")
            annotation class TeamProfile

            @TeamProfile
            annotation class AuditedTeamProfile

            @AuditedTeamProfile
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val annotation = types.getValue("Product").annotation("test.model.Marker").orElseThrow()

            assertThat(annotation.stringValue("name")).contains("team")
        }
    }

    @Test
    @DisplayName("Should stop when application bundles compose each other")
    fun shouldReportAbsenceWhenApplicationBundlesComposeEachOther() {
        // Arrange
        val source =
            """
            package test.model

            @Second
            annotation class First

            @First
            annotation class Second

            @First
            class Product(val id: String)
            """.trimIndent()

        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            assertThat(types.getValue("Product").annotation("test.model.Absent")).isEmpty
        }
    }
}
