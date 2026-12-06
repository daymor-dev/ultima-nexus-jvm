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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The data operations a generated Vaadin view needs, independent of how the data
 * is reached.
 *
 * <p>
 * This is the seam that keeps the base views entity-agnostic and the monorepo /
 * multi-repo split clean. A generated {@code {Entity}ListView} /
 * {@code {Entity}FormView} supplies an accessor whose implementation either calls
 * the in-process application ports (the {@code ServiceBinding} case) or the
 * generated typed client over HTTP (the {@code ClientBinding} case). The base
 * views call only these read-and-delete operations, so they render the same
 * regardless of the binding; the write path is assembled by the generated form
 * from its typed request, keeping this seam free of the request/response split.
 * </p>
 *
 * {@snippet :
 *
 * FrontendDataAccessor<BlogPostResponse, UUID> accessor = new FrontendDataAccessor<>() {
 *
 *     @Override
 *     public List<BlogPostResponse> findAll() {
 *
 *         return blogPostService.findAll();
 *     }
 *     // findById / deleteById / idOf delegating to the same service
 * };
 * }
 *
 * @param  <M> the entity model type the view renders (the response DTO)
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendDataAccessor<M, I> {

    /**
     * Returns all entities to populate the list view.
     *
     * @return the entities, never {@code null}
     */
    List<M> findAll();

    /**
     * Returns all entities in a stable, request-independent order, so the list view
     * renders the same sequence on every load rather than the arbitrary order the
     * underlying store happens to return.
     *
     * <p>
     * Orders by the entity identifier: by its natural order when the identifier is
     * {@link Comparable} (the framework's identifiers always are), and by its string
     * form otherwise. Entities without an identifier sort last. The list views call
     * this instead of {@link #findAll()} so that rendering is deterministic; an
     * accessor whose backend already returns a meaningful order may override it.
     * </p>
     *
     * {@snippet :
     *
     * // A generated list view renders a stable sequence every request.
     * for (BlogPostResponse post: accessor.findAllOrdered()) {
     *
     *     // render row
     * }
     * }
     *
     * @return the entities in a stable order, never {@code null}
     */
    default List<M> findAllOrdered() {

        final List<M> entities = new ArrayList<>(findAll());
        entities.sort(Comparator.comparing(this::idOf, FrontendDataAccessor::compareIds));
        return entities;
    }

    /**
     * Returns the entity with the given identifier, or {@code null} when absent.
     *
     * @param  id the identifier to look up
     * @return    the entity, or {@code null} if none exists
     */
    @Nullable
    M findById(I id);

    /**
     * Deletes the entity with the given identifier.
     *
     * @param id the identifier to delete
     */
    void deleteById(I id);

    /**
     * Returns the identifier of the given entity, used to drive edit and delete
     * actions from a selected row.
     *
     * @param  model the entity to read the identifier from
     * @return       the identifier, or {@code null} for a not-yet-persisted entity
     */
    @Nullable
    I idOf(M model);

    @SuppressWarnings("unchecked")
    private static int compareIds(final @Nullable Object left, final @Nullable Object right) {

        if (left == null || right == null) {

            return Boolean.compare(left == null, right == null);
        }

        if (left instanceof final Comparable<?> comparable && left.getClass() == right.getClass()) {

            return ((Comparable<Object>) comparable).compareTo(right);
        }
        return left.toString().compareTo(right.toString());
    }
}
