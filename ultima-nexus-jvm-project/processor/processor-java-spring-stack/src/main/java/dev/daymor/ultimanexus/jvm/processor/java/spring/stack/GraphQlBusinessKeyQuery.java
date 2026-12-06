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

import java.util.LinkedHashMap;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;

/**
 * Builds the {@code Query} resolver reading one row by its business key.
 *
 * <p>
 * The resolver takes one argument per key property, typed like the property so the engine coerces each. A one-property
 * key reaches the service as the value itself, a compound key as the insertion-ordered map the REST route assembles,
 * and the service applies the same scope and not-found answer as it does to the REST lookup.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec.Builder resolver = GraphQlBusinessKeyQuery.resolver(surface, answers, entityType, "service");
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlControllerClassGenerator
 * @since  0.9.0
 */
final class GraphQlBusinessKeyQuery {

    /** The local variable holding a compound key. */
    private static final String KEY = "businessKey";

    private GraphQlBusinessKeyQuery() {

        // Not instantiable
    }

    /**
     * Builds the resolver.
     *
     * @param  surface      the entity's GraphQL surface, whose entity declares a business key.
     * @param  answers      how the resolver answers on the entity's stack.
     * @param  entityType   the entity type the resolver returns.
     * @param  serviceField the resolver's service field.
     * @return              the resolver, not yet guarded.
     */
    static MethodSpec.Builder resolver(
        final GraphQlSurface surface, final GraphQlResolverAnswers answers, final ClassName entityType,
        final String serviceField) {

        final BusinessKeyField key = surface.metadata().businessKey();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(surface.businessKeyFieldName())
            .addAnnotation(GraphQlStackClassNames.QUERY_MAPPING)
            .addModifiers(Modifier.PUBLIC)
            .returns(answers.single(entityType));

        for (final BusinessKeyField.Component component: key.components()) {

            method.addParameter(GraphQlResolverArguments.argument(component.type(), component.fieldName()));
        }
        final String lookup;

        if (key.isCompound()) {

            method.addStatement("final $T<$T, $T> $N = new $T<>()", Map.class, String.class, Object.class, KEY,
                LinkedHashMap.class);

            for (final BusinessKeyField.Component component: key.components()) {

                method.addStatement("$N.put($S, $N)", KEY, component.fieldName(), component.fieldName());
            }
            lookup = KEY;
        } else {

            lookup = key.components().getFirst().fieldName();
        }
        return method.addStatement(answers.returning(CodeBlock.of("$N.findByBusinessKey($N)", serviceField, lookup)));
    }
}
