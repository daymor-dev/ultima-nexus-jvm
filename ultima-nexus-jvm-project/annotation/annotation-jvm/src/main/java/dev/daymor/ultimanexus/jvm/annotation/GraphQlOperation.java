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

/**
 * One operation a {@link ExposeGraphQl} surface may carry.
 *
 * <p>
 * These name the GraphQL fields rather than the HTTP verbs the REST
 * transport uses, because GraphQL splits its root fields by intent: the
 * reads become {@code Query} fields and the writes become {@code Mutation}
 * fields. Naming a subset on the annotation publishes only those fields,
 * so an entity can offer full CRUD over REST while exposing reads alone
 * over GraphQL.
 * </p>
 *
 * {@snippet :
 * @ExposeGraphQl(operations = {
 *     GraphQlOperation.FIND_BY_ID, GraphQlOperation.FIND_ALL
 * })
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ExposeGraphQl
 * @since  0.9.0
 */
public enum GraphQlOperation {

    /**
     * The single-entity read, published as a {@code Query} field taking
     * the identifier and returning the entity or {@code null}.
     */
    FIND_BY_ID,

    /**
     * The read by the natural identifier an entity declares with {@code @BusinessKey}, published as a {@code Query}
     * field named {@code <type>ByBusinessKey} that takes one argument per key property and returns the entity or
     * {@code null}. It is published only for an entity that declares a business key.
     */
    FIND_BY_BUSINESS_KEY,

    /**
     * The collection read, published as a {@code Query} field returning
     * the entity list. Filtering, sorting, and paging arguments are added
     * when the entity enables them.
     */
    FIND_ALL,

    /** The create write, published as a {@code Mutation} field. */
    SAVE,

    /**
     * The full-replacement write, published as a {@code Mutation} field
     * taking the identifier and the complete new state.
     */
    UPDATE_BY_ID,

    /**
     * The delete write, published as a {@code Mutation} field returning
     * whether a row was removed.
     */
    DELETE_BY_ID
}
