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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits {@code {Entity}MapperTest} — a unit test asserting the
 * generated entity's Lombok-built {@code toBuilder()} round-trip
 * preserves every scalar property.
 *
 * <p>
 * Since the framework's adapter chain does not surface a
 * stand-alone mapper class, the test exercises the next-closest
 * vendor-neutral contract: the Lombok builder round-trip on the
 * generated entity, with the pre-populated values supplied by the
 * {@code {Entity}TestDataBuilder}. This guards against accidental
 * builder breakage during processor refactors.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MapperUnitTestEmitter {

    private MapperUnitTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the mapper unit test.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when the
     *                       entity has no scalar properties
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (metadata.properties().isEmpty()) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final ClassName builderType
            = ClassName.get(entityType.packageName(), metadata.entitySimpleName() + "TestDataBuilder");
        final String className = metadata.entitySimpleName() + "MapperTest";

        final MethodSpec test = MethodSpec.methodBuilder("shouldPreserveAllScalarPropertiesOnBuilderRoundTrip")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addAnnotation(SpringTestClassNames.JUNIT_TEST)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_DISPLAY_NAME)
                .addMember(EmitterSupport.VALUE_ATTR, "$S", "Builder round-trip preserves every scalar property")
                .build())
            .addStatement("final $T original = $T.a$L()", entityType, builderType, metadata.entitySimpleName())
            .addStatement("final $T copy = original.toBuilder().build()", entityType)
            .addStatement("$T.assertThat(copy).usingRecursiveComparison().isEqualTo(original)",
                SpringTestClassNames.ASSERTJ_ASSERTIONS)
            .build();

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Unit test for {@link $T} entity builder round-trip.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addMethod(test);
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.UNIT, profile);

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }
}
