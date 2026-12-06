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

import dev.daymor.ultimanexus.jvm.processor.source.SourceShape
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Tests the Kotlin backend of the neutral source model against a real
 * compiler.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceTypeTest {

    @Test
    @DisplayName("Should report a data class as a record")
    fun shouldReportDataClassAsRecord() {
        // Arrange
        val source = """
            package test.model

            data class Product(val id: String, val name: String)
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            assertThat(types.getValue("Product").shape()).isEqualTo(SourceShape.RECORD)
        }
    }

    @Test
    @DisplayName("Should report the primary constructor parameters in declaration order")
    fun shouldReportConstructorParametersInDeclarationOrder() {
        // Arrange
        val source = """
            package test.model

            data class Product(val id: String, val name: String, val price: Int)
        """.trimIndent()

        // Act / Assert — a generated constructor, builder and column order all follow this order
        KspSourceModelHarness.withTypes(source) { types ->
            val names = types.getValue("Product").properties().map { it.simpleName() }
            assertThat(names).containsExactly("id", "name", "price")
        }
    }

    @Test
    @DisplayName("Should report body properties when the class declares no primary constructor")
    fun shouldReportBodyPropertiesWithoutPrimaryConstructor() {
        // Arrange
        val source = """
            package test.model

            class Product {
                var id: String = ""
                var name: String = ""
            }
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val names = types.getValue("Product").properties().map { it.simpleName() }
            assertThat(names).containsExactlyInAnyOrder("id", "name")
        }
    }

    @Test
    @DisplayName("Should report each declared shape distinctly")
    fun shouldReportEachDeclaredShape() {
        // Arrange
        val source = """
            package test.model

            interface Named
            enum class Status { DRAFT }
            abstract class Base
            class Plain
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            assertThat(types.getValue("Named").shape()).isEqualTo(SourceShape.INTERFACE)
            assertThat(types.getValue("Status").shape()).isEqualTo(SourceShape.ENUM)
            assertThat(types.getValue("Base").shape()).isEqualTo(SourceShape.ABSTRACT_CLASS)
            assertThat(types.getValue("Plain").shape()).isEqualTo(SourceShape.CONCRETE_CLASS)
        }
    }

    @Test
    @DisplayName("Should report the qualified name and package of a declared type")
    fun shouldReportQualifiedNameAndPackage() {
        // Arrange
        val source = """
            package test.model

            data class Product(val id: String)
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val product = types.getValue("Product")
            assertThat(product.qualifiedName()).isEqualTo("test.model.Product")
            assertThat(product.packageName()).isEqualTo("test.model")
            assertThat(product.simpleName()).isEqualTo("Product")
        }
    }

    @Test
    @DisplayName("Should report a nested type through its enclosing type")
    fun shouldReportNestedTypeThroughEnclosingType() {
        // Arrange
        val source = """
            package test.model

            class Outer {
                data class Inner(val id: String)
            }
        """.trimIndent()

        // Act / Assert — the nested name must survive so generated code can reference it
        KspSourceModelHarness.withTypes(source) { types ->
            val outer = types.getValue("Outer")
            val inner = outer.nestedTypes().first { it.simpleName() == "Inner" }
            assertThat(inner.className().toString()).isEqualTo("test.model.Outer.Inner")
            assertThat(inner.enclosingType()).isPresent()
        }
    }

    @Test
    @DisplayName("Should report a nullable property as nullable")
    fun shouldReportNullablePropertyAsNullable() {
        // Arrange
        val source = """
            package test.model

            data class Product(val id: String?, val name: String)
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val properties = types.getValue("Product").properties().associateBy { it.simpleName() }
            assertThat(properties.getValue("id").isNullable()).isTrue()
            assertThat(properties.getValue("name").isNullable()).isFalse()
        }
    }

    @Test
    @DisplayName("Should report the interfaces a type declares")
    fun shouldReportDeclaredInterfaces() {
        // Arrange
        val source = """
            package test.model

            interface Named
            data class Product(val id: String) : Named
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val names = types.getValue("Product").interfaces().map { it.qualifiedName() }
            assertThat(names).contains("test.model.Named")
        }
    }

    @Test
    fun `should omit the synthesized data class members when reading declared methods`() {
        // Arrange
        val source = """
            package test.model

            data class Product(val id: String, val name: String) {
                fun rename(next: String): Product = copy(name = next)
            }
        """.trimIndent()

        // Act / Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val names = types.getValue("Product").methods().map { it.simpleName() }

            // KSP2 always materialises `componentN()` and `copy()` for a data class; they are
            // compiler artefacts, so a consumer reading declared methods must not see them.
            assertThat(names).containsExactly("rename")
        }
    }
}
