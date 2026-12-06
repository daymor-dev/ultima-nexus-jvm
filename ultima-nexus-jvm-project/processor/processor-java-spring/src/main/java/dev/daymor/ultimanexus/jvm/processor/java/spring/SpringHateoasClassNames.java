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

import com.squareup.javapoet.ClassName;

/**
 * String-based {@link ClassName} constants for Spring HATEOAS and
 * the framework's HATEOAS surface, kept separate from
 * {@link SpringClassNames} to avoid pushing that file past the
 * project's {@code FileLength} ceiling.
 *
 * <p>
 * Generators reference these constants to emit HATEOAS-aware
 * generated code without taking compile-time dependencies on
 * Spring HATEOAS or the framework's runtime HATEOAS module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class SpringHateoasClassNames {

    /** Spring HATEOAS root package. */
    private static final String SPRING_HATEOAS = "org.springframework.hateoas";

    /** Framework Spring MVC HATEOAS runtime package. */
    private static final String SPRING_WEB_MVC_HATEOAS
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas";

    /** Framework vendor-neutral HATEOAS contracts package. */
    private static final String WEB_HATEOAS = "dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas";

    /**
     * Framework vendor-neutral pagination contracts package — source of {@link #CURSORED_PAGE} /
     * {@link #CURSOR_ENCODER}.
     */
    private static final String CONTRACT_PAGINATION = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

    /** {@code Link} — Spring HATEOAS hypermedia link record. */
    public static final ClassName HATEOAS_LINK = ClassName.get(SPRING_HATEOAS, "Link");

    /** {@code IanaLinkRelations} — IANA-registered HAL link-relation constants. */
    public static final ClassName IANA_LINK_RELATIONS = ClassName.get(SPRING_HATEOAS, "IanaLinkRelations");

    /** {@code EntityModel} — Spring HATEOAS single-resource hypermedia wrapper. */
    public static final ClassName ENTITY_MODEL = ClassName.get(SPRING_HATEOAS, "EntityModel");

    /** {@code PagedModel} — Spring HATEOAS offset-paged collection wrapper. */
    public static final ClassName PAGED_MODEL = ClassName.get(SPRING_HATEOAS, "PagedModel");

    /** {@code PagedModel.PageMetadata} — size / number / totalElements / totalPages quadruple. */
    public static final ClassName PAGED_MODEL_PAGE_METADATA = PAGED_MODEL.nestedClass("PageMetadata");

    /** {@code Affordances} — Spring HATEOAS explicit-form affordance builder (non-{@code methodOn}). */
    public static final ClassName AFFORDANCES = ClassName.get(SPRING_HATEOAS + ".mediatype", "Affordances");

    /** {@code LinkContribution} — vendor-neutral SPI for additional per-entity hypermedia links. */
    public static final ClassName LINK_CONTRIBUTION = ClassName.get(WEB_HATEOAS, "LinkContribution");

    /** {@code LinkBag} — insertion-ordered immutable container of {@code LinkContribution} output. */
    public static final ClassName LINK_BAG = ClassName.get(WEB_HATEOAS, "LinkBag");

    /** {@code LinkContributionRegistry} — runtime registry the generated link builder reads at construction. */
    public static final ClassName LINK_CONTRIBUTION_REGISTRY
        = ClassName.get(SPRING_WEB_MVC_HATEOAS, "LinkContributionRegistry");

    /** {@code HateoasLinkContextResolver} — singleton resolver for the per-request URL prefix. */
    public static final ClassName HATEOAS_LINK_CONTEXT_RESOLVER
        = ClassName.get(SPRING_WEB_MVC_HATEOAS, "HateoasLinkContextResolver");

    /** {@code CursoredPage} — vendor-neutral cursor-mode page interface used by the find-all cursor branch. */
    public static final ClassName CURSORED_PAGE = ClassName.get(CONTRACT_PAGINATION, "CursoredPage");

    /**
     * {@code CursorEncoder} — vendor-neutral cursor token encoder consumed by {@link #CURSOR_PAGED_MODEL_ASSEMBLER}.
     */
    public static final ClassName CURSOR_ENCODER = ClassName.get(CONTRACT_PAGINATION, "CursorEncoder");

    /** {@code CursorPagedModel} — Spring HATEOAS cursor-paged hypermedia model. */
    public static final ClassName CURSOR_PAGED_MODEL = ClassName.get(SPRING_WEB_MVC_HATEOAS, "CursorPagedModel");

    /**
     * {@code CursorPagedModelAssembler} — stateless utility wrapping a {@link #CURSORED_PAGE} into
     * {@link #CURSOR_PAGED_MODEL}.
     */
    public static final ClassName CURSOR_PAGED_MODEL_ASSEMBLER
        = ClassName.get(SPRING_WEB_MVC_HATEOAS, "CursorPagedModelAssembler");

    private SpringHateoasClassNames() {

        // Not instantiable
    }
}
