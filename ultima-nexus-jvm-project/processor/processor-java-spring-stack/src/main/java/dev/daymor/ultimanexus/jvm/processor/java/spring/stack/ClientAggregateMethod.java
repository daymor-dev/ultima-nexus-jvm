/*
 * Copyright (C) 2026 daymor.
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

import java.util.Map;
import java.util.function.Consumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits the {@code aggregate} method of an entity's typed Java client.
 *
 * <p>
 * The method takes the generated {@code {Entity}AggregateRequest} record - the same allowlisted record the server
 * binds - and the entity's filter record, sends the projections and group-by fields as the repeated
 * {@code aggregate} and {@code groupBy} query parameters, and answers the rows as name-to-value maps, the shape the
 * server writes them in.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec aggregate = ClientAggregateMethod.of(metadata, request, filters, filterParameter);
 *
 * // public List<Map<String, Object>> aggregate(CompanyAggregateRequest aggregate, CompanyFilterRequest filter)
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientListMethods
 * @since  0.9.0
 */
final class ClientAggregateMethod {

    /** The method name, its request parameter, and the query parameter and record component of the projections. */
    private static final String AGGREGATE = "aggregate";

    /** The query parameter and record component carrying the group-by fields. */
    private static final String GROUP_BY = "groupBy";

    /** The response local. */
    private static final String RESPONSE = "response";

    /** JavaPoet format binding a repeated query parameter to a record component. */
    private static final String REPEATED_FORMAT = ".queryParameters($S, $N.$N())";

    private ClientAggregateMethod() {

        // Not instantiable
    }

    /**
     * Builds the method.
     *
     * @param  metadata        the entity.
     * @param  request         the started request builder, targeting the aggregate route.
     * @param  filters         appends the filter record's components as query parameters.
     * @param  filterParameter the filter record parameter.
     * @return                 the method.
     */
    static MethodSpec of(
        final EntityMetadata metadata, final CodeBlock.Builder request, final Consumer<CodeBlock.Builder> filters,
        final ParameterSpec filterParameter) {

        final ParameterizedTypeName row
            = ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class), ClassName.OBJECT);
        final ParameterizedTypeName rows = ParameterizedTypeName.get(ClientClassNames.LIST, row);
        request.add(REPEATED_FORMAT, AGGREGATE, AGGREGATE, AGGREGATE)
            .add(REPEATED_FORMAT, GROUP_BY, AGGREGATE, GROUP_BY);
        filters.accept(request);
        request.add(".responseType($T.class)", ClientClassNames.LIST)
            .add(".elementType($T.class)", Map.class)
            .add(".build()");

        return MethodSpec.methodBuilder(AGGREGATE)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(SuppressWarnings.class).addMember("value", "$S", "unchecked").build())
            .returns(rows)
            .addParameter(ParameterSpec.builder(DomainTypes.aggregateRequestOf(metadata), AGGREGATE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(filterParameter)
            .addStatement("final $T $N = transport.send($L)", ClientClassNames.CLIENT_RESPONSE, RESPONSE,
                request.build())
            .addStatement("return ($T) $N.body()", rows, RESPONSE)
            .build();
    }
}
