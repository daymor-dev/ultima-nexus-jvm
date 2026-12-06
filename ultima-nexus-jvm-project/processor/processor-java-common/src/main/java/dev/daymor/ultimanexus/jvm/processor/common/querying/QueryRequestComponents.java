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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

/**
 * Computes the ordered wire components of an entity's generated
 * {@code {Entity}FilterRequest} from a {@link QueryConfig}.
 *
 * <p>
 * The single source of truth for the typed filter's shape: one component per
 * {@code (property, operator)} pair (named by the active
 * {@link ComponentNamingPolicy}) plus the trailing {@code or} composition flag.
 * Both {@link QueryRequestRecordGenerator} (which emits the record) and a typed
 * client generator (which flattens the filter into query parameters) read the
 * same list, so the record's components and the client's query keys never
 * drift.
 * </p>
 *
 * {@snippet :
 *
 * List<QueryRequestComponent> components = QueryRequestComponents.of(queryConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    QueryRequestComponent
 * @since  0.9.0
 */
public final class QueryRequestComponents {

    /** Wire-form name of the top-level OR-composition flag component. */
    public static final String OR_FLAG_NAME = "or";

    /** Synthetic operator label carried by the OR-flag component. */
    public static final String OR_FLAG_LABEL = "_OR_FLAG";

    private QueryRequestComponents() {

        // Not instantiable
    }

    /**
     * Returns the ordered wire components for the given query configuration,
     * using the default camel-case naming policy.
     *
     * @param  config the query configuration.
     * @return        the ordered components, ending with the {@code or} flag.
     */
    public static List<QueryRequestComponent> of(final QueryConfig config) {

        return of(config, new CamelCaseComponentNamingPolicy());
    }

    /**
     * Returns the ordered wire components for the given query configuration
     * and naming policy.
     *
     * @param  config the query configuration.
     * @param  policy the component naming policy.
     * @return        the ordered components, ending with the {@code or} flag.
     */
    public static List<QueryRequestComponent> of(final QueryConfig config, final ComponentNamingPolicy policy) {

        final List<QueryRequestComponent> components = new ArrayList<>();

        for (final QueryableProperty property: config.properties()) {

            for (final String operatorName: property.operators()) {

                append(components, property, operatorName, policy);
            }
        }
        components.add(new QueryRequestComponent(OR_FLAG_NAME, ClassName.get(Boolean.class), OR_FLAG_LABEL, ""));
        return components;
    }

    private static void append(
        final List<QueryRequestComponent> sink, final QueryableProperty property, final String op,
        final ComponentNamingPolicy policy) {

        final TypeName boxedType = property.javaType().box();
        final QueryOperatorShape.ComponentContext context
            = new QueryOperatorShape.ComponentContext(op, boxedType, policy);
        QueryOperatorShape.classify(op).contribute(sink, context, property.dottedPath());
    }
}
