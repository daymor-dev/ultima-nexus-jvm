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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;

/**
 * Resolves, in a reactive link controller, the caller's scope over an owned target.
 *
 * <p>
 * Linking a tag to a track changes how that tag is used, and listing a track's tags
 * returns tag rows, so both are decided by the tag's ownership, not the track's. The
 * controller therefore resolves the caller's scope from the target's policy: the
 * framework's link endpoints hand it to the service, which refuses a target outside it,
 * and the generated reads pass it down, because the reactive ports lose the request's
 * context at their boundary. For a target that is not owned every method renders the
 * unscoped code.
 * </p>
 *
 * {@snippet :
 *
 * LinkTargetScope scope = new LinkTargetScope(true, relationship.targetAccess());
 *
 * CodeBlock read = scope.read(CodeBlock.of("trackTagService.countByTrackId($Lid)", scope.argument()));
 * }
 *
 * @author Malcolm Rozé
 * @see    ManyToManyControllerGenerator
 * @since  0.9.0
 */
final class LinkTargetScope {

    /** The injected scope resolver. */
    private static final String RESOLVER = "ownershipScopeResolver";

    /** The target's ownership policy field. */
    private static final String POLICY = "ownershipPolicy";

    /** The ownership registry constructor parameter. */
    private static final String REGISTRY = "ownershipRegistry";

    /** The JavaPoet field assignment. */
    private static final String ASSIGN = "this.$N = $N";

    /** The JavaPoet field return. */
    private static final String RETURN_FIELD = "return $N";

    /** Whether the controller is reactive and its target owned. */
    private final boolean scoped;

    /** What acting on the target's rows takes. */
    private final TargetAccess target;

    /**
     * Creates the scope resolution for one link controller.
     *
     * @param reactive whether the controller is the reactive one.
     * @param access   what acting on the target's rows takes.
     */
    LinkTargetScope(final boolean reactive, final TargetAccess access) {

        this.scoped = reactive && access.owned();
        this.target = access;
    }

    /**
     * Returns the leading scope argument a read passes on, when it is scoped.
     *
     * @return {@code "scope, "} or an empty block.
     */
    CodeBlock argument() {

        if (scoped) {

            return CodeBlock.of("scope, ");
        }
        return CodeBlock.of("");
    }

    /**
     * Returns a read as a {@code Flux}, run within the caller's scope when it is
     * scoped.
     *
     * @param  call the service call publishing the read.
     * @return      the {@code Flux} expression.
     */
    CodeBlock read(final CodeBlock call) {

        if (scoped) {

            return CodeBlock.of("scoped(scope -> $L)", call);
        }
        return CodeBlock.of("$T.toFlux($L)", ReactorClassNames.REACTOR_FLOW, call);
    }

    /**
     * Makes the controller resolve its scope from the target's policy, when it is
     * scoped.
     *
     * @param controller  the controller type being built.
     * @param constructor its constructor, which receives the resolver and registry.
     */
    void addTo(final TypeSpec.Builder controller, final MethodSpec.Builder constructor) {

        if (!scoped) {

            return;
        }
        controller.addSuperinterface(ReactiveLinkClassNames.REACTIVE_OWNED_CONTROLLER)
            .addField(FieldSpec
                .builder(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, RESOLVER, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(
                FieldSpec.builder(ReactiveLinkClassNames.OWNERSHIP_POLICY, POLICY, Modifier.PRIVATE, Modifier.FINAL)
                    .build())
            .addMethod(accessor("getOwnershipScopeResolver", ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, RESOLVER))
            .addMethod(accessor("getOwnershipPolicy", ReactiveLinkClassNames.OWNERSHIP_POLICY, POLICY));
        constructor
            .addParameter(ParameterSpec.builder(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, RESOLVER)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(ReactiveLinkClassNames.OWNERSHIP_REGISTRY, REGISTRY)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN, RESOLVER, RESOLVER)
            .addStatement("this.$N = $N.policyFor($S).orElseThrow()", POLICY, REGISTRY, target.entityName());
    }

    private static MethodSpec accessor(final String name, final ClassName type, final String field) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(RETURN_FIELD, field)
            .build();
    }
}
