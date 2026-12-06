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

package dev.daymor.ultimanexus.jvm.processor.common.identity;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Abstract template for generating identity methods ({@code equals},
 * {@code hashCode}, {@code compareTo}) using JavaPoet.
 *
 * <p>
 * This class uses the template method pattern: the outer methods
 * ({@link #buildEquals()}, {@link #buildHashCode()},
 * {@link #buildCompareTo(ParameterizedTypeName)}) define the method
 * signatures, while the abstract body methods
 * ({@link #buildEqualsBody()}, {@link #buildHashCodeBody()},
 * {@link #buildCompareToBody()}) are overridden by subclasses to
 * provide custom identity logic.
 * </p>
 *
 * {@snippet :
 *
 * AbstractIdentityMethodBuilder builder = new DefaultIdentityMethodBuilder();
 *
 * MethodSpec equals = builder.buildEquals();
 *
 * MethodSpec hashCode = builder.buildHashCode();
 *
 * MethodSpec compareTo = builder.buildCompareTo(identifiableType);
 * }
 *
 * @author Malcolm Rozé
 * @see    DefaultIdentityMethodBuilder
 * @since  0.9.0
 */
public abstract class AbstractIdentityMethodBuilder {

    /**
     * The {@code Identifiable<?>} wildcard type used in generated
     * identity method casts.
     */
    protected static final ParameterizedTypeName IDENTIFIABLE_WILDCARD
        = ParameterizedTypeName.get(ClassName.get(Identifiable.class), WildcardTypeName.subtypeOf(Object.class));

    /**
     * Statement for early-return false in generated code.
     */
    protected static final String RETURN_FALSE = "return false";

    /**
     * The method name for equals.
     */
    private static final String EQUALS_METHOD = "equals";

    /**
     * The method name for hashCode.
     */
    private static final String HASH_CODE_METHOD = "hashCode";

    /**
     * Builds the {@code equals} method specification.
     *
     * @return the generated equals {@link MethodSpec}
     */
    public final MethodSpec buildEquals() {

        return MethodSpec.methodBuilder(EQUALS_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .returns(boolean.class)
            .addParameter(Object.class, "obj", Modifier.FINAL)
            .addCode(buildEqualsBody())
            .build();
    }

    /**
     * Builds the {@code equals} method body. Subclasses override
     * to provide custom class resolution (e.g., Hibernate proxy).
     *
     * @return the equals body as a {@link CodeBlock}
     */
    protected abstract CodeBlock buildEqualsBody();

    /**
     * Builds the {@code hashCode} method specification.
     *
     * @return the generated hashCode {@link MethodSpec}
     */
    public final MethodSpec buildHashCode() {

        return MethodSpec.methodBuilder(HASH_CODE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .returns(int.class)
            .addCode(buildHashCodeBody())
            .build();
    }

    /**
     * Builds the {@code hashCode} method body. Subclasses override
     * to provide custom class resolution.
     *
     * @return the hashCode body as a {@link CodeBlock}
     */
    protected abstract CodeBlock buildHashCodeBody();

    /**
     * Builds the {@code compareTo} method specification.
     *
     * @param  identifiableType the parameterized Identifiable type
     * @return                  the generated compareTo
     *                          {@link MethodSpec}
     */
    public final MethodSpec buildCompareTo(final ParameterizedTypeName identifiableType) {

        return MethodSpec.methodBuilder("compareTo")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .returns(int.class)
            .addParameter(identifiableType, "object", Modifier.FINAL)
            .addCode(buildCompareToBody())
            .build();
    }

    /**
     * Builds the {@code compareTo} method body. Subclasses override
     * to provide custom class resolution.
     *
     * @return the compareTo body as a {@link CodeBlock}
     */
    protected abstract CodeBlock buildCompareToBody();
}
