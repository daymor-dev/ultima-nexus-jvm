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

import java.util.LinkedHashMap;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the generated controller method exposing a <em>compound</em>
 * business-key lookup.
 *
 * <p>
 * A single-field business key inherits the {@code GET /by-business-key/{value}}
 * mapping from the {@code MvcControllerFindByBusinessKey} base interface.
 * A compound business key cannot use that interface because the path arity
 * and per-field types are entity-specific, so the generated controller
 * carries its own multi-segment mapping
 * ({@code GET /by-business-key/{field1}/{field2}/...}). Each path segment is
 * a separately typed {@code @PathVariable}, so Spring's conversion service
 * coerces it to the declared field type; the method assembles an
 * insertion-ordered {@code Map<String, Object>} (attribute name to value)
 * and delegates to the find-by-business-key input adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BusinessKeyControllerSupport {

    /** Spring web bind annotation package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** {@code @GetMapping}. */
    private static final ClassName GET_MAPPING = ClassName.get(SPRING_WEB_BIND, "GetMapping");

    /** {@code @PathVariable}. */
    private static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** The path every business-key lookup is routed under. */
    private static final String BY_BUSINESS_KEY = "/by-business-key";

    /** The annotation {@code value} member name. */
    private static final String VALUE_MEMBER = "value";

    private BusinessKeyControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds the compound business-key input-adapter getter and the
     * multi-segment lookup method to the generated controller.
     *
     * <p>
     * A compound business key does not implement the
     * {@code MvcControllerFindByBusinessKey} base interface, so the getter
     * is a plain accessor (no {@code @Override}) and the lookup method
     * carries its own multi-segment {@code @GetMapping}.
     * </p>
     *
     * @param builder                The controller type builder.
     * @param metadata               The entity metadata (its business key
     *                               must be compound).
     * @param adapterType            The find-by-business-key input-adapter
     *                               type.
     * @param adapterField           The controller's input-adapter field
     *                               name.
     * @param responseEntityWildcard The {@code ResponseEntity<?>} type.
     */
    public static void addCompoundLookup(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ParameterizedTypeName adapterType,
        final String adapterField, final ParameterizedTypeName responseEntityWildcard) {

        builder.addMethod(MethodSpec.methodBuilder("getInputAdapterFindByBusinessKey")
            .addModifiers(Modifier.PUBLIC)
            .returns(adapterType)
            .addStatement("return $N", adapterField)
            .build());
        final MethodSpec.Builder method = compoundMethod(metadata, responseEntityWildcard);
        method.addStatement("return getInputAdapterFindByBusinessKey().findByBusinessKey(businessKey)");
        builder.addMethod(method.build());
    }

    /**
     * Adds the route of a reactive controller for a compound business key.
     *
     * <p>
     * The route has one typed path segment per key property, assembles the same insertion-ordered map the blocking
     * route does and answers through the controller's {@code businessKeyReply}.
     * </p>
     *
     * @param builder      the controller being built.
     * @param metadata     the entity, which has a compound business key.
     * @param responseType the controller's response body type.
     */
    public static void addReactiveCompoundLookup(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final TypeName responseType) {

        final TypeName reply = ParameterizedTypeName.get(ReactorClassNames.MONO,
            ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, responseType));
        final MethodSpec.Builder method = compoundMethod(metadata, reply);
        method.addStatement("return businessKeyReply(businessKey)");
        builder.addMethod(method.build());
    }

    // The route and the map every compound lookup assembles; the caller adds what it answers with.
    private static MethodSpec.Builder compoundMethod(final EntityMetadata metadata, final TypeName returnType) {

        final StringBuilder path = new StringBuilder(BY_BUSINESS_KEY);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("findByBusinessKey")
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("final $T<$T, $T> businessKey = new $T<>()", ClassName.get(Map.class),
                ClassName.get(String.class), ClassName.get(Object.class), ClassName.get(LinkedHashMap.class));

        for (final BusinessKeyField.Component component: metadata.businessKey().components()) {

            final String name = component.fieldName();
            path.append("/{").append(name).append('}');
            method.addParameter(pathVariable(component.type(), name));
            method.addStatement("businessKey.put($S, $L)", name, name);
        }
        return method
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE_MEMBER, "$S", path.toString()).build());
    }

    private static ParameterSpec pathVariable(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(PATH_VARIABLE).addMember(VALUE_MEMBER, "$S", name).build())
            .build();
    }
}
