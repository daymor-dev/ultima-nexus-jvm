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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Hibernate-proxy-aware identity method builder that generates
 * {@code equals}, {@code hashCode}, and {@code compareTo} methods
 * using {@code HibernateProxy.getHibernateLazyInitializer()
 * .getPersistentClass()} for effective class resolution.
 *
 * <p>
 * This builder ensures correct identity comparison when Hibernate
 * lazy-loading proxies are involved, preventing subtle bugs where
 * a proxy and a real entity of the same persistent class would
 * otherwise be considered unequal.
 * </p>
 *
 * {@snippet :
 *
 * AbstractIdentityMethodBuilder builder = new HibernateIdentityMethodBuilder();
 *
 * MethodSpec equals = builder.buildEquals();
 *
 * MethodSpec hashCode = builder.buildHashCode();
 * }
 *
 * @author Malcolm Rozé
 * @see    AbstractIdentityMethodBuilder
 * @since  0.9.0
 */
public class HibernateIdentityMethodBuilder extends AbstractIdentityMethodBuilder {

    /**
     * The {@link ClassName} for
     * {@code org.hibernate.proxy.HibernateProxy}.
     */
    private static final ClassName HIBERNATE_PROXY = ClassName.get("org.hibernate.proxy", "HibernateProxy");

    /**
     * Variable name for this effective class in generated code.
     */
    private static final String THIS_EFFECTIVE_CLASS = "thisEffectiveClass";

    /**
     * Variable name for other effective class in generated code.
     */
    private static final String OTHER_EFFECTIVE_CLASS = "oEffectiveClass";

    /**
     * Variable name for "this" reference in generated code.
     */
    private static final String THIS = "this";

    /**
     * Format string for inequality check in generated code.
     */
    private static final String IF_NOT_EQUAL = "if ($L != $L)";

    @Override
    protected CodeBlock buildEqualsBody() {

        return CodeBlock.builder()
            .beginControlFlow("if (obj == null)")
            .addStatement(RETURN_FALSE)
            .endControlFlow()
            .add(effectiveClassBlock(THIS, THIS_EFFECTIVE_CLASS))
            .add(effectiveClassBlock("obj", OTHER_EFFECTIVE_CLASS))
            .beginControlFlow(IF_NOT_EQUAL, THIS_EFFECTIVE_CLASS, OTHER_EFFECTIVE_CLASS)
            .addStatement(RETURN_FALSE)
            .endControlFlow()
            .addStatement("return this == obj\n"
                + "    || (getId() != null\n"
                + "        && getId().equals("
                + "(($T) obj).getId()))", IDENTIFIABLE_WILDCARD)
            .build();
    }

    @Override
    protected CodeBlock buildHashCodeBody() {

        return CodeBlock.builder()
            .addStatement("int notNull = 0")
            .beginControlFlow("if (getId() != null)")
            .addStatement("notNull = 1")
            .endControlFlow()
            .beginControlFlow("if (this instanceof final $T hibernateProxy)", HIBERNATE_PROXY)
            .addStatement("return $T.hash(getId(),\n"
                + "    hibernateProxy"
                + ".getHibernateLazyInitializer()\n"
                + "        .getPersistentClass()\n"
                + "        .hashCode(),\n"
                + "    notNull)", Objects.class)
            .endControlFlow()
            .addStatement("return $T.hash(getId()," + " getClass().hashCode(), notNull)", Objects.class)
            .build();
    }

    @Override
    protected CodeBlock buildCompareToBody() {

        return CodeBlock.builder()
            .addStatement("$T.requireNonNull(object,\n" + "    \"The object to be compared to" + " mustn't be null.\")",
                Objects.class)
            .add(effectiveClassBlock(THIS, THIS_EFFECTIVE_CLASS))
            .add(effectiveClassBlock("object", OTHER_EFFECTIVE_CLASS))
            .beginControlFlow(IF_NOT_EQUAL, THIS_EFFECTIVE_CLASS, OTHER_EFFECTIVE_CLASS)
            .addStatement("throw new $T(\n" + "    \"The object to be compared to must be" + " of the same type.\")",
                ClassCastException.class)
            .endControlFlow()
            .addStatement(
                "$T.requireNonNull(object.getId(),\n" + "    \"The object to be compared must" + " have an ID.\")",
                Objects.class)
            .beginControlFlow("if (getId() == null)")
            .addStatement("return -1")
            .endControlFlow()
            .addStatement("return getId().compareTo(object.getId())")
            .build();
    }

    private CodeBlock effectiveClassBlock(final String varName, final String resultVarName) {

        return CodeBlock.builder()
            .addStatement("final $T $L",
                ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class)),
                resultVarName)
            .beginControlFlow("if ($L instanceof final $T hibernateProxy)", varName, HIBERNATE_PROXY)
            .addStatement("$L = hibernateProxy" + ".getHibernateLazyInitializer()" + ".getPersistentClass()",
                resultVarName)
            .nextControlFlow("else")
            .addStatement("$L = $L.getClass()", resultVarName, varName)
            .endControlFlow()
            .build();
    }
}
