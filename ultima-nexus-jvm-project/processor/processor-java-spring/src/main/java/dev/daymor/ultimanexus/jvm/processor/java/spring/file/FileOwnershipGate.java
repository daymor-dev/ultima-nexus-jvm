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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.LinkedHashSet;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Narrows every route of a blocking attachment controller to the rows the caller may reach, when the entity the
 * attachment hangs off declares an owner or a tenant scope.
 *
 * <p>
 * The files of a row are as visible as the row: a route reading them (the listing, a download, a byte range, the
 * current file, a variant, a derivation's status) first reads the row through the entity's own generated service,
 * which narrows it to the caller's read scope and confines it to the caller's tenant on every backend, and a route
 * writing them (an upload, which also replaces the file of an attachment holding one, a removal) reads it narrowed
 * to the rows only the owner may change, the scope the entity's own update and delete use, or, for a tenant-scoped
 * entity without an owner, in the caller's tenant as a read does. A row the caller cannot reach answers exactly what
 * a missing row answers, the entity's {@code NotFoundException}, so a stranger or another tenant cannot tell the row
 * exists, and the check runs before anything is read from the request's file, stored, derived or announced.
 * </p>
 *
 * <p>
 * The file rows themselves are keyed by the row's identifier, which names one row of one tenant: the row-level
 * strategy keeps every tenant's rows in one table under one primary key. A file is therefore reached only through
 * the row it hangs off, once that row was found in the caller's tenant.
 * </p>
 *
 * <p>
 * The gate is applied to the routes once the controller is built, by their HTTP mapping: a {@code GET} reads, any
 * other mapping writes. A route added later is therefore scoped without being named here, and one that would
 * escape the gate (it does not take the row's {@code id}) fails the generation instead of being served unscoped.
 * An entity with neither an owner nor a tenant scope is left exactly as it was.
 * </p>
 *
 * {@snippet :
 *
 * FileOwnershipGate gate = new FileOwnershipGate(config.rows());
 * gate.inject(builder, constructor);
 * // ... every route added ...
 * gate.scopeRoutes(builder);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileSubResourceControllerGenerator
 * @since  0.9.0
 */
public final class FileOwnershipGate {

    /** The field holding the entity's generated service. */
    public static final String SERVICE_FIELD = "entityService";

    /** The helper refusing a row the caller cannot read. */
    public static final String REQUIRE_READABLE = "requireReadable";

    /** The helper refusing a row the caller may not change. */
    public static final String REQUIRE_WRITABLE = "requireWritable";

    /** The path variable every file route names the row by. */
    public static final String ID_PARAM = "id";

    /** The by-id read of the entity's service every check is made through. */
    private static final String FIND_BY_ID = "$N.findById($N)";

    /** The annotation package every HTTP mapping lives in. */
    private static final String MAPPING_PACKAGE = SpringFileClassNames.Packages.SPRING_WEB_BIND;

    /** The suffix of every HTTP mapping annotation. */
    private static final String MAPPING_SUFFIX = "Mapping";

    /** The rows the attachment hangs off. */
    private final RowScope rows;

    /**
     * Creates the gate for an attachment's rows.
     *
     * @param rows which callers reach the rows the attachment hangs off.
     */
    public FileOwnershipGate(final RowScope rows) {

        this.rows = rows;
    }

    /**
     * Whether the rows belong to a subject or a tenant, so the controller carries the gate.
     *
     * @return {@code true} for an owned or a tenant-scoped entity.
     */
    public boolean applies() {

        return rows.scoped();
    }

    /**
     * Injects the entity's service into the controller, for a scoped entity.
     *
     * @param builder     the controller being generated.
     * @param constructor its constructor, still open for parameters.
     */
    public void inject(final TypeSpec.Builder builder, final MethodSpec.Builder constructor) {

        if (applies()) {

            AttachmentFields.inject(builder, constructor, rows.scopedRows().service(), SERVICE_FIELD);
        }
    }

    /**
     * Opens every route of the controller with the check its HTTP mapping calls for, and adds the checks its routes
     * call, for
     * a scoped entity.
     *
     * @param  builder               the controller, every route already added.
     * @throws IllegalStateException when a route does not take the row's {@code id}.
     */
    public void scopeRoutes(final TypeSpec.Builder builder) {

        if (!applies()) {

            return;
        }
        final Set<String> checks = new LinkedHashSet<>();
        builder.methodSpecs.replaceAll(method -> {

            if (!isRoute(method)) {

                return method;
            }
            final String check = checkOf(method);
            checks.add(check);
            return copyOf(method)
                .addCode(CodeBlock.builder().addStatement("$N($N)", check, idOf(method)).add(method.code).build())
                .build();
        });

        // A read-only controller (a derived file, a rendition) has no write route, and an uncalled private check
        // would be dead code.
        if (checks.contains(REQUIRE_READABLE)) {

            builder.addMethod(readable());
        }

        if (checks.contains(REQUIRE_WRITABLE)) {

            builder.addMethod(writable());
        }
    }

    /**
     * The statement refusing a row the caller may not change, for an entry point outside the controller (a screen
     * adding a file) that names the row by a variable of its own.
     *
     * @param  service the field holding the entity's service.
     * @param  id      the variable naming the row.
     * @return         the statement.
     */
    public CodeBlock writableCheck(final String service, final String id) {

        return CodeBlock.builder().addStatement(writableExpression(rows.scopedRows().owned(), service, id)).build();
    }

    /**
     * Whether a method answers an HTTP request.
     *
     * @param  method the method.
     * @return        {@code true} when it carries a Spring web mapping.
     */
    public static boolean isRoute(final MethodSpec method) {

        return method.annotations.stream().anyMatch(FileOwnershipGate::isMapping);
    }

    /**
     * Whether a route only reads: a {@code GET}. Every other mapping is treated as a write, so an unrecognised
     * one is held to the stricter check.
     *
     * @param  route the route.
     * @return       {@code true} for a {@code GET}.
     */
    public static boolean reads(final MethodSpec route) {

        return route.annotations.stream().anyMatch(annotation -> "GetMapping".equals(simpleNameOf(annotation)));
    }

    /**
     * The row identifier a route names, checked to be there.
     *
     * @param  route                 the route.
     * @return                       the {@code id} parameter's name.
     * @throws IllegalStateException when the route does not take the row's {@code id}.
     */
    public static String idOf(final MethodSpec route) {

        if (route.parameters.stream().noneMatch(parameter -> ID_PARAM.equals(parameter.name))) {

            throw new IllegalStateException("The file route "
                + route.name
                + " does not name the row by its "
                + ID_PARAM
                + ", so it cannot be narrowed to the rows the caller may reach");
        }
        return ID_PARAM;
    }

    /**
     * A builder holding everything of a method but its body.
     *
     * @param  method the method.
     * @return        the builder, its body empty.
     */
    public static MethodSpec.Builder copyOf(final MethodSpec method) {

        return MethodSpec.methodBuilder(method.name)
            .addJavadoc(method.javadoc)
            .addAnnotations(method.annotations)
            .addModifiers(method.modifiers)
            .addTypeVariables(method.typeVariables)
            .returns(method.returnType)
            .addParameters(method.parameters)
            .varargs(method.varargs)
            .addExceptions(method.exceptions);
    }

    private static String checkOf(final MethodSpec route) {

        if (reads(route)) {

            return REQUIRE_READABLE;
        }
        return REQUIRE_WRITABLE;
    }

    private MethodSpec readable() {

        return check(REQUIRE_READABLE).addStatement(FIND_BY_ID, SERVICE_FIELD, ID_PARAM).build();
    }

    // The owner-only scope is the one the entity's own update and delete narrow with: a row the caller reads only
    // because it is shared, published or granted to them, or names them as its second party, is not theirs to change.
    // A tenant-scoped entity without an owner has no narrower write scope: its rows are its tenant's to read and
    // change.
    private MethodSpec writable() {

        return check(REQUIRE_WRITABLE)
            .addStatement(writableExpression(rows.scopedRows().owned(), SERVICE_FIELD, ID_PARAM))
            .build();
    }

    private MethodSpec.Builder check(final String name) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PRIVATE)
            .addParameter(ParameterSpec.builder(rows.idType(), ID_PARAM).addModifiers(Modifier.FINAL).build());
    }

    private static CodeBlock writableExpression(final boolean owned, final String service, final String id) {

        if (!owned) {

            return CodeBlock.of(FIND_BY_ID, service, id);
        }
        return CodeBlock.of("$T.call($T.Party.OWNER, () -> $N.findById($N))", SpringFileClassNames.TRANSITION_SCOPES,
            SpringFileClassNames.TRANSITION_SCOPES, service, id);
    }

    private static boolean isMapping(final AnnotationSpec annotation) {

        return annotation.type instanceof final ClassName type
            && MAPPING_PACKAGE.equals(type.packageName())
            && type.simpleName().endsWith(MAPPING_SUFFIX);
    }

    private static String simpleNameOf(final AnnotationSpec annotation) {

        if (annotation.type instanceof final ClassName type) {

            return type.simpleName();
        }
        return "";
    }
}
