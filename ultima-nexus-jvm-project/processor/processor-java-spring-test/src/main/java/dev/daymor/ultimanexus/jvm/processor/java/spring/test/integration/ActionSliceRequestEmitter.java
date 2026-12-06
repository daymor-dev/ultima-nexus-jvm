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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.Locale;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the body of one action controller-slice test method: it drives
 * the action's HTTP endpoint through {@code MockMvc} and asserts the
 * request binds to a registered handler of the right verb (neither
 * {@code 404 Not Found} nor {@code 405 Method Not Allowed}).
 *
 * <p>
 * The slice deliberately asserts <em>binding</em> rather than a precise
 * status: the action's input adapter is mocked, so a precise body-driven
 * status would assert the mock, not the controller. The full status /
 * body contract per shape is covered end-to-end by the generated
 * functional test; here the value is proving the woven endpoint is
 * registered at the expected path and method.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ActionSliceRequestEmitter {

    /** Path-id placeholder used for a target-operating action. */
    private static final String SAMPLE_ID = "00000000-0000-0000-0000-000000000000";

    /** HTTP status meaning the path was not registered. */
    private static final int NOT_FOUND = 404;

    /** HTTP status meaning the path is registered but not for this verb. */
    private static final int METHOD_NOT_ALLOWED = 405;

    private ActionSliceRequestEmitter() {

        // Not instantiable
    }

    static void emit(final MethodSpec.Builder method, final EntityMetadata metadata, final ActionDescriptor action) {

        final String body = requestBody(action);
        method.addStatement("final var result = $N.perform($L).andReturn()", "mockMvc",
            requestBuilder(metadata, action, body));
        method.addStatement("$T.assertThat(result.getResponse().getStatus()).isNotEqualTo($L).isNotEqualTo($L)",
            SpringTestClassNames.ASSERTJ_ASSERTIONS, NOT_FOUND, METHOD_NOT_ALLOWED);
    }

    private static CodeBlock requestBuilder(
        final EntityMetadata metadata, final ActionDescriptor action, @Nullable final String body) {

        final CodeBlock.Builder builder = CodeBlock.builder();
        builder.add("$T.$L($S)", SpringTestClassNames.MOCK_MVC_REQUEST_BUILDERS,
            action.httpMethod().toLowerCase(Locale.ROOT), uri(metadata, action));

        if (body != null) {

            builder.add(".contentType($T.APPLICATION_JSON).content($S)", SpringTestClassNames.MEDIA_TYPE, body);
        }
        return builder.build();
    }

    private static String uri(final EntityMetadata metadata, final ActionDescriptor action) {

        if (action.operatesOnTarget()) {

            return metadata.restPath() + "/" + SAMPLE_ID + "/" + action.pathSegment();
        }
        return metadata.restPath() + "/" + action.pathSegment();
    }

    static @Nullable String requestBody(final ActionDescriptor action) {

        if (action.parameters().isEmpty()) {

            return null;
        }
        final StringBuilder json = new StringBuilder("{");
        boolean first = true;

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            if (!first) {

                json.append(',');
            }
            json.append('"')
                .append(parameter.name())
                .append("\":")
                .append(ActionSampleLiteral.jsonValue(parameter.type(), parameter.name()));
            first = false;
        }
        return json.append('}').toString();
    }
}
