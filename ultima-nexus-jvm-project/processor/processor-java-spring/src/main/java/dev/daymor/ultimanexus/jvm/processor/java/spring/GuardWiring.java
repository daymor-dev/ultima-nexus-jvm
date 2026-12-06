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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

/**
 * Wires a generated service to the write or link guard beans its entity
 * declares.
 *
 * <p>
 * The guards are injected as an {@code ObjectProvider} and resolved on every
 * write rather than once in the constructor: a guard typically reads other
 * entities through their services, and resolving it while this service is still
 * being built would make any guard that reaches back to this entity a circular
 * dependency. {@code orderedStream()} also honours {@code @Order}, which is the
 * documented order guards run in.
 * </p>
 *
 * {@snippet :
 * GuardWiring guards = GuardWiring.reactiveWrites(idType, entityType);
 * guards.addMembers(typeBuilder);
 * guards.addConstructorParameter(constructorBuilder);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GuardWiring {

    /** Spring's lazy, ordered bean lookup. */
    private static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** The package of the single-row write guards. */
    private static final String WRITABLE_CONTRACT = "dev.daymor.ultimanexus.jvm.application.contract.writable";

    /** The package of the link guards. */
    private static final String LINK_CONTRACT = "dev.daymor.ultimanexus.jvm.application.contract.link";

    /** The blocking single-row write guard. */
    private static final ClassName WRITE_GUARD = ClassName.get(WRITABLE_CONTRACT, "WriteGuard");

    /** The reactive single-row write guard. */
    private static final ClassName REACTIVE_WRITE_GUARD = ClassName.get(WRITABLE_CONTRACT, "ReactiveWriteGuard");

    /** The blocking link guard. */
    private static final ClassName LINK_GUARD = ClassName.get(LINK_CONTRACT, "LinkGuard");

    /** The reactive link guard. */
    private static final ClassName REACTIVE_LINK_GUARD = ClassName.get(LINK_CONTRACT, "ReactiveLinkGuard");

    /** Field name holding the write-guard provider. */
    private static final String WRITE_GUARDS_FIELD = "writeGuards";

    /** Field name holding the link-guard provider. */
    private static final String LINK_GUARDS_FIELD = "linkGuards";

    /** The parameterized guard type. */
    private final TypeName guardType;

    /** The service accessor the generated method overrides. */
    private final String accessor;

    /** The field and constructor-parameter name. */
    private final String field;

    private GuardWiring(final TypeName guard, final String accessorName, final String fieldName) {

        this.guardType = guard;
        this.accessor = accessorName;
        this.field = fieldName;
    }

    /**
     * Wiring for a blocking service's single-row write guards.
     *
     * @param  idType    the entity's boxed identifier type.
     * @param  modelType the model type the service writes.
     * @return           the wiring.
     */
    public static GuardWiring blockingWrites(final TypeName idType, final TypeName modelType) {

        return new GuardWiring(ParameterizedTypeName.get(WRITE_GUARD, idType, modelType), "getWriteGuards",
            WRITE_GUARDS_FIELD);
    }

    /**
     * Wiring for a reactive service's single-row write guards.
     *
     * @param  idType    the entity's boxed identifier type.
     * @param  modelType the model type the service writes.
     * @return           the wiring.
     */
    public static GuardWiring reactiveWrites(final TypeName idType, final TypeName modelType) {

        return new GuardWiring(ParameterizedTypeName.get(REACTIVE_WRITE_GUARD, idType, modelType),
            "getReactiveWriteGuards", WRITE_GUARDS_FIELD);
    }

    /**
     * Wiring for a blocking link service's guards.
     *
     * @param  keyType the relationship's join key type.
     * @return         the wiring.
     */
    public static GuardWiring blockingLinks(final TypeName keyType) {

        return new GuardWiring(ParameterizedTypeName.get(LINK_GUARD, keyType), "getLinkGuards", LINK_GUARDS_FIELD);
    }

    /**
     * Wiring for a reactive link service's guards.
     *
     * @param  keyType the relationship's join key type.
     * @return         the wiring.
     */
    public static GuardWiring reactiveLinks(final TypeName keyType) {

        return new GuardWiring(ParameterizedTypeName.get(REACTIVE_LINK_GUARD, keyType), "getReactiveLinkGuards",
            LINK_GUARDS_FIELD);
    }

    /**
     * Adds everything the wiring needs to a service whose constructor is still
     * being built: the provider field, its constructor parameter, and the
     * accessor override.
     *
     * @param builder     the service being generated.
     * @param constructor its constructor.
     */
    public void addTo(final TypeSpec.Builder builder, final MethodSpec.Builder constructor) {

        addConstructorParameter(constructor);
        addMembers(builder);
    }

    /**
     * Adds the provider field and the accessor override to the service.
     *
     * @param builder the service being generated.
     */
    public void addMembers(final TypeSpec.Builder builder) {

        builder.addField(FieldSpec.builder(providerType(), field, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addMethod(MethodSpec.methodBuilder(accessor)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), guardType))
            .addStatement("return $N.orderedStream().toList()", field)
            .build());
    }

    /**
     * Adds the provider parameter and its assignment to the service constructor.
     *
     * @param constructor the constructor being generated.
     */
    public void addConstructorParameter(final MethodSpec.Builder constructor) {

        constructor.addParameter(ParameterSpec.builder(providerType(), field).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", field, field);
    }

    private TypeName providerType() {

        return ParameterizedTypeName.get(OBJECT_PROVIDER, guardType);
    }
}
