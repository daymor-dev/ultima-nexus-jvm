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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Builds the pieces of a generated history controller that scope the audit trail of an {@code @OwnedBy} entity to
 * the caller.
 *
 * <p>
 * The trail is keyed by identifier alone and holds no owner, so the controller asks the entity's own service
 * whether the caller can read the row before it serves a revision. That read is narrowed by the same ownership
 * predicate as every other read of the entity (owner, shared rows, granted readers, the parent an owned-through
 * entity hangs off), on every backend, so the trail is exactly as visible as the row. A row the caller cannot
 * read, or no longer exists, answers {@code 404}, which does not tell a stranger the row exists.
 * </p>
 *
 * {@snippet :
 *
 * HistoryOwnershipGate gate = new HistoryOwnershipGate(metadata);
 *
 * if (gate.applies()) {
 *
 *     type.addField(gate.serviceField());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryControllerClassGenerator
 * @see    ReactiveHistoryControllerClassGenerator
 * @since  0.9.0
 */
final class HistoryOwnershipGate {

    /** The service field and constructor parameter name. */
    static final String SERVICE_FIELD = "service";

    /** The name of the hook the controller interfaces declare. */
    static final String HOOK = "requireTrailReadable";

    /** The not-found exception the entity's own by-id read throws. */
    private static final ClassName NOT_FOUND
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.exception", "NotFoundException");

    /** The Reactor {@code Mono}. */
    private static final ClassName MONO = ClassName.get("reactor.core.publisher", "Mono");

    /** The Flow to Reactor bridge. */
    private static final ClassName REACTOR_FLOW
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow", "ReactorFlow");

    /** The path identifier parameter name. */
    private static final String ID = "id";

    /** The reactive step answering a missing row as not found. */
    private static final String MISSING_ROW_STEP = "    .switchIfEmpty($T.error(() -> new $T($T.class, $L)))\n";

    /** The reactive step ending a hook that answers nothing. */
    private static final String END_STEP = "    .then()";

    /** The entity the trail belongs to. */
    private final EntityMetadata metadata;

    /**
     * Creates the gate for an entity.
     *
     * @param entityMetadata the entity metadata.
     */
    HistoryOwnershipGate(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Whether the entity's rows belong to a subject or to a tenant, so its trail has to be scoped: the by-id read
     * the hook runs is confined to the caller's rows and tenant on every store.
     *
     * @return {@code true} when the controller carries the gate.
     */
    boolean applies() {

        return metadata.owned() || metadata.tenantScope().enabled();
    }

    /**
     * The entity's generated service, which reads the row narrowed to the caller.
     *
     * @return the service type.
     */
    ClassName serviceType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "Service");
    }

    /**
     * The field holding the service.
     *
     * @return the field specification.
     */
    FieldSpec serviceField() {

        return FieldSpec.builder(serviceType(), SERVICE_FIELD, Modifier.PRIVATE, Modifier.FINAL).build();
    }

    /**
     * The constructor parameter receiving the service.
     *
     * @return the parameter specification.
     */
    ParameterSpec serviceParameter() {

        return ParameterSpec.builder(serviceType(), SERVICE_FIELD).addModifiers(Modifier.FINAL).build();
    }

    /**
     * The blocking hook: the service's by-identifier read throws the entity's not-found exception for a row the
     * caller cannot read.
     *
     * @return the overriding method.
     */
    MethodSpec blockingHook() {

        return MethodSpec.methodBuilder(HOOK)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(String.class, ID).addModifiers(Modifier.FINAL).build())
            .addStatement("$N.findById($L)", SERVICE_FIELD, identifier())
            .build();
    }

    /**
     * The statement reading the row for the caller's scope, as a reactive hook body.
     *
     * @param  scopeSource the field holding the scope resolver.
     * @param  policy      the field holding the entity's policy.
     * @return             the code of the method body.
     */
    CodeBlock reactiveBody(final String scopeSource, final String policy) {

        return CodeBlock.builder()
            .add("return $N.scopeFor($N)\n", scopeSource, policy)
            .add("    .flatMap(scope -> $T.toFlux($N.findById(scope, $L)).next())\n", REACTOR_FLOW, SERVICE_FIELD,
                identifier())
            .add(MISSING_ROW_STEP, MONO, NOT_FOUND, DomainTypes.domainOf(metadata), identifier())
            .add(END_STEP)
            .build();
    }

    /**
     * The statement reading the row of an entity no subject owns, as a reactive hook body: the tenant-confined
     * service answers the entity's not-found exception for a row of another tenant.
     *
     * @return the code of the method body.
     */
    CodeBlock reactiveTenantBody() {

        return CodeBlock.builder()
            .add("return $T.toFlux($N.findById($L)).next()\n", REACTOR_FLOW, SERVICE_FIELD, identifier())
            .add(MISSING_ROW_STEP, MONO, NOT_FOUND, DomainTypes.domainOf(metadata), identifier())
            .add(END_STEP)
            .build();
    }

    /**
     * Converts the {@code id} path text to the entity's identifier type.
     *
     * @return the conversion expression.
     */
    CodeBlock identifier() {

        final TypeName type = metadata.boxedIdType();
        final String name = type.toString();

        return switch (name) {

            case "java.lang.String" -> CodeBlock.of(ID);
            case "java.util.UUID" -> CodeBlock.of("$T.fromString($N)", type, ID);
            default -> CodeBlock.of("$T.valueOf($N)", type, ID);
        };
    }
}
