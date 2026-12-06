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

package dev.daymor.ultimanexus.jvm.processor.common.controller;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;

/**
 * The vendor-neutral signals that determine which collaborators a
 * generated {@code {Entity}Controller} injects, supplied identically by
 * both the controller generator and the {@code @WebMvcTest} slice-test
 * emitter so the {@link ControllerCollaboratorResolver} can act as their
 * single source of truth.
 *
 * <p>
 * Each flag mirrors one condition in the controller generator: the patch,
 * bulk, body-driven patch-all, query (on-the-fly projection), restricted
 * field access, and HATEOAS surfaces, plus the per-entity types those
 * surfaces inject ({@code {Entity}MergeDtoPatchParser},
 * {@code {Entity}LinkBuilder}, the SPLIT/SINGLE {@code {Entity}DtoMapper},
 * and the entity type that parameterises
 * {@code OnTheFlyFilterSpecBuilder<E>}). The business actions and any
 * user-declared custom dependencies complete the set.
 * </p>
 *
 * @param  controllerPackage     the package the controller is generated into.
 * @param  entitySimpleName      the entity simple name, used to build the
 *                               per-action {@code {Entity}{Verb}InputAdapter}
 *                               collaborator names.
 * @param  inputAdapterType      the always-present {@code {Entity}InputAdapter}.
 * @param  entityType            the entity type parameterising
 *                               {@code OnTheFlyFilterSpecBuilder<E>}.
 * @param  mergeDtoParserBean    the {@code @Qualifier} bean name for the
 *                               per-entity merge-DTO patch parser.
 * @param  linkBuilderType       the per-entity {@code {Entity}LinkBuilder}.
 * @param  dtoMapperType         the per-entity {@code {Entity}DtoMapper}
 *                               injected under HATEOAS, or {@code null} when
 *                               the DTO topology has no mapper (NONE / SAME).
 * @param  hasPatch              whether the multi-strategy PATCH parsers are
 *                               injected ({@code patchById || patchFiltered}).
 * @param  hasBulk               whether the bulk-support quartet is injected.
 * @param  hasPatchAll           whether the body-driven PATCH-all quartet is
 *                               injected.
 * @param  queryEnabled          whether the on-the-fly projection trio is
 *                               injected.
 * @param  filterEnabled         whether {@code OnTheFlyFilterSpecBuilder<E>}
 *                               is injected (query + filterable).
 * @param  restrictedFieldAccess whether the restricted-field registry and
 *                               security-context accessor are injected.
 * @param  hateoasEnabled        whether the HATEOAS link collaborators are
 *                               injected.
 * @param  actions               the entity's business actions (one adapter
 *                               each, plus the async responder when any is
 *                               asynchronous).
 * @param  asyncCrudEnabled      whether at least one CRUD or bulk operation
 *                               is made asynchronous by {@code @Async}, so
 *                               the async responder is injected even with no
 *                               asynchronous action.
 * @param  customDependencies    the user-declared custom controller
 *                               dependencies.
 * @param  exportEnabled         whether {@code @Export} injects the read
 *                               port, column resolver, and port list.
 * @param  types                 the framework {@link ClassName} carrier.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record ControllerShapeInputs(
    String controllerPackage, String entitySimpleName, ClassName inputAdapterType, ClassName entityType,
    String mergeDtoParserBean, ClassName linkBuilderType, @Nullable ClassName dtoMapperType, boolean hasPatch,
    boolean hasBulk, boolean hasPatchAll, boolean queryEnabled, boolean filterEnabled, boolean restrictedFieldAccess,
    boolean hateoasEnabled, ActionCatalog actions, boolean asyncCrudEnabled, List<CustomDependency> customDependencies,
    boolean exportEnabled, ControllerCollaboratorTypes types) {

    /**
     * Creates the inputs with a defensive copy of the custom
     * dependencies.
     *
     * @param controllerPackage     the controller package.
     * @param entitySimpleName      the entity simple name.
     * @param inputAdapterType      the input-adapter type.
     * @param entityType            the entity type.
     * @param mergeDtoParserBean    the merge-DTO parser qualifier bean.
     * @param linkBuilderType       the link-builder type.
     * @param dtoMapperType         the DTO-mapper type, or {@code null}.
     * @param hasPatch              whether PATCH parsers are injected.
     * @param hasBulk               whether bulk support is injected.
     * @param hasPatchAll           whether PATCH-all support is injected.
     * @param queryEnabled          whether on-the-fly projection is on.
     * @param filterEnabled         whether the filter spec builder is on.
     * @param restrictedFieldAccess whether restricted-field beans are on.
     * @param hateoasEnabled        whether HATEOAS link beans are on.
     * @param actions               the business actions.
     * @param asyncCrudEnabled      whether an async CRUD or bulk operation
     *                              injects the async responder.
     * @param customDependencies    the custom dependencies.
     * @param exportEnabled         whether {@code @Export} injects the read
     *                              port, the column resolver, and the port
     *                              list.
     * @param types                 the framework type carrier.
     */
    public ControllerShapeInputs {

        customDependencies = List.copyOf(customDependencies);
    }
}
