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

import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Resolves the types a generated link surface is expressed in, which differ
 * between the blocking and the reactive stack.
 *
 * <p>
 * Three things change together. The base interfaces are the reactive peers;
 * a cardinality answer becomes a publisher of the boxed value rather than a
 * primitive; and the related side is the generated entity, because the
 * reactive stack carries that end to end instead of mapping to a domain
 * model at the boundary. Keeping them here rather than in the generator
 * means one place decides, and each caller reads as a name rather than a
 * condition.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveLinkTypes types = new ReactiveLinkTypes(true, TargetAccess.NONE);
 *
 * ClassName serviceLink = types.serviceLink();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class ReactiveLinkTypes {

    /** The scope parameter of a narrowed method. */
    private static final String SCOPE = "scope";

    /** Whether the surface being generated is the reactive one. */
    private final boolean reactive;

    /** Whether the linked type's rows are owned, and so narrowed by a caller's scope. */
    private final boolean ownedTarget;

    /**
     * Creates the resolver for one link surface.
     *
     * @param reactiveStack whether the surface is the reactive one.
     * @param target        the linked type's ownership.
     */
    public ReactiveLinkTypes(final boolean reactiveStack, final TargetAccess target) {

        this.reactive = reactiveStack;
        this.ownedTarget = target.owned();
    }

    /**
     * Returns whether the surface narrows the linked rows by a scope it is handed.
     *
     * <p>
     * Only the reactive stack passes the scope along: a reactive port may be
     * implemented without Reactor, and such an implementation reads no request
     * context, so the caller resolves the scope and hands it down, while a
     * blocking store resolves it where it queries.
     * </p>
     *
     * @return whether the read and write methods take the caller's scope.
     */
    public boolean scopesTarget() {

        return reactive && ownedTarget;
    }

    /**
     * Returns whether the link service opens its write transactions itself.
     *
     * <p>
     * Only the reactive one does: {@code @Transactional} cannot reach inside a
     * method returning a {@code Flow.Publisher}, so the reactive service is handed
     * the write-transaction seam instead, while the blocking one keeps the
     * annotation.
     * </p>
     *
     * @return whether the service takes and exposes a {@code ReactiveWriteTransaction}.
     */
    public boolean opensWriteTransaction() {

        return reactive;
    }

    /**
     * Adds the caller's scope as a method's first parameter, when the surface
     * narrows by it.
     *
     * @param method the method being built.
     */
    public void addScopeParameter(final MethodSpec.Builder method) {

        if (scopesTarget()) {

            method.addParameter(ParameterSpec.builder(ReactiveLinkClassNames.OWNERSHIP_SCOPE, SCOPE)
                .addModifiers(Modifier.FINAL)
                .build());
        }
    }

    /**
     * Returns the leading scope argument a delegation passes on, when the surface
     * narrows by it.
     *
     * @return {@code "scope, "} or an empty block.
     */
    public CodeBlock scopeArgument() {

        if (scopesTarget()) {

            return CodeBlock.of("$N, ", SCOPE);
        }
        return CodeBlock.of("");
    }

    /**
     * Returns how the generated link service reaches the relationship's guards —
     * the reactive guards when the service is reactive, the blocking ones otherwise.
     *
     * @param  keyType the relationship's join key type.
     * @return         the wiring.
     */
    public GuardWiring guards(final TypeName keyType) {

        if (reactive) {

            return GuardWiring.reactiveLinks(keyType);
        }
        return GuardWiring.blockingLinks(keyType);
    }

    /**
     * Returns the service interface the generated link service implements.
     *
     * @return the service interface.
     */
    public ClassName serviceLink() {

        if (scopesTarget()) {

            return ReactiveLinkClassNames.REACTIVE_SERVICE_LINK_OWNED;
        }

        if (reactive) {

            return ReactiveLinkClassNames.REACTIVE_SERVICE_LINK;
        }
        return SpringClassNames.SERVICE_LINK;
    }

    /**
     * Returns the output-port interface the generated port implements.
     *
     * @return the output-port interface.
     */
    public ClassName outputPortLink() {

        if (scopesTarget()) {

            return ReactiveLinkClassNames.REACTIVE_OWNED_LINK_PORT;
        }

        if (reactive) {

            return ReactiveLinkClassNames.REACTIVE_OUTPUT_PORT_LINK;
        }
        return SpringClassNames.OUTPUT_PORT_LINK;
    }

    /**
     * Returns the name of the service's output-port accessor, which the
     * two base interfaces spell differently.
     *
     * @return the accessor name.
     */
    public String outputPortAccessor() {

        if (scopesTarget()) {

            return "getReactiveOutputPortLinkOwned";
        }

        if (reactive) {

            return "getReactiveOutputPortLink";
        }
        return "getOutputPortLink";
    }

    /**
     * Returns a value's type as this stack returns it: published on the
     * reactive stack, plain on the blocking one.
     *
     * @param  value the value type.
     * @return       the return type.
     */
    public TypeName publisherOrPlain(final TypeName value) {

        if (reactive) {

            return publisherOf(value);
        }
        return value;
    }

    /**
     * Returns the return type of a cardinality accessor.
     *
     * @param  boxed     the boxed type a reactive accessor publishes.
     * @param  primitive the primitive a blocking accessor returns.
     * @return           the accessor's return type.
     */
    public TypeName cardinality(final ClassName boxed, final TypeName primitive) {

        if (reactive) {

            return publisherOf(boxed);
        }
        return primitive;
    }

    /**
     * Returns the return type of the linked-collection accessor.
     *
     * @param  element the related element type.
     * @param  page    the blocking stack's page envelope type.
     * @return         the return type.
     */
    public TypeName collection(final TypeName element, final TypeName page) {

        if (reactive) {

            return publisherOf(element);
        }
        return page;
    }

    /**
     * Returns the type the related side is expressed in — the generated
     * entity on the reactive stack, the domain model otherwise.
     *
     * @param  entityType the related generated entity type.
     * @param  modelType  the related domain model type.
     * @return            the related type.
     */
    public TypeName related(final TypeName entityType, final TypeName modelType) {

        if (reactive) {

            return entityType;
        }
        return modelType;
    }

    private static ParameterizedTypeName publisherOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }
}
