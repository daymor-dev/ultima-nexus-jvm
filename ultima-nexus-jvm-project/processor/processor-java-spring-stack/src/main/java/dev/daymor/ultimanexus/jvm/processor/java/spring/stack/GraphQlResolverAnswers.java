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

import java.util.Objects;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Shapes what a generated GraphQL resolver answers with: the service's value
 * on the blocking stack, a {@code Mono} of it on the reactive one.
 *
 * <p>
 * The reactive service answers a {@code java.util.concurrent.Flow} publisher,
 * which Spring for GraphQL does not adapt, so each call crosses into Reactor
 * through {@code ReactorFlow} — the crossing that keeps the subscriber context,
 * and with it the security context the role guard reads. Kept apart from the
 * resolver generator so each operation states what it calls, and this class
 * alone decides how the answer is carried.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlResolverAnswers answers = new GraphQlResolverAnswers(true);
 * method.returns(answers.single(entityType)).addStatement(answers.returning(CodeBlock.of("service.findById(id)")));
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlControllerClassGenerator
 * @since  0.9.0
 */
final class GraphQlResolverAnswers {

    /** Whether the entity is served by the reactive stack. */
    private final boolean reactive;

    /**
     * Creates the answers for one entity.
     *
     * @param reactive whether the entity is served by the reactive stack.
     */
    GraphQlResolverAnswers(final boolean reactive) {

        this.reactive = reactive;
    }

    /**
     * Returns the statement answering a list query with the connection
     * assembled from the page the service reads.
     *
     * <p>
     * A reactive service with a collection read always serves a page, filtered
     * or not, so an unfiltered reactive list asks for the page with an empty
     * filter. A blocking entity whose stack has no filter chain serves only the
     * unfiltered read, so the resolver asks for exactly that rather than for a
     * filtered read its service does not implement.
     * </p>
     *
     * @param  service   the service the resolver drives.
     * @param  assembler the connection-assembler field.
     * @param  criteria  the bound filter, or {@code null} when the list takes
     *                   none.
     * @return           the {@code return} statement.
     */
    CodeBlock listing(final CodeBlock service, final String assembler, final @Nullable CodeBlock criteria) {

        if (reactive) {

            return CodeBlock.of("return $T.toMono($L.findAllPage($L, query)).map($N::assemble)",
                ReactorClassNames.REACTOR_FLOW, service, Objects.requireNonNullElseGet(criteria,
                    () -> CodeBlock.of("$T.empty()", SpringClassNames.FILTER_REQUEST)),
                assembler);
        }

        if (criteria == null) {

            return CodeBlock.of("return $N.assemble($L.findAll(query))", assembler, service);
        }
        return CodeBlock.of("return $N.assemble($L.findAll($L, query))", assembler, service, criteria);
    }

    /**
     * Returns the type a resolver answers a single value of the given type
     * with.
     *
     * @param  type the value's type.
     * @return      the type itself, or a {@code Mono} of it.
     */
    TypeName single(final TypeName type) {

        if (reactive) {

            return ParameterizedTypeName.get(ReactorClassNames.MONO, type.box());
        }
        return type;
    }

    /**
     * Returns the statement answering with a service call's result.
     *
     * @param  call the service call.
     * @return      the {@code return} statement.
     */
    CodeBlock returning(final CodeBlock call) {

        if (reactive) {

            return CodeBlock.of("return $T.toMono($L)", ReactorClassNames.REACTOR_FLOW, call);
        }
        return CodeBlock.of("return $L", call);
    }

    /**
     * Completes a delete mutation, which answers {@code true} once the row is
     * gone.
     *
     * @param  delete the mutation being built.
     * @param  call   the service's delete call.
     * @return        the same builder.
     */
    MethodSpec.Builder delete(final MethodSpec.Builder delete, final CodeBlock call) {

        if (reactive) {

            return delete.returns(single(TypeName.BOOLEAN))
                .addStatement("return $T.toMono($L).thenReturn(true)", ReactorClassNames.REACTOR_FLOW, call);
        }
        return delete.returns(TypeName.BOOLEAN).addStatement(call).addStatement("return true");
    }
}
