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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KotlinTypeNames}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinTypeNamesTest {

    /** The Kotlin list type generated collections are rendered as. */
    private static final String KOTLIN_LIST = "List<";

    /** An application type with no built-in Kotlin peer. */
    private static final ClassName RESPONSE = ClassName.get("com.example.dto", "CompanyResponse");

    @Test
    void shouldRenderStringAsTheKotlinBuiltIn() {

        assertThat(KotlinTypeNames.render(TypeName.get(String.class))).isEqualTo(KotlinTypeNames.STRING);
    }

    @Test
    void shouldRenderPrimitiveIntAsKotlinInt() {

        assertThat(KotlinTypeNames.render(TypeName.INT)).isEqualTo("Int");
    }

    @Test
    void shouldRenderPrimitiveBooleanAsKotlinBoolean() {

        assertThat(KotlinTypeNames.render(TypeName.BOOLEAN)).isEqualTo("Boolean");
    }

    @Test
    void shouldRenderBoxedLongAsKotlinLong() {

        assertThat(KotlinTypeNames.render(TypeName.get(Long.class))).isEqualTo("Long");
    }

    @Test
    void shouldRenderVoidAsKotlinUnit() {

        assertThat(KotlinTypeNames.render(TypeName.VOID)).isEqualTo(KotlinTypeNames.UNIT);
    }

    @Test
    void shouldRenderUuidAsStringBecauseItHasNoMultiplatformPeer() {

        assertThat(KotlinTypeNames.render(TypeName.get(UUID.class))).isEqualTo(KotlinTypeNames.STRING);
    }

    @Test
    void shouldRenderInstantAsStringBecauseItHasNoMultiplatformPeer() {

        assertThat(KotlinTypeNames.render(TypeName.get(Instant.class))).isEqualTo(KotlinTypeNames.STRING);
    }

    @Test
    void shouldRenderBigDecimalAsStringToPreservePrecisionOnTheWire() {

        assertThat(KotlinTypeNames.render(TypeName.get(BigDecimal.class))).isEqualTo(KotlinTypeNames.STRING);
    }

    @Test
    void shouldKeepAnApplicationTypeQualifiedName() {

        assertThat(KotlinTypeNames.render(RESPONSE)).isEqualTo("com.example.dto.CompanyResponse");
    }

    @Test
    void shouldRenderParameterizedListWithItsKotlinPeer() {

        final TypeName type = ParameterizedTypeName.get(ClassName.get(List.class), RESPONSE);

        assertThat(KotlinTypeNames.render(type)).isEqualTo("List<com.example.dto.CompanyResponse>");
    }

    @Test
    void shouldRenderNestedParameterizedTypes() {

        final TypeName inner = ParameterizedTypeName.get(ClassName.get(List.class), TypeName.get(String.class));
        final TypeName type = ParameterizedTypeName.get(ClassName.get(Map.class), TypeName.get(String.class), inner);

        assertThat(KotlinTypeNames.render(type)).isEqualTo("Map<String, List<String>>");
    }

    @Test
    void shouldRenderArrayAsTheKotlinList() {

        final TypeName type = ArrayTypeName.of(TypeName.get(String.class));

        assertThat(KotlinTypeNames.render(type)).isEqualTo(KOTLIN_LIST + KotlinTypeNames.STRING + ">");
    }

    @Test
    void shouldMarkTheNullableTypeWithQuestionMark() {

        assertThat(KotlinTypeNames.renderNullable(RESPONSE)).isEqualTo("com.example.dto.CompanyResponse?");
    }

    @Test
    void shouldRenderWireTextTypeAsStringInsideCollection() {

        final TypeName type = ParameterizedTypeName.get(ClassName.get(List.class), TypeName.get(UUID.class));

        assertThat(KotlinTypeNames.render(type)).isEqualTo(KOTLIN_LIST + KotlinTypeNames.STRING + ">");
    }

    @Test
    void shouldRenderSetWithItsKotlinPeer() {

        final TypeName type = ParameterizedTypeName.get(ClassName.get(Set.class), TypeName.get(String.class));

        assertThat(KotlinTypeNames.render(type)).isEqualTo("Set<" + KotlinTypeNames.STRING + ">");
    }

    @Test
    void shouldLeaveOutThePackageKotlinImportsIntoEveryFile() {

        assertThat(KotlinTypeNames.render(TypeName.get(String.class)))
            .as("kotlin.* is a default import, so qualifying it is noise in a file a consumer reads")
            .doesNotContain(".")
            .isEqualTo("String");
    }

    @Test
    void shouldKeepThePackageKotlinDoesNotImportByDefault() {

        final TypeName type = ClassName.get("kotlin.time", "Duration");

        assertThat(KotlinTypeNames.render(type))
            .as("kotlin.time is NOT a default import, so stripping its package would not compile")
            .isEqualTo("kotlin.time.Duration");
    }

    @Test
    void shouldPublishTheSameSpellingItRenders() {

        assertThat(KotlinTypeNames.STRING)
            .as("an emitter writes the constant straight into a file that also holds rendered names")
            .isEqualTo(KotlinTypeNames.render(TypeName.get(String.class)));
    }

    @Test
    void shouldRenderTheMultiplatformPeerOfTheFrameworkContractType() {

        final TypeName type = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.client", "ClientFile");

        assertThat(KotlinTypeNames.render(type))
            .as("the shared source set cannot see a Java contract type, so a generated client must "
                + "return the hand-written Kotlin peer instead")
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpStoredFile");
    }

    @Test
    void shouldRenderTheMultiplatformPeerOfTheJobStatus() {

        final TypeName type = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.job", "JobStatus");

        assertThat(KotlinTypeNames.renderNullable(type))
            .as("a background derivation's state is read as the runtime's peer, absent when none is recorded")
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpJobStatus?");
    }
}
