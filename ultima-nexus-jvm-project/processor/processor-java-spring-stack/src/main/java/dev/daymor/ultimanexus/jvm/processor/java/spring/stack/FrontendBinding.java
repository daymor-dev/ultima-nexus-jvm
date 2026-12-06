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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Resolves the data-binding-specific decisions the frontend generator makes.
 *
 * <p>
 * The generated views reach their data one of two ways, chosen by
 * {@code @GenerateFrontend(dataAccess = …)}: the monorepo {@code SERVICE} case
 * binds directly to the in-process {@code {Entity}Service}, and the multi-repo
 * {@code CLIENT} case binds to the generated typed {@code {Entity}Client} over a
 * {@code ClientTransport}. This helper concentrates every choice that differs
 * between the two — the rendered model type, the injected delegate, the
 * constructor wiring, the list fetch, and the save call — so the view generator
 * emits the same structure regardless of the binding.
 * </p>
 *
 * {@snippet :
 *
 * FrontendBinding binding = new FrontendBinding(metadata, directive);
 *
 * ClassName model = binding.modelType();
 *
 * CodeBlock save = binding.saveCall(CodeBlock.of("assemble(values)"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// One method per binding-specific decision the frontend generator delegates here (model type, delegate wiring,
// read/save/update calls for both the field-holding and captured callers) — the count is the size of the
// service-vs-client seam, not a decomposition smell.
@SuppressWarnings("PMD.TooManyMethods")
final class FrontendBinding {

    /** The write-delegate field name (service in monorepo, client in multi-repo). */
    static final String DELEGATE_FIELD = "delegate";

    /** The transport constructor-parameter name for the client-bound case. */
    static final String TRANSPORT_PARAM = "transport";

    /** Subpackage the generated typed client is emitted into. */
    private static final String CLIENT_SUBPACKAGE = ".client";

    /** Suffix of the generated typed client. */
    private static final String CLIENT_SUFFIX = "Client";

    /** Suffix of the generated filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** Suffix of the generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Field-assignment statement template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Delegate-save invocation template. */
    private static final String DELEGATE_SAVE = "$N.save($L)";

    /** Delegate-update-by-id invocation template. */
    private static final String DELEGATE_UPDATE = "$N.updateById($L, $L)";

    /** The {@code null} literal emitted for a request-DTO component the form does not supply. */
    private static final String NULL_LITERAL = "null";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The neutral frontend directive driving the binding. */
    private final FrontendDirective directive;

    /**
     * Creates a binding resolver for one entity's frontend.
     *
     * @param metadata  the entity metadata
     * @param directive the neutral frontend directive
     */
    FrontendBinding(final EntityMetadata metadata, final FrontendDirective directive) {

        this.metadata = metadata;
        this.directive = directive;
    }

    /**
     * Returns whether the views bind to the typed client over HTTP.
     *
     * @return {@code true} for the multi-repo client binding
     */
    boolean clientBound() {

        return directive.isClientBound();
    }

    /**
     * Returns whether the views read through a reactive service.
     *
     * <p>
     * Only the service binding can be reactive: the typed client speaks HTTP and answers
     * synchronously whatever stack serves it.
     * </p>
     *
     * @return {@code true} when the delegate returns publishers
     */
    boolean reactiveBound() {

        return !clientBound() && metadata.adapterPlan().isReactive();
    }

    /**
     * Returns the model type the views render: the response DTO for the client
     * binding (what the client returns), the domain type for the service binding.
     *
     * @return the rendered model type
     */
    ClassName modelType() {

        if (clientBound()) {

            return DomainTypes.responseOf(metadata);
        }
        return DomainTypes.domainOf(metadata);
    }

    /**
     * Returns the injected write-delegate type: the typed client in the multi-repo
     * case, the service in the monorepo case.
     *
     * @return the delegate field type
     */
    ClassName delegateType() {

        if (clientBound()) {

            return clientType();
        }
        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX);
    }

    /**
     * Adds the delegate constructor parameter and its assignment, wiring the typed
     * client from a transport in the client case or the service directly otherwise.
     *
     * @param  constructor the constructor being built
     * @return             the same builder, for chaining
     */
    MethodSpec.Builder bindDelegate(final MethodSpec.Builder constructor) {

        if (clientBound()) {

            return constructor.addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_PARAM, Modifier.FINAL)
                .addStatement("this.$N = new $T($N)", DELEGATE_FIELD, clientType(), TRANSPORT_PARAM);
        }
        return constructor.addParameter(delegateType(), DELEGATE_FIELD, Modifier.FINAL)
            .addStatement(ASSIGN, DELEGATE_FIELD, DELEGATE_FIELD);
    }

    /**
     * Adds the constructor parameter the write path needs when it cannot hold a
     * delegate field (the Vaadin form runs {@code super(...)} first): the transport
     * for the client case, the service delegate otherwise.
     *
     * @param  constructor the constructor being built
     * @return             the same builder, for chaining
     */
    MethodSpec.Builder writeParameter(final MethodSpec.Builder constructor) {

        if (clientBound()) {

            return constructor.addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_PARAM, Modifier.FINAL);
        }
        return constructor.addParameter(delegateType(), DELEGATE_FIELD, Modifier.FINAL);
    }

    /**
     * Returns the {@code findAll} body that populates the list, unwrapping the
     * client page in the multi-repo case.
     *
     * @return the list-fetch return expression
     */
    CodeBlock findAllCall() {

        if (clientBound()) {

            return CodeBlock.of("$N.findAll($T.empty(), null, null, null).content()", DELEGATE_FIELD,
                filterRequestType());
        }

        if (reactiveBound()) {

            return CodeBlock.of("$T.collect($N.findAll($T.empty(), $T.of($T.ofPage(1), $T.unsorted())))",
                FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, DELEGATE_FIELD, FrontendClassNames.FILTER_REQUEST,
                FrontendClassNames.FIND_ALL_QUERY, FrontendClassNames.PAGE_REQUEST, FrontendClassNames.ORDER);
        }

        return FrontendFirstPage.listCall(metadata, DELEGATE_FIELD);
    }

    /**
     * Returns the {@code findById} body, collecting the publisher on a reactive stack.
     *
     * @return the single-row fetch return expression
     */
    CodeBlock findByIdCall() {

        if (reactiveBound()) {

            return CodeBlock.of("$T.await($N.findById(id))", FrontendClassNames.REACTIVE_FRONTEND_BRIDGE,
                DELEGATE_FIELD);
        }
        return CodeBlock.of("$N.findById(id)", DELEGATE_FIELD);
    }

    /**
     * Returns the {@code deleteById} body, awaiting completion on a reactive stack.
     *
     * @return the delete invocation
     */
    CodeBlock deleteByIdCall() {

        if (reactiveBound()) {

            return CodeBlock.of("$T.awaitCompletion($N.deleteById(id))", FrontendClassNames.REACTIVE_FRONTEND_BRIDGE,
                DELEGATE_FIELD);
        }
        return CodeBlock.of("$N.deleteById(id)", DELEGATE_FIELD);
    }

    /**
     * Returns the {@code restoreById} body, awaiting completion on a reactive stack.
     *
     * @return the restore invocation
     */
    CodeBlock restoreByIdCall() {

        if (reactiveBound()) {

            return CodeBlock.of("$T.awaitCompletion($N.restoreById(id))", FrontendClassNames.REACTIVE_FRONTEND_BRIDGE,
                DELEGATE_FIELD);
        }
        return CodeBlock.of("$N.restoreById(id)", DELEGATE_FIELD);
    }

    /**
     * Returns the {@code findAllDeleted} body, collecting the publisher on a reactive stack.
     *
     * @return the trash-list invocation
     */
    CodeBlock findAllDeletedCall() {

        if (reactiveBound()) {

            return CodeBlock.of("$T.collect($N.findAllDeleted())", FrontendClassNames.REACTIVE_FRONTEND_BRIDGE,
                DELEGATE_FIELD);
        }
        return CodeBlock.of("$N.findAllDeleted()", DELEGATE_FIELD);
    }

    /**
     * Returns the save call for a caller that holds the delegate as a field (the
     * htmx controller): the field is the typed client in the multi-repo case and
     * the service in the monorepo case, so the same field invocation serves both.
     *
     * @param  body the assembled write-body expression
     * @return      the save invocation
     */
    CodeBlock saveCall(final CodeBlock body) {

        return CodeBlock.of(DELEGATE_SAVE, DELEGATE_FIELD, body);
    }

    /**
     * Returns the update-by-id call for a caller that holds the delegate as a field
     * (the htmx controller): the field is the typed client in the multi-repo case
     * and the service in the monorepo case, both exposing {@code updateById}, so the
     * same field invocation serves both.
     *
     * @param  id   the identifier expression of the entity to update
     * @param  body the assembled write-body expression
     * @return      the update invocation
     */
    CodeBlock updateCall(final CodeBlock id, final CodeBlock body) {

        return CodeBlock.of(DELEGATE_UPDATE, DELEGATE_FIELD, id, body);
    }

    /**
     * Returns the save call for a caller that cannot hold a field and instead
     * captured the write parameter (the Vaadin form, whose {@code super(...)} runs
     * first): the client is built inline from the captured transport in the
     * multi-repo case, and the captured service delegate is called otherwise.
     *
     * @param  body the assembled write-body expression
     * @return      the save invocation
     */
    CodeBlock capturedSaveCall(final CodeBlock body) {

        if (clientBound()) {

            return CodeBlock.of("new $T($N).save($L)", clientType(), TRANSPORT_PARAM, body);
        }
        return CodeBlock.of(DELEGATE_SAVE, DELEGATE_FIELD, body);
    }

    /**
     * Returns the update-by-id call for a caller that cannot hold a field and
     * instead captured the write parameter (the Vaadin form, whose {@code super(...)}
     * runs first): the client is built inline from the captured transport in the
     * multi-repo case, and the captured service delegate is called otherwise.
     *
     * @param  id   the identifier expression of the entity to update
     * @param  body the assembled write-body expression
     * @return      the update invocation
     */
    CodeBlock capturedUpdateCall(final CodeBlock id, final CodeBlock body) {

        if (clientBound()) {

            return CodeBlock.of("new $T($N).updateById($L, $L)", clientType(), TRANSPORT_PARAM, id, body);
        }
        return CodeBlock.of(DELEGATE_UPDATE, DELEGATE_FIELD, id, body);
    }

    /**
     * Returns a read accessor method reference for the given field on the model
     * type: a record component accessor for the client-bound response DTO and
     * for a domain type that is the author's own record, a bean getter for a
     * generated domain class. A primitive {@code boolean} getter uses the Lombok
     * {@code is} prefix rather than {@code get}.
     *
     * @param  fieldName the property name
     * @param  type      the property's declared type
     * @return           the accessor method name
     */
    String accessor(final String fieldName, final TypeName type) {

        if (clientBound()) {

            return fieldName;
        }

        return DomainTypes.readAccessor(metadata, modelType(), fieldName, type);
    }

    /**
     * Returns the write-body type the form assembles and the delegate saves: the
     * request DTO for the client binding (a record of the editable fields), the
     * rendered model for the service binding (built through its Lombok builder).
     *
     * @return the assembled write-body type
     */
    ClassName writeBodyType() {

        if (clientBound()) {

            return DomainTypes.requestOf(metadata);
        }
        return modelType();
    }

    /**
     * Assembles the write body from the ordered editable-field expressions: a
     * request-record canonical constructor for the client binding, the model's
     * Lombok builder for the service binding.
     *
     * @param  fieldNames the editable field names, in declaration order
     * @param  values     the coerced field expressions, aligned with fieldNames
     * @return            the constructed write-body expression
     */
    CodeBlock assembleBody(final List<String> fieldNames, final List<CodeBlock> values) {

        if (clientBound()) {

            return CodeBlock.of("new $T($L)", writeBodyType(), CodeBlock.join(dtoArguments(fieldNames, values), ", "));
        }
        return serviceBuilder(fieldNames, values, null);
    }

    /**
     * Assembles the update write body from the ordered editable-field expressions,
     * carrying the identifier the update port requires.
     *
     * <p>
     * The framework's update port rejects a model whose identifier is absent or
     * differs from the path id, so — unlike the create body — the service-bound
     * model must set the identifier onto its builder. The client-bound request DTO
     * needs no change: the typed client sends the identifier in the update call's
     * own argument, matching how the REST surface carries it in the path.
     * </p>
     *
     * @param  id         the identifier expression to set on the update body
     * @param  fieldNames the editable field names, in declaration order
     * @param  values     the coerced field expressions, aligned with fieldNames
     * @return            the constructed update-body expression
     */
    CodeBlock assembleUpdateBody(final CodeBlock id, final List<String> fieldNames, final List<CodeBlock> values) {

        if (clientBound()) {

            return assembleBody(fieldNames, values);
        }
        return serviceBuilder(fieldNames, values, id);
    }

    private CodeBlock serviceBuilder(
        final List<String> fieldNames, final List<CodeBlock> values, final @Nullable CodeBlock id) {

        final CodeBlock.Builder body = CodeBlock.builder().add("$T.builder()", writeBodyType());

        if (id != null) {

            body.add("\n    .id($L)", id);
        }

        for (int index = 0; index < fieldNames.size(); index++) {

            body.add("\n    .$L($L)", fieldNames.get(index), values.get(index));
        }
        return body.add("\n    .build()").build();
    }

    /**
     * Builds the positional constructor arguments for the client-bound request
     * DTO, aligning them with the record's full component order.
     *
     * <p>
     * The request record carries a component per write-relevant property — every
     * scalar plus every to-one relationship and embeddable — and a SINGLE unified
     * DTO also prepends the id. Collection-valued relationships are omitted from the
     * DTO wire shape (they are reached through their own sub-resource), so they carry
     * no component here. Only editable scalars are form fields, so each of those
     * keeps its coerced value while the id and every remaining component is passed
     * {@code null}, matching the record's constructor.
     * </p>
     *
     * @param  fieldNames the editable field names, in declaration order
     * @param  values     the coerced field expressions, aligned with fieldNames
     * @return            the constructor argument expressions, in DTO component order
     */
    private List<CodeBlock> dtoArguments(final List<String> fieldNames, final List<CodeBlock> values) {

        final Map<String, CodeBlock> byName = new HashMap<>();

        for (int index = 0; index < fieldNames.size(); index++) {

            byName.put(fieldNames.get(index), values.get(index));
        }
        final List<CodeBlock> arguments = new ArrayList<>();

        if (metadata.dtoContext().mode() == DtoConfig.Mode.SINGLE) {

            arguments.add(CodeBlock.of(NULL_LITERAL));
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && property.relationship().isCollection()) {

                continue;
            }
            arguments.add(byName.getOrDefault(property.fieldName(), CodeBlock.of(NULL_LITERAL)));
        }
        return arguments;
    }

    ClassName clientType() {

        return ClassName.get(metadata.packageName() + CLIENT_SUBPACKAGE, metadata.entitySimpleName() + CLIENT_SUFFIX);
    }

    private ClassName filterRequestType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
    }
}
