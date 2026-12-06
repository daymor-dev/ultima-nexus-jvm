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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTObservabilityTest} template-method bodies on a
 * generated {@code {Entity}FT} for an {@code @Observed} entity.
 *
 * <p>
 * The suite asserts that routing {@code save} and {@code findAll}
 * through the HTTP stack records a framework Micrometer observation
 * tagged with the entity prefix, operation, and layer. It therefore
 * applies only when the entity carries {@code @Observed} and exposes
 * both a {@code save} and a {@code findAll} operation (the two the
 * suite exercises), and when the {@code @Observed} configuration
 * actually observes both methods.
 * </p>
 *
 * <p>
 * The observation prefix mirrors the generator's service-side rule:
 * the explicit {@code @Observed(spanName = ...)} when set, otherwise
 * the decapitalised entity simple name.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ObservabilityAccessMethods {

    /** Codegen literal for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    /** The {@code save} service method name. */
    private static final String SAVE_METHOD = "save";

    /** The {@code findAll} service method name. */
    private static final String FIND_ALL_METHOD = "findAll";

    private ObservabilityAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the observability suite applies to the entity.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the entity is observed and
     *                  both observed operations surface
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!flags.behaviour().isObserved() || !flags.writes().hasSave() || !flags.reads().hasFindAll()) {

            return false;
        }
        final ObservedConfig observed = metadata.dtoContext().observedConfig();
        return observed.observes(SAVE_METHOD) && observed.observes(FIND_ALL_METHOD);
    }

    /**
     * Adds the observability template methods to the FT builder when
     * the suite applies. The autowired {@code TestObservationRegistry}
     * field and the {@code @Import} / property wiring are contributed
     * by the emitter.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(getObservationRegistryMethod());
        typeBuilder.addMethod(getObservedPrefixMethod(metadata));
        typeBuilder.addMethod(getSaveRequestBodyMethod(metadata));
    }

    private static MethodSpec getObservationRegistryMethod() {

        return MethodSpec.methodBuilder("getObservationRegistry")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.TEST_OBSERVATION_REGISTRY)
            .addStatement("return registry")
            .build();
    }

    private static MethodSpec getObservedPrefixMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("getObservedPrefix")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, observedPrefix(metadata))
            .build();
    }

    private static MethodSpec getSaveRequestBodyMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("getSaveRequestBody")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, FtRequestBodyEmitter.bodyObject(metadata, false))
            .build();
    }

    private static String observedPrefix(final EntityMetadata metadata) {

        final ObservedConfig observed = metadata.dtoContext().observedConfig();

        if (observed.spanName().isBlank()) {

            return NamingConventions.decapitalize(metadata.entitySimpleName());
        }
        return observed.spanName();
    }
}
