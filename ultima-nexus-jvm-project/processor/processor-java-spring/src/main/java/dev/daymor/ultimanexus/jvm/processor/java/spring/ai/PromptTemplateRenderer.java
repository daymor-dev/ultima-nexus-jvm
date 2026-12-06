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

package dev.daymor.ultimanexus.jvm.processor.java.spring.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Renders a {@code @CallAi} prompt template into a JavaPoet expression that
 * builds the prompt text from an entity instance at runtime.
 *
 * <p>
 * A template such as {@code "Summarize: {body}"} is compiled, at code-gen
 * time, into a string-concatenation expression — {@code "Summarize: " +
 * model.getBody()} — where each {@code {field}} placeholder becomes a getter
 * call on the supplied model variable. Literal segments are emitted as string
 * literals and field segments as getter calls, so no template engine runs at
 * runtime and the prompt is a plain {@code String} expression.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock prompt = PromptTemplateRenderer.render("Summarize: {body}", "model");
 * // -> "Summarize: " + model.getBody()
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PromptTemplateRenderer {

    /** Matches a {@code {field}} placeholder, capturing the field name. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z_][a-zA-Z0-9_]*)}");

    private PromptTemplateRenderer() {

        // Not instantiable
    }

    /**
     * Renders the template into a string-valued expression over the model
     * variable.
     *
     * <p>
     * An empty template renders to an empty string literal. A template with
     * no placeholders renders to a single string literal. Otherwise the
     * literal and getter segments are joined with {@code +}.
     * </p>
     *
     * @param  template the prompt template with {@code {field}} placeholders.
     * @param  modelVar the name of the model variable getters are called on.
     * @return          the rendered string expression.
     */
    public static CodeBlock render(final String template, final String modelVar) {

        final List<CodeBlock> segments = new ArrayList<>();
        final Matcher matcher = PLACEHOLDER.matcher(template);
        int cursor = 0;

        while (matcher.find()) {

            if (matcher.start() > cursor) {

                segments.add(CodeBlock.of("$S", template.substring(cursor, matcher.start())));
            }
            segments.add(CodeBlock.of("$N.get$L()", modelVar, NamingConventions.capitalize(matcher.group(1))));
            cursor = matcher.end();
        }

        if (cursor < template.length()) {

            segments.add(CodeBlock.of("$S", template.substring(cursor)));
        }

        if (segments.isEmpty()) {

            return CodeBlock.of("$S", "");
        }
        return CodeBlock.join(segments, " + ");
    }
}
