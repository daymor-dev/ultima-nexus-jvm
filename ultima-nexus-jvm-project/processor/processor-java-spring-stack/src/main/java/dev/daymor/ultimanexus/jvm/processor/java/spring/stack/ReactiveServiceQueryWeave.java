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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Weaves the query surfaces — the filtered count and the grouped aggregate —
 * into the generated reactive application service.
 *
 * <p>
 * Each surface adds its service interface and the accessor naming the output
 * port the service delegates to. An owned entity takes the scope-taking peers
 * of both, so the count and the aggregate narrow on the same scope as the
 * listing: a total that covered rows the caller cannot read would disagree with
 * the page it describes.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveServiceQueryWeave(metadata, "outputPort", surfaces).addTo(builder);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceClassGenerator
 * @since  0.9.0
 */
final class ReactiveServiceQueryWeave {

    /** The scope parameter name on the scope-taking count overload. */
    private static final String SCOPE_PARAM = "scope";

    /** The filter parameter name on both count overloads. */
    private static final String FILTER_PARAM = "filter";

    /** Returns a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity whose service is woven. */
    private final EntityMetadata metadata;

    /** The injected output-port field every accessor returns. */
    private final String outputPortField;

    /** The query surfaces the entity exposes. */
    private final Surfaces surfaces;

    /**
     * Creates the weave.
     *
     * @param entityMetadata the entity metadata.
     * @param outputPort     the injected output-port field name.
     * @param querySurfaces  the query surfaces the entity exposes.
     */
    ReactiveServiceQueryWeave(
        final EntityMetadata entityMetadata, final String outputPort, final Surfaces querySurfaces) {

        this.metadata = entityMetadata;
        this.outputPortField = outputPort;
        this.surfaces = querySurfaces;
    }

    /**
     * Adds the enabled surfaces' service interfaces and accessors to the service.
     *
     * @param builder the service class under construction.
     */
    void addTo(final TypeSpec.Builder builder) {

        final TypeName idType = metadata.boxedIdType();

        if (surfaces.count()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_COUNT_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_COUNT_FILTERED), idType));
            builder.addMethod(
                accessor(forOwnership("getReactiveOutputPortCountOwned", "getReactiveOutputPortCountFiltered"),
                    ParameterizedTypeName.get(forOwnership(R2dbcClassNames.REACTIVE_OUTPUT_PORT_COUNT_OWNED,
                        R2dbcClassNames.REACTIVE_OUTPUT_PORT_COUNT_FILTERED), idType)));

            if (metadata.operations().hasFindAll()) {

                builder.addMethod(countMatchingMethod());
            }
        }

        if (surfaces.aggregate()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(forOwnership(ReactiveStackClassNames.REACTIVE_SERVICE_AGGREGATE_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_AGGREGATE_FILTERED), idType));
            builder.addMethod(
                accessor(forOwnership("getReactiveOutputPortAggregateOwned", "getReactiveOutputPortAggregateFiltered"),
                    ParameterizedTypeName.get(forOwnership(R2dbcClassNames.REACTIVE_OUTPUT_PORT_AGGREGATE_OWNED,
                        R2dbcClassNames.REACTIVE_OUTPUT_PORT_AGGREGATE_FILTERED), idType)));
        }
    }

    // The page envelope's total comes from the same count port the count endpoint uses; an entity
    // without that port yields a page with no total instead. An owned entity overrides the
    // scope-taking overload, or its page would report how many rows exist rather than how many it
    // is showing.
    private MethodSpec countMatchingMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("countMatching")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), ClassName.get(Long.class)));

        if (metadata.owned()) {

            return method.addParameter(ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_SCOPE, SCOPE_PARAM)
                .addModifiers(Modifier.FINAL)
                .build()).addParameter(filterParameter()).addStatement("return count(scope, filter)").build();
        }

        return method.addParameter(filterParameter()).addStatement("return count(filter)").build();
    }

    private ClassName forOwnership(final ClassName ownedType, final ClassName plainType) {

        if (metadata.owned()) {

            return ownedType;
        }

        return plainType;
    }

    private String forOwnership(final String ownedName, final String plainName) {

        if (metadata.owned()) {

            return ownedName;
        }

        return plainName;
    }

    private MethodSpec accessor(final String name, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, outputPortField)
            .build();
    }

    private static ParameterSpec filterParameter() {

        return ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    /**
     * The query surfaces an entity's reactive service exposes.
     *
     * @param count     whether the filtered count surface is enabled.
     * @param aggregate whether the grouped aggregate surface is enabled.
     */
    record Surfaces(boolean count, boolean aggregate) {}
}
