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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileOwnershipGate;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;

/**
 * Narrows every route of a reactive attachment controller to the rows the caller may reach, when the entity the
 * attachment hangs off declares an owner: the reactive twin of {@link FileOwnershipGate}.
 *
 * <p>
 * The reactive service takes the caller's scope as an argument, so the controller resolves it the way the
 * entity's own history controller does, from the request's security context and the entity's registered policy,
 * and reads the row through the service with it: the read scope for a {@code GET}, its writable narrowing (the
 * scope the entity's own update and delete use) for every other route. The route's own work is deferred until that
 * read found the row, so on a refusal nothing of the request's file is read, stored, derived or announced, and the
 * answer is the entity's {@code NotFoundException}, the one a missing row gives.
 * </p>
 *
 * <p>
 * Each route keeps its mapping, parameters and answer type, and its body moves to a private method of the same
 * name followed by {@value #AUTHORISED_SUFFIX}, which the route calls once the check passed.
 * </p>
 *
 * <p>
 * Rows scoped by a tenant alone are gated by the same shape with a simpler check: the generated check reads the row
 * through the entity's own service, whose adapter states the tenant of the pipeline in the statement, so a row of
 * another tenant is answered exactly as a missing one, and a read and a write need the same thing. No ownership
 * scope is resolved, so no scope source or policy is injected.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFileOwnershipGate gate = new ReactiveFileOwnershipGate(config.rows());
 * gate.inject(builder, constructor);
 * // ... every route added ...
 * gate.scopeRoutes(builder);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileSubResourceControllerGenerator
 * @since  0.9.0
 */
final class ReactiveFileOwnershipGate {

    /** The suffix of the private method a gated route's body moves to. */
    static final String AUTHORISED_SUFFIX = "Authorised";

    /** The generated line falling back to the not-found failure when the row is invisible. */
    private static final String NOT_FOUND_LINE = "    .switchIfEmpty($T.error(() -> new $T($T.class, $N)))\n";

    /** The generated last line discarding the checked row. */
    private static final String THEN_LINE = "    .then();\n";

    /** The rows the attachment hangs off. */
    private final RowScope rows;

    /**
     * Creates the gate for an attachment's rows.
     *
     * @param rows which callers reach the rows the attachment hangs off.
     */
    ReactiveFileOwnershipGate(final RowScope rows) {

        this.rows = rows;
    }

    /**
     * Injects the entity's service, and for an owned entity the scope resolver and the entity's policy.
     *
     * @param builder     the controller being generated.
     * @param constructor its constructor, still open for parameters.
     */
    void inject(final TypeSpec.Builder builder, final MethodSpec.Builder constructor) {

        if (!rows.scoped()) {

            return;
        }
        AttachmentFields.inject(builder, constructor, scopedRows().service(), FileOwnershipGate.SERVICE_FIELD);

        if (!scopedRows().owned()) {

            return;
        }
        final ReactiveServiceOwnershipWeave ownership = weave();
        AttachmentFields.inject(builder, constructor, ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE,
            ReactiveServiceOwnershipWeave.FIELD_NAME);
        builder.addField(ownership.policyField());
        constructor.addParameter(ownership.registryParameter()).addStatement(ownership.policyAssignment());
    }

    /**
     * Defers every route of the controller behind the check its HTTP mapping calls for, and adds the checks its routes
     * call,
     * for an owned entity.
     *
     * @param  builder               the controller, every route already added.
     * @throws IllegalStateException when a route does not take the row's {@code id}, or answers no publisher.
     */
    void scopeRoutes(final TypeSpec.Builder builder) {

        if (!rows.scoped()) {

            return;
        }
        final List<MethodSpec> authorised = new ArrayList<>();
        final Set<String> checks = new LinkedHashSet<>();
        builder.methodSpecs.replaceAll(method -> {

            if (!FileOwnershipGate.isRoute(method)) {

                return method;
            }
            authorised.add(authorisedBody(method));
            checks.add(checkOf(method));
            return gated(method);
        });
        builder.addMethods(authorised);

        // A read-only controller (a derived file, a rendition) has no write route, and an uncalled private check
        // would be dead code.
        if (checks.contains(FileOwnershipGate.REQUIRE_READABLE)) {

            builder.addMethod(check(FileOwnershipGate.REQUIRE_READABLE, CodeBlock.of("scope")));
        }

        if (checks.contains(FileOwnershipGate.REQUIRE_WRITABLE)) {

            builder.addMethod(check(FileOwnershipGate.REQUIRE_WRITABLE, CodeBlock.of("scope.writable()")));
        }
    }

    private ReactiveServiceOwnershipWeave weave() {

        return ReactiveServiceOwnershipWeave.ofOwned(scopedRows().entityName());
    }

    private RowScope.ScopedRows scopedRows() {

        return rows.scopedRows();
    }

    private static MethodSpec gated(final MethodSpec route) {

        final String check = checkOf(route);
        final String id = FileOwnershipGate.idOf(route);
        final CodeBlock arguments = CodeBlock
            .join(route.parameters.stream().map(parameter -> CodeBlock.of("$N", parameter.name)).toList(), ", ");

        if (returnsMany(route)) {

            return FileOwnershipGate.copyOf(route)
                .addStatement("return $N($N).thenMany($T.defer(() -> $N($L)))", check, id, ReactorClassNames.FLUX,
                    route.name + AUTHORISED_SUFFIX, arguments)
                .build();
        }
        return FileOwnershipGate.copyOf(route)
            .addStatement("return $N($N).then($T.defer(() -> $N($L)))", check, id, ReactorClassNames.MONO,
                route.name + AUTHORISED_SUFFIX, arguments)
            .build();
    }

    private static MethodSpec authorisedBody(final MethodSpec route) {

        final MethodSpec.Builder body = MethodSpec.methodBuilder(route.name + AUTHORISED_SUFFIX)
            .addModifiers(Modifier.PRIVATE)
            .returns(route.returnType);

        for (final ParameterSpec parameter: route.parameters) {

            body.addParameter(ParameterSpec.builder(parameter.type, parameter.name, Modifier.FINAL).build());
        }
        return body.addCode(route.code).build();
    }

    private static String checkOf(final MethodSpec route) {

        if (FileOwnershipGate.reads(route)) {

            return FileOwnershipGate.REQUIRE_READABLE;
        }
        return FileOwnershipGate.REQUIRE_WRITABLE;
    }

    private static boolean returnsMany(final MethodSpec route) {

        if (route.returnType instanceof final ParameterizedTypeName type
            && (ReactorClassNames.FLUX.equals(type.rawType) || ReactorClassNames.MONO.equals(type.rawType))) {

            return ReactorClassNames.FLUX.equals(type.rawType);
        }
        throw new IllegalStateException("The reactive file route "
            + route.name
            + " answers "
            + route.returnType
            + ", not a Mono or a Flux, so its work cannot wait for the owner check");
    }

    // One scoped read, the same query whether the row is someone else's or does not exist, so neither the answer nor
    // the work done tells the two apart.
    private MethodSpec check(final String name, final CodeBlock scope) {

        final ClassName model = scopedRows().model();

        if (!scopedRows().owned()) {

            return tenantCheck(name, model);
        }
        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class)))
            .addParameter(
                ParameterSpec.builder(rows.idType(), FileOwnershipGate.ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(CodeBlock.builder()
                .add("return $N.scopeFor($N)\n", ReactiveServiceOwnershipWeave.FIELD_NAME,
                    ReactiveServiceOwnershipWeave.POLICY_FIELD)
                .add("    .flatMap(scope -> $T.toFlux($N.findById($L, $N)).next())\n", ReactorClassNames.REACTOR_FLOW,
                    FileOwnershipGate.SERVICE_FIELD, scope, FileOwnershipGate.ID_PARAM)
                .add(NOT_FOUND_LINE, ReactorClassNames.MONO, SpringFileClassNames.NOT_FOUND_EXCEPTION, model,
                    FileOwnershipGate.ID_PARAM)
                .add(THEN_LINE)
                .build())
            .build();
    }

    // The row is read through the service of a tenant-scoped entity, which the adapter confines to the tenant of the
    // pipeline: the same query whether the row is another tenant's or does not exist.
    private MethodSpec tenantCheck(final String name, final ClassName model) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class)))
            .addParameter(
                ParameterSpec.builder(rows.idType(), FileOwnershipGate.ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(CodeBlock.builder()
                .add("return $T.toFlux($N.findById($N)).next()\n", ReactorClassNames.REACTOR_FLOW,
                    FileOwnershipGate.SERVICE_FIELD, FileOwnershipGate.ID_PARAM)
                .add(NOT_FOUND_LINE, ReactorClassNames.MONO, SpringFileClassNames.NOT_FOUND_EXCEPTION, model,
                    FileOwnershipGate.ID_PARAM)
                .add(THEN_LINE)
                .build())
            .build();
    }
}
