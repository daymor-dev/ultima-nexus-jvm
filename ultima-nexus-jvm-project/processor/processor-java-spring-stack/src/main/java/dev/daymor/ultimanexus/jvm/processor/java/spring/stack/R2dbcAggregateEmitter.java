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

import java.util.Map;
import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the grouped aggregate surface of the generated reactive R2DBC output
 * adapter.
 *
 * <p>
 * The adapter holds an {@code R2dbcAggregateExecutor} bound to its template and
 * fulfils the reactive aggregate port by delegating to it. An owned entity
 * fulfils the scope-taking port instead, composing the caller's owner predicate
 * with the filter before the executor sees it — the same narrowed criteria the
 * owned count uses, so a total never covers rows the listing withholds.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcAggregateEmitter aggregate = new R2dbcAggregateEmitter(ownership);
 * builder.addField(aggregate.field()).addMethod(aggregate.method());
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcAggregateEmitter {

    /** The injected aggregate-executor field name. */
    static final String FIELD_NAME = "aggregateExecutor";

    /** The aggregate-request parameter name. */
    private static final String AGGREGATE_PARAM = "aggregate";

    /** The filter parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The {@code ReactorFlow} method converting the Reactor publisher at the port boundary. */
    private static final String TO_FLOW = "toFlow";

    /** Emits the row-ownership narrowing the owned aggregate applies. */
    private final R2dbcOwnershipEmitter ownership;

    /**
     * Creates an emitter for the entity the ownership emitter describes.
     *
     * @param ownershipEmitter the entity's row-ownership emitter.
     */
    R2dbcAggregateEmitter(final R2dbcOwnershipEmitter ownershipEmitter) {

        this.ownership = ownershipEmitter;
    }

    /**
     * The aggregate output port the composed port interface extends.
     *
     * @param  idType the entity's boxed id type.
     * @return        the owned or unowned aggregate port.
     */
    TypeName port(final TypeName idType) {

        return ParameterizedTypeName.get(ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_AGGREGATE_OWNED,
            R2dbcClassNames.REACTIVE_OUTPUT_PORT_AGGREGATE_FILTERED), idType);
    }

    /**
     * The executor field the adapter holds.
     *
     * @return the field specification.
     */
    FieldSpec field() {

        return FieldSpec.builder(executorType(), FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL).build();
    }

    /**
     * The constructor statement binding the executor to the adapter's template.
     *
     * @param  templateField the adapter's template field name.
     * @param  standing      the standing-criteria argument that confines the executor to the visible rows of a
     *                       soft-deleting entity, or an empty block.
     * @return               the assignment statement.
     */
    CodeBlock initializer(final String templateField, final CodeBlock standing) {

        return CodeBlock.of("this.$N = new $T<>($N, $T.class$L)", FIELD_NAME, R2dbcClassNames.R2DBC_AGGREGATE_EXECUTOR,
            templateField, ownership.entityType(), standing);
    }

    /**
     * The {@code aggregate} method fulfilling the aggregate port.
     *
     * @return the method specification.
     */
    MethodSpec method() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(AGGREGATE_PARAM)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), rowType()));

        if (ownership.applies()) {

            method.addParameter(ownership.scopeParameter());
        }
        method.addParameter(finalParameter(SpringClassNames.AGGREGATE_REQUEST, AGGREGATE_PARAM))
            .addParameter(finalParameter(SpringClassNames.FILTER_REQUEST, FILTER_PARAM));

        if (ownership.applies()) {

            // Composed from the scope the caller handed in, not resolved here: the subscriber is the
            // database client's own pipeline, which carries none of the request's context.
            final CodeBlock aggregated = CodeBlock.of("$N.aggregateMatching($N, $L)", FIELD_NAME, AGGREGATE_PARAM,
                ownership.narrowedCriteria(FILTER_PARAM));

            return method
                .addStatement("return $T.$N($L)", ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                    ownership.reach(FILTER_PARAM, aggregated, true))
                .build();
        }
        return method
            .addStatement("return $T.$N($N.aggregate($N, $N))", ReactorClassNames.REACTOR_FLOW, TO_FLOW, FIELD_NAME,
                AGGREGATE_PARAM, FILTER_PARAM)
            .build();
    }

    private static ParameterSpec finalParameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }

    private TypeName executorType() {

        return ParameterizedTypeName.get(R2dbcClassNames.R2DBC_AGGREGATE_EXECUTOR, ownership.entityType());
    }

    private static TypeName rowType() {

        return ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class),
            ClassName.OBJECT.annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()));
    }
}
