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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Shared utility for adding custom dependency fields, constructor
 * parameters, and getter methods to generated classes.
 *
 * <p>
 * When a Tier 1 custom base interface declares abstract getter
 * methods (e.g., {@code SearchService getSearchService()}), the
 * generator adds:
 * </p>
 * <ul>
 * <li>A {@code private final} field for each dependency</li>
 * <li>A constructor parameter for Spring injection</li>
 * <li>An {@code @Override} getter method returning the field</li>
 * </ul>
 *
 * {@snippet :
 * CustomDependencySupport.addCustomDependencies(builder, constructor, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CustomDependencySupport {

    /** JavaPoet return statement template. */
    private static final String RETURN_FIELD = "return $N";

    private CustomDependencySupport() {}

    /**
     * Adds custom dependency fields and getter methods to the
     * generated class builder, and constructor parameters to the
     * given constructor builder.
     *
     * <p>
     * Dependencies whose field name matches
     * {@code existingFieldName} are skipped (the generator already
     * provides that field). Only the getter override is added.
     * </p>
     *
     * @param classBuilder       the class being generated
     * @param constructorBuilder the constructor being generated
     * @param metadata           the entity metadata containing
     *                           custom dependencies
     * @param existingFieldName  the field name already created by
     *                           the generator for the layer
     *                           dependency
     */
    static void addCustomDependencies(
        final TypeSpec.Builder classBuilder, final MethodSpec.Builder constructorBuilder, final EntityMetadata metadata,
        final String existingFieldName) {

        final List<CustomDependency> deps = metadata.customDependencies();

        for (final CustomDependency dep: deps) {

            if (dep.fieldName().equals(existingFieldName)) {

                classBuilder.addMethod(MethodSpec.methodBuilder(dep.getterName())
                    .addAnnotation(Override.class)
                    .addModifiers(Modifier.PUBLIC)
                    .returns(dep.typeName())
                    .addStatement(RETURN_FIELD, dep.fieldName())
                    .build());
                continue;
            }

            classBuilder
                .addField(FieldSpec.builder(dep.typeName(), dep.fieldName(), Modifier.PRIVATE, Modifier.FINAL).build());

            constructorBuilder.addParameter(
                ParameterSpec.builder(dep.typeName(), dep.fieldName()).addModifiers(Modifier.FINAL).build());
            constructorBuilder.addStatement("this.$N = $N", dep.fieldName(), dep.fieldName());

            classBuilder.addMethod(MethodSpec.methodBuilder(dep.getterName())
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(dep.typeName())
                .addStatement(RETURN_FIELD, dep.fieldName())
                .build());
        }
    }
}
