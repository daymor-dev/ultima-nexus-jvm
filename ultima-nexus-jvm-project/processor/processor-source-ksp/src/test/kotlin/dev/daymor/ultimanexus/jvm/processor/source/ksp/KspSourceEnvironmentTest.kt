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
 * Tests cross-type lookup through the Kotlin backend of the neutral
 * environment.
 *
 * Lookup answers a *name* rather than a declaration handed in by the caller,
 * so it is the one part of the contract a fake cannot judge — the question is
 * precisely whether the real compiler's symbol table resolves the name.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KspSourceEnvironmentTest {

    /** The source every probe compiles. */
    private val voucherSource =
        """
        package test.model

        data class Voucher(val code: String)
        """.trimIndent()

    @Test
    @DisplayName("Should resolve a type compiled in the same round")
    fun shouldResolveTypeCompiledInSameRound() {
        // Act + Assert
        KspSourceModelHarness.withEnvironment(voucherSource) { environment ->
            val resolved = environment.findType("test.model.Voucher")

            assertThat(resolved).isPresent
            assertThat(resolved.get().qualifiedName()).isEqualTo("test.model.Voucher")
            assertThat(resolved.get().shape()).isEqualTo(SourceShape.RECORD)
        }
    }

    @Test
    @DisplayName("Should resolve a type from the platform classpath")
    fun shouldResolveTypeFromPlatformClasspath() {
        // Act + Assert
        KspSourceModelHarness.withEnvironment(voucherSource) { environment ->
            val resolved = environment.findType("java.util.UUID")

            assertThat(resolved).isPresent
            assertThat(resolved.get().qualifiedName()).isEqualTo("java.util.UUID")
        }
    }

    @Test
    @DisplayName("Should report an unknown qualified name as absent")
    fun shouldReportUnknownNameAsAbsent() {
        // Act + Assert
        KspSourceModelHarness.withEnvironment(voucherSource) { environment ->
            assertThat(environment.findType("test.model.NoSuchType")).isEmpty
        }
    }
}
