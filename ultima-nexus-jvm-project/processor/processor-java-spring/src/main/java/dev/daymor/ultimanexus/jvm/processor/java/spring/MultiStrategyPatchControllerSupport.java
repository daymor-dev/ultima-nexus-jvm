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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

/**
 * Code-generation helper that injects the two runtime
 * dependencies and emits the three accessor methods required by
 * the multi-strategy PATCH controller base interfaces.
 *
 * <p>
 * The multi-strategy controller surface needs the shared
 * {@code PatchPayloadParser} façade plus the per-entity
 * {@code MergeDtoPatchParser<?>} (the partial-DTO parser is
 * parameterised by the entity's DTO type, so each entity gets its
 * own bean). Centralising the emission here keeps
 * {@code ControllerClassGenerator} focused on the dispatch
 * decision and not the mechanical accessor shapes.
 * </p>
 *
 * <p>
 * The accessors are transport-neutral — they name the parsing façade and the
 * strategy allow-list, neither of which knows whether the controller consuming
 * them is a servlet or a reactive one — so the reactive PATCH controller
 * generator emits exactly the same set.
 * </p>
 *
 * {@snippet :
 *
 * MultiStrategyPatchControllerSupport.addPayloadParsingAccessors(builder, metadata.patch().allowed());
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.PatchInfo
 * @since  0.9.0
 */
public final class MultiStrategyPatchControllerSupport {

    /** {@code PatchPayloadParser} façade field / constructor param name. */
    private static final String PAYLOAD_PARSER_FIELD = "patchPayloadParser";

    /** Per-entity Merge-DTO parser field / constructor param name. */
    private static final String MERGE_DTO_PARSER_FIELD = "mergeDtoPatchParser";

    /** Field-getter return template. */
    private static final String GETTER_RETURN_TEMPLATE = "return $N";

    private MultiStrategyPatchControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds only the patch-payload parsing accessors (the
     * {@code PatchPayloadParser} façade getter, the allowed-strategy
     * literal, and the per-entity {@code MergeDtoPatchParser<?>}
     * getter) to the generated controller, without the
     * {@code buildPrecondition} override. Used by the filtered PATCH
     * controller surface ({@code MvcControllerPatchFiltered}), which
     * shares the same parsing dependencies but declares no
     * conditional-request precondition hook.
     *
     * @param builder the controller class builder.
     * @param allowed the resolved allow-list of patch strategies.
     */
    public static void addPayloadParsingAccessors(final TypeSpec.Builder builder, final Set<PatchStrategy> allowed) {

        builder.addMethod(
            simpleGetter("getPatchPayloadParser", SpringClassNames.PATCH_PAYLOAD_PARSER, PAYLOAD_PARSER_FIELD));
        builder.addMethod(allowedStrategiesGetter(allowed));
        builder.addMethod(simpleGetter("getMergeDtoPatchParser", mergeDtoParserType(), MERGE_DTO_PARSER_FIELD));
    }

    /**
     * Adds only the {@code getAllowedStrategies()} accessor to the
     * generated controller. Used by the body-driven {@code PATCH_ALL}
     * controller surface ({@code MvcControllerPatchAll}), which —
     * unlike the single-row multi-strategy PATCH and the filtered
     * PATCH surfaces — needs no {@code PatchPayloadParser} façade or
     * per-entity {@code MergeDtoPatchParser} (it deserialises the
     * envelope via its own injected {@code BodyDeserializer} +
     * {@code BulkRequestParser} and accepts only the RFC 7396 /
     * RFC 6902 wire formats).
     *
     * @param builder the controller class builder.
     * @param allowed the resolved allow-list of patch strategies.
     */
    static void addAllowedStrategiesAccessor(final TypeSpec.Builder builder, final Set<PatchStrategy> allowed) {

        builder.addMethod(allowedStrategiesGetter(allowed));
    }

    private static MethodSpec simpleGetter(final String methodName, final TypeName returnType, final String field) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(GETTER_RETURN_TEMPLATE, field)
            .build();
    }

    private static MethodSpec allowedStrategiesGetter(final Set<PatchStrategy> allowed) {

        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(SpringClassNames.SET, SpringClassNames.PATCH_STRATEGY);
        return MethodSpec.methodBuilder("getAllowedStrategies")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("return $L", enumSetLiteral(allowed))
            .build();
    }

    private static CodeBlock enumSetLiteral(final Set<PatchStrategy> allowed) {

        final List<PatchStrategy> sorted = new ArrayList<>(allowed);
        sorted.sort(Comparator.naturalOrder());
        final CodeBlock.Builder block = CodeBlock.builder().add("$T.of(", SpringClassNames.ENUM_SET);
        boolean first = true;

        for (final PatchStrategy strategy: sorted) {

            if (!first) {

                block.add(", ");
            }
            block.add("$T.$L", SpringClassNames.PATCH_STRATEGY, strategy.name());
            first = false;
        }
        block.add(")");
        return block.build();
    }

    private static ParameterizedTypeName mergeDtoParserType() {

        return ParameterizedTypeName.get(SpringClassNames.MERGE_DTO_PATCH_PARSER,
            WildcardTypeName.subtypeOf(ClassName.OBJECT));
    }
}
