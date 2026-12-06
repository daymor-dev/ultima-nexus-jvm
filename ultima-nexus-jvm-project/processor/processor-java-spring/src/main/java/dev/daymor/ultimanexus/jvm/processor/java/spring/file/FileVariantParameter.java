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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.SpringOpenApiClassNames;

/**
 * The {@code {variant}} path parameter of a derived attachment's read, shared by the blocking and the
 * non-blocking controllers.
 *
 * <p>
 * When the declaration fixes the variant names — an {@code @ImageRenditions} attachment's — the parameter
 * carries them as the OpenAPI schema's allowed values, so the published contract lists the variants a client
 * may ask for instead of an open string the server answers with 404.
 * </p>
 *
 * {@snippet :
 *
 * ParameterSpec variant = FileVariantParameter.of(SpringFileClassNames.PATH_VARIABLE, "variant", shape.variants());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class FileVariantParameter {

    private FileVariantParameter() {

        // Not instantiable
    }

    /**
     * The variant path parameter.
     *
     * @param  pathVariable the stack's path-variable annotation.
     * @param  name         the parameter's name, which is also the path variable's.
     * @param  variants     the variant names the declaration fixes, or empty when they are named at runtime.
     * @return              the parameter.
     */
    public static ParameterSpec of(final ClassName pathVariable, final String name, final List<String> variants) {

        final ParameterSpec.Builder parameter
            = ParameterSpec.builder(TypeName.get(String.class), name).addAnnotation(pathVariable);

        if (!variants.isEmpty()) {

            final CodeBlock.Builder allowed = CodeBlock.builder().add("{");

            for (int index = 0; index < variants.size(); index++) {

                if (index > 0) {

                    allowed.add(", ");
                }
                allowed.add("$S", variants.get(index));
            }
            parameter.addAnnotation(AnnotationSpec.builder(SpringOpenApiClassNames.PARAMETER)
                .addMember("schema", "$L",
                    AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
                        .addMember("allowableValues", allowed.add("}").build())
                        .build())
                .build());
        }

        return parameter.build();
    }

    /**
     * Writes the test that a requested variant name is not one the entity declares.
     *
     * <p>
     * The declared names are the only variants an owner can hold, so a name outside them is an unknown address (404)
     * and never a record that merely holds no file (204). Nothing is written for an entity that declares no names.
     * </p>
     *
     * {@snippet :
     *
     * CodeBlock guard = FileVariantParameter.refuseUndeclared("variant", List.of("512"), CodeBlock.of("return null"));
     * }
     *
     * @param  name     the variable holding the requested name.
     * @param  variants the declared names.
     * @param  refusal  the statement that answers 404.
     * @return          the guard, nothing when no names are declared.
     */
    public static CodeBlock refuseUndeclared(final String name, final List<String> variants, final CodeBlock refusal) {

        final CodeBlock.Builder guard = CodeBlock.builder();

        undeclared(name, variants).ifPresent(
            undeclared -> guard.beginControlFlow("if ($L)", undeclared).addStatement(refusal).endControlFlow());
        return guard.build();
    }

    private static Optional<CodeBlock> undeclared(final String name, final List<String> variants) {

        if (variants.isEmpty()) {

            return Optional.empty();
        }
        final CodeBlock.Builder names = CodeBlock.builder();

        for (int index = 0; index < variants.size(); index++) {

            if (index > 0) {

                names.add(", ");
            }
            names.add("$S", variants.get(index));
        }
        return Optional.of(CodeBlock.of("!$T.of($L).contains($N)", List.class, names.build(), name));
    }
}
