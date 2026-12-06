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

import java.util.Objects;

import com.squareup.javapoet.CodeBlock;

/**
 * Default identity method builder using plain Java class comparison.
 *
 * <p>
 * This builder generates {@code equals}, {@code hashCode}, and
 * {@code compareTo} methods that use {@code getClass()} for type
 * comparison. For Hibernate-proxy-aware behavior, use a
 * framework-specific subclass instead.
 * </p>
 *
 * {@snippet :
 *
 * AbstractIdentityMethodBuilder builder = new DefaultIdentityMethodBuilder();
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
public class DefaultIdentityMethodBuilder extends AbstractIdentityMethodBuilder {

    @Override
    protected CodeBlock buildEqualsBody() {

        return CodeBlock.builder()
            .beginControlFlow("if (obj == null)")
            .addStatement(RETURN_FALSE)
            .endControlFlow()
            .beginControlFlow("if (this.getClass() != obj.getClass())")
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
            .addStatement("return $T.hash(getId()," + " getClass().hashCode(), notNull)", Objects.class)
            .build();
    }

    @Override
    protected CodeBlock buildCompareToBody() {

        return CodeBlock.builder()
            .addStatement("$T.requireNonNull(object,\n" + "    \"The object to be compared to" + " mustn't be null.\")",
                Objects.class)
            .beginControlFlow("if (object.getClass() != this.getClass())")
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
}
