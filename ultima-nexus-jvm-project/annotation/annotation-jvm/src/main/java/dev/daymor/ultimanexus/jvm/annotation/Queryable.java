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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configures query capabilities for the generated CRUD surface:
 * filtering, pagination, projections, HATEOAS, and count.
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true, count = true)
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * <p>
 * This annotation may also be written on another annotation, so that a bundle
 * such as {@link CrudApi} carries it. That is why it is retained in the class
 * file and targets annotation types: a source-retained annotation is dropped
 * when the annotation carrying it is compiled, leaving a bundle shipped in a jar
 * with none of the configuration it declares.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
public @interface Queryable {

    /**
     * Whether to generate specification-based filtering on all
     * entity properties.
     *
     * @return true to enable filtering
     */
    boolean filterable() default false;

    /**
     * Fine-grained selection of filterable properties.
     *
     * <p>
     * Defaults to "all properties filterable" (empty
     * {@code include} and empty {@code exclude} on
     * {@link FilterableFields}). Use this to whitelist a subset
     * of properties or to exclude sensitive ones.
     * </p>
     *
     * @return the filterable field selection rule
     */
    FilterableFields fields() default @FilterableFields;

    /**
     * Pagination configuration.
     *
     * <p>
     * When {@code "OFFSET"} (default), generates standard
     * page/size/sort parameters. When {@code "CURSOR"}, generates
     * cursor-based pagination.
     * </p>
     *
     * @return the pagination strategy
     */
    String pagination() default "OFFSET";

    /**
     * The cursor field for cursor-based pagination.
     *
     * @return the field name, or empty for default (createdAt)
     */
    String cursor() default "";

    /**
     * Projection record classes for read-only views.
     *
     * @return the projection classes
     */
    Class<?>[] projections() default {};

    /**
     * Whether to generate HATEOAS/HAL links on responses.
     *
     * @return true to enable HATEOAS
     */
    boolean hateoas() default false;

    /**
     * Whether to generate a count endpoint.
     *
     * @return true to enable count
     */
    boolean count() default false;

    /**
     * Whether to generate the {@code GET /aggregate} endpoint.
     *
     * <p>
     * When {@code true}, the framework emits the typed
     * {@code {Entity}AggregateRequest} record alongside the
     * {@code {Entity}FilterRequest} and wires the filter-aware
     * aggregate chain (repository → service → controller) onto
     * {@code GET /aggregate}. The endpoint accepts repeatable
     * {@code ?aggregate=[alias:][field.]function()} expressions
     * and a {@code ?groupBy=field1,field2} list, scoped by the
     * same typed filter parameters as the find / count endpoints.
     * </p>
     *
     * <p>
     * Per-property opt-in is required: only properties annotated
     * with {@link Aggregatable} can appear in {@code ?aggregate=}
     * and only properties annotated with {@link Groupable} can
     * appear in {@code ?groupBy=}. The field-less {@code count()}
     * is always available.
     * </p>
     *
     * @return true to enable aggregation
     */
    boolean aggregate() default false;

    /**
     * Per-entity baseline relationship paths to eagerly fetch on
     * every paginated read, avoiding the N+1 query problem when
     * downstream code touches the listed associations.
     *
     * <p>
     * Each entry is a dotted relationship path
     * ({@code "company"}, {@code "company.address"}). The wire-form
     * {@code ?expand=...} query parameter is additive — paths it
     * supplies are unioned with this baseline rather than
     * overriding it. Use this knob when an entity is virtually
     * always serialized with a specific relationship; leave empty
     * to keep the default lazy-loading behaviour and let callers
     * opt in per request.
     * </p>
     *
     * <p>
     * Combining more than one {@code *ToMany} top-level path on
     * the same entity (whether through this baseline or
     * {@code ?expand=}) is rejected at request time with
     * {@code 400 Bad Request}; Hibernate would otherwise raise
     * {@code MultipleBagFetchException} or silently merge results
     * in memory. Issue separate requests, one per collection.
     * </p>
     *
     * @return The baseline fetch paths, in the order they should
     *         be combined into the per-request fetch plan.
     */
    String[] defaultExpand() default {};

    /**
     * Whether to split the generated persistence stack into a
     * read model and a write model (CQRS).
     *
     * <p>
     * When {@code true}, the framework emits a read-only
     * {@code {Entity}ReadRepository} / {@code {Entity}ReadOutputPort}
     * carrying the query operations (find, exists, count, aggregate —
     * where caching is woven) and a write-only
     * {@code {Entity}WriteRepository} / {@code {Entity}WriteOutputPort}
     * carrying the command operations (save, update, delete — where
     * the domain-event publish is woven). The generated
     * {@code {Entity}Service} injects both ports; queries flow through
     * the read model and commands through the write model.
     * </p>
     *
     * <p>
     * Both models target the same database and schema, so reads always
     * observe committed writes — there is no eventual consistency. The
     * split is a logical separation of the query and command surfaces,
     * not a second datastore. Leave {@code false} for the default
     * unified persistence stack.
     * </p>
     *
     * {@snippet :
     * @GenerateStack
     * @Queryable(cqrs = true)
     * public record Company(@Nullable UUID id, String name) {}
     * }
     *
     * @return true to generate distinct read and write models
     */
    boolean cqrs() default false;
}
