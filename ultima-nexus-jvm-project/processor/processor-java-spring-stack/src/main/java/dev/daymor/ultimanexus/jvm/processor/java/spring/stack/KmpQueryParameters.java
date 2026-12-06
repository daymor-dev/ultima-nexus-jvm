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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * Renders a multiplatform client method's query parameters, which are optional
 * in a way its path parameters are not.
 *
 * <p>
 * A path parameter is part of the address and is always supplied. A query
 * parameter is a refinement — a filter, a page, a sort — so the generated
 * signature defaults every one of them to {@code null} and the request carries
 * only the ones the caller named. Kept together here because the two halves
 * have to agree: a parameter rendered as nullable must also be rendered as an
 * entry that disappears when it is absent, or the request sends the text
 * {@code "null"} as a filter value.
 * </p>
 *
 * {@snippet :
 *
 * final String declared = KmpQueryParameters.declaration(parameter.name(), parameter.type());
 *
 * final List<String> entries = KmpQueryParameters.entries(operation);
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpQueryParameters {

    /** Kotlin's map-entry infix, between a key and its value. */
    private static final String MAP_TO = "\" to ";

    /** The conversion every query value goes through before it travels. */
    private static final String TO_STRING = ".toString()";

    /** The raw types whose values travel as a repeated query key. */
    private static final Set<String> COLLECTION_TYPES
        = Set.of("java.util.List", "java.util.Set", "java.util.Collection");

    private KmpQueryParameters() {

        // Not instantiable
    }

    /**
     * Renders one nullable, defaulted declaration per query parameter.
     *
     * @param  parameter the parameter name to declare.
     * @param  type      the parameter's declared type.
     * @return           the Kotlin parameter declaration.
     */
    static String declaration(final String parameter, final TypeName type) {

        return parameter + ": " + KotlinTypeNames.renderNullable(type) + " = null";
    }

    /**
     * Returns the operation's query parameters with duplicate wire names
     * dropped, keeping the first declaration of each.
     *
     * <p>
     * The one filter both halves of the rendering consume, because they have
     * to agree: the signature dedupes what it declares, so an entry rendered
     * for a duplicate would reference a parameter that exists once and send
     * its value twice under one name — last-wins, silently.
     * </p>
     *
     * @param  operation the operation whose query parameters are filtered.
     * @return           the distinct parameters, in declaration order.
     */
    static List<ClientParameter> distinctQueryParameters(final ClientOperationDescriptor operation) {

        final Map<String, ClientParameter> distinct = new LinkedHashMap<>();

        for (final ClientParameter parameter: operation.queryParameters()) {

            distinct.putIfAbsent(parameter.wireName(), parameter);
        }
        return List.copyOf(distinct.values());
    }

    /**
     * Renders one conditional entry per query parameter, so a parameter the
     * caller left out contributes nothing rather than the text {@code "null"}.
     *
     * <p>
     * A collection-valued parameter renders as one pair per element, because
     * the server binds a repeated key natively and {@code toString()} on a
     * Kotlin list would send the literal {@code [a, b]} — brackets and all —
     * which no binder accepts.
     * </p>
     *
     * @param  operation the operation whose query parameters are rendered.
     * @return           the entry expressions, in declaration order.
     */
    static List<String> entries(final ClientOperationDescriptor operation) {

        final List<String> entries = new ArrayList<>();

        for (final ClientParameter parameter: distinctQueryParameters(operation)) {

            final Optional<TypeName> element = collectionElement(parameter.type());

            if (element.isPresent()) {

                // Parenthesised because `?:` binds looser than the `+` these terms are joined with:
                // without them the elvis fallback swallows every following term instead of this one.
                entries.add("("
                    + value(parameter)
                    + "?.map { \""
                    + parameter.wireName()
                    + MAP_TO
                    + asText("it", element.get())
                    + " } ?: emptyList())");
            } else {

                entries.add("listOfNotNull("
                    + value(parameter)
                    + "?.let { \""
                    + parameter.wireName()
                    + MAP_TO
                    + asText("it", parameter.type())
                    + " })");
            }
        }

        return entries;
    }

    static List<String> pathEntries(final ClientOperationDescriptor operation) {

        final List<String> entries = new ArrayList<>();

        for (final ClientParameter parameter: operation.pathParameters()) {

            entries.add('"' + parameter.wireName() + MAP_TO + asText(parameter.name(), parameter.type()));
        }

        return entries;
    }

    /**
     * Renders a value as the text it travels as.
     *
     * <p>
     * A value the client already holds as a Kotlin {@code String} — a string,
     * or an identifier the client types as one — travels as it is: converting
     * it again compiles, and the Kotlin compiler warns about every such call in
     * every generated client.
     * </p>
     *
     * @param  expression the Kotlin expression yielding the value.
     * @param  type       the value's declared Java type.
     * @return            the Kotlin expression yielding its text.
     */
    static String asText(final String expression, final TypeName type) {

        if (KotlinTypeNames.STRING.equals(KotlinTypeNames.render(type))) {

            return expression;
        }
        return expression + TO_STRING;
    }

    /**
     * Returns the element type of a parameter whose values travel as a repeated
     * key.
     *
     * @param  type the parameter's declared type.
     * @return      the element type, or empty when the type is not a collection.
     */
    private static Optional<TypeName> collectionElement(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized
            && COLLECTION_TYPES.contains(parameterized.rawType.canonicalName())) {

            return Optional.of(parameterized.typeArguments.getFirst());
        }
        return Optional.empty();
    }

    private static String value(final ClientParameter parameter) {

        if (parameter.isAccessor()) {

            return parameter.accessorParameter() + "?." + parameter.name() + "()";
        }

        return parameter.name();
    }
}
