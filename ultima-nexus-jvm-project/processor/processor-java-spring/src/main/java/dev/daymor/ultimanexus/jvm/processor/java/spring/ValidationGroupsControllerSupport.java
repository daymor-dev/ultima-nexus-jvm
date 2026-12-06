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
import java.util.function.Supplier;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Carries {@code @GenerateDto(validationGroups = ..., createGroups = ...,
 * replaceGroups = ...)} onto a generated servlet controller.
 *
 * <p>
 * The groups reach the request body through the body parameter itself:
 * Spring's request-body argument resolver validates a body annotated
 * {@code @Validated({groups})} against exactly those groups, which differ
 * between a create and a replacement (see {@link RequestBodyValidation}). The
 * framework's {@code MvcControllerSave} / {@code MvcControllerUpdateById}
 * defaults bind a type-variable body with the default group (plus the create
 * group on {@code save}), so a controller relying on those defaults would miss
 * the declared groups. {@link #addGroupedWriteOverrides} therefore re-declares
 * {@code save} / {@code updateById} with the concrete request type and the
 * per-operation annotation whenever no other weave has already overridden
 * them. The bulk create and bulk replace endpoints get the same treatment
 * when the entity declares create or replacement groups: their
 * {@code MvcControllerSaveAll} / {@code MvcControllerUpdateAll} defaults
 * carry fixed validation hints, and the bulk item validator reads each item's
 * groups from the envelope parameter's hints.
 * </p>
 *
 * <p>
 * {@link #addClassLevelValidated} additionally stamps the groups of every
 * write, {@code @Validated({validationGroups})}, on the controller class. That enables Spring's
 * method-validation proxy with the same groups, which is what applies them to
 * the parameters still validated through Jakarta's {@code @Valid} — the bulk
 * {@code BulkRequest} envelopes and the custom-action command bodies.
 * </p>
 *
 * {@snippet :
 *
 * ValidationGroupsControllerSupport.addClassLevelValidated(builder, metadata);
 * ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, metadata, metadata.operations(), bulkConfig);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ValidationGroupsControllerSupport {

    /** Name of the bulk-create handler of {@code MvcControllerSaveAll}. */
    static final String SAVE_ALL_METHOD = "saveAll";

    /** Name of the bulk-replace handler of {@code MvcControllerUpdateAll}. */
    static final String UPDATE_ALL_METHOD = "updateAll";

    private ValidationGroupsControllerSupport() {

        // Not instantiable
    }

    /**
     * Conditionally adds {@code @Validated({Group1.class,
     * Group2.class, ...})} (or {@code @Validated(Group1.class)} for
     * a single group) naming the groups of every write to the
     * controller class builder. No-op when the entity declares no such
     * group; the per-operation groups travel on the body parameters only.
     *
     * @param builder  the generated controller's class builder
     * @param metadata the entity metadata carrying the resolved
     *                 {@code DtoContext.validationGroups()}
     */
    static void addClassLevelValidated(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final List<String> groups = metadata.dtoContext().validationGroups().everyWrite();

        if (groups.isEmpty()) {

            return;
        }
        builder.addAnnotation(RequestBodyValidation.validatedWithGroups(groups));
    }

    /**
     * Emits delegating {@code save} / {@code updateById} overrides whose
     * request body carries the create or replacement groups, for every
     * enabled handler no earlier weave has overridden. No-op when the entity
     * declares no validation group for any operation. Also emits the
     * {@code saveAll} override when the entity declares create groups, and the
     * {@code updateAll} override when it declares replacement groups, for an
     * enabled bulk endpoint no earlier weave has overridden; without such
     * groups the interfaces' own hints already name every group the items
     * need.
     *
     * <p>
     * Must run after every weave that may override those handlers itself
     * (asynchronous, HATEOAS, per-method security): each of them already
     * binds the body through {@link RequestBodyValidation}, and a second
     * declaration of the same handler would not compile.
     * </p>
     *
     * @param builder    the generated controller's class builder
     * @param metadata   the entity metadata carrying the resolved
     *                   {@code DtoContext.validationGroups()}
     * @param ops        the resolved CRUD operation set
     * @param bulkConfig the entity's bulk configuration
     */
    static void addGroupedWriteOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final BulkConfig bulkConfig) {

        final ValidationGroupsConfig groups = metadata.dtoContext().validationGroups();

        if (groups.isEmpty()) {

            return;
        }

        addIfMissing(builder, ops.exposesSave(), WriteOverrideMethods.SAVE_METHOD,
            () -> WriteOverrideMethods.save(metadata));
        addIfMissing(builder, ops.hasUpdateById(), WriteOverrideMethods.UPDATE_BY_ID_METHOD,
            () -> WriteOverrideMethods.updateById(metadata));
        addIfMissing(builder, bulkRebinds(groups.create(), bulkConfig, BulkOperation.SAVE_ALL), SAVE_ALL_METHOD,
            () -> envelopeOverride(SAVE_ALL_METHOD, SpringClassNames.MVC_CONTROLLER_SAVE_ALL, metadata,
                RequestBodyValidation.createAnnotationFor(metadata)));
        addIfMissing(builder, bulkRebinds(groups.replace(), bulkConfig, BulkOperation.UPDATE_ALL), UPDATE_ALL_METHOD,
            () -> envelopeOverride(UPDATE_ALL_METHOD, SpringClassNames.MVC_CONTROLLER_UPDATE_ALL, metadata,
                RequestBodyValidation.annotationFor(metadata)));
    }

    private static void addIfMissing(
        final TypeSpec.Builder builder, final boolean enabled, final String methodName,
        final Supplier<MethodSpec> override) {

        if (enabled && !declares(builder, methodName)) {

            builder.addMethod(override.get());
        }
    }

    private static boolean bulkRebinds(
        final List<String> operationGroups, final BulkConfig bulkConfig, final BulkOperation operation) {

        return !operationGroups.isEmpty() && bulkConfig.operations().contains(operation);
    }

    private static MethodSpec envelopeOverride(
        final String methodName, final ClassName iface, final EntityMetadata metadata,
        final AnnotationSpec validation) {

        final ParameterSpec request
            = BulkOverrideParameters.envelopeBodyParameter(DomainTypes.requestOf(metadata), validation);
        final ParameterSpec prefer = BulkOverrideParameters.preferHeaderParameter();
        final ParameterSpec queryParams = BulkOverrideParameters.bulkQueryParamsParameter();
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(request)
            .addParameter(prefer)
            .addParameter(queryParams)
            .addStatement("return $T.super.$N($N, $N, $N)", iface, methodName, request, prefer, queryParams)
            .build();
    }

    private static boolean declares(final TypeSpec.Builder builder, final String methodName) {

        for (final MethodSpec method: builder.methodSpecs) {

            if (methodName.equals(method.name)) {

                return true;
            }
        }
        return false;
    }
}
