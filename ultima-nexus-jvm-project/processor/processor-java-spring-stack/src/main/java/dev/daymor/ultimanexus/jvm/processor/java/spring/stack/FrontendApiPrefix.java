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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterSpec;

/**
 * The API prefix a generated view resolves the entity's REST endpoints against.
 *
 * <p>
 * A view links to endpoints it does not serve — a download, a change feed, a rendition — and those are
 * mounted under the application's API prefix ({@code ultima-nexus.web.api-prefix}, {@code /api} by
 * default), not at the entity's bare REST path. A link built without it answers {@code 404}. Every view
 * that links to one takes the prefix the same way, from the same property and with the same default, so
 * the views and the endpoints cannot disagree about where the API lives.
 * </p>
 *
 * {@snippet :
 *
 * constructor.addParameter(FrontendApiPrefix.parameter());
 * constructor.addStatement("enableExports($L, $L)", FrontendApiPrefix.resource(metadata.restPath()), formats);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendApiPrefix {

    /** The constructor parameter, and on the htmx controller the field, holding the prefix. */
    static final String NAME = "apiPrefix";

    /** The property supplying the prefix, with the framework's default. */
    static final String VALUE = "${ultima-nexus.web.api-prefix:/api}";

    /** The {@code @Value} member naming the property expression. */
    private static final String VALUE_MEMBER = "value";

    private FrontendApiPrefix() {

        // Not instantiable
    }

    /**
     * The constructor parameter receiving the prefix.
     *
     * @return the {@code @Value}-annotated parameter.
     */
    static ParameterSpec parameter() {

        return ParameterSpec.builder(ClassName.get(String.class), NAME, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.SPRING_VALUE).addMember(VALUE_MEMBER, "$S", VALUE).build())
            .build();
    }

    /**
     * The field holding the prefix on a view that keeps it.
     *
     * @return the private final field.
     */
    static FieldSpec field() {

        return FieldSpec.builder(ClassName.get(String.class), NAME, Modifier.PRIVATE, Modifier.FINAL).build();
    }

    /**
     * An endpoint path under the prefix, as an expression.
     *
     * @param  path the path below the prefix, such as {@code /orders} or {@code /orders/stream}.
     * @return      the expression {@code apiPrefix + "<path>"}.
     */
    static CodeBlock resource(final String path) {

        return CodeBlock.of("$N + $S", NAME, path);
    }
}
