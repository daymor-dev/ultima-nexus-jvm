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
 * Tests that the Kotlin backend tells a written attribute from a defaulted one.
 *
 * Readers that merge settings from two declarations — an entity over its
 * application — take a value only when it was written, so a defaulted member
 * reported as written masks the inherited one, and a written member reported
 * as defaulted is silently dropped.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceAnnotationExplicitAttributeTest {

    private val source =
        """
        package test.model

        annotation class Settings(
            val enabled: Boolean = false,
            val count: Int = 0,
        )

        @Settings(enabled = true)
        class Product(val id: String)
        """.trimIndent()

    @Test
    @DisplayName("Should report an attribute written over its default as present")
    fun shouldReportWrittenAttributeWhenItDeclaresDefault() {
        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val settings = types.getValue("Product").annotation("test.model.Settings").orElseThrow()

            assertThat(settings.hasAttribute("enabled")).isTrue()
        }
    }

    @Test
    @DisplayName("Should report an attribute left to its default as absent")
    fun shouldReportDefaultedAttributeAsAbsent() {
        // Act + Assert
        KspSourceModelHarness.withTypes(source) { types ->
            val settings = types.getValue("Product").annotation("test.model.Settings").orElseThrow()

            assertThat(settings.hasAttribute("count")).isFalse()
        }
    }
}
