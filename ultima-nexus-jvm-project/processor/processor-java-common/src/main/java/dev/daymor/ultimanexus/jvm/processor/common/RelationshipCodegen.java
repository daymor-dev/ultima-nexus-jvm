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

package dev.daymor.ultimanexus.jvm.processor.common;

/**
 * Codegen flags controlling which helper methods and
 * controller endpoints are generated for a relationship.
 *
 * {@snippet :
 *
 * RelationshipCodegen codegen = new RelationshipCodegen(true, true, false, false, false, false, true);
 * }
 *
 * @param  find           whether to generate a paginated finder
 *                        method
 * @param  count          whether to generate a count method
 * @param  exists         whether to generate an existence check
 *                        method
 * @param  link           whether to generate link / unlink
 *                        operations for {@code @ManyToMany}
 * @param  subResource    whether to generate a sub-resource
 *                        controller (ManyToOne only)
 * @param  patchable      whether the relationship can be replaced
 *                        wholesale via the parent entity's
 *                        {@code PATCH /\{id}} endpoint (opt-in for
 *                        {@code @OneToMany} / {@code @ManyToMany};
 *                        no-op for singular relationships, which
 *                        always accept FK swap regardless)
 * @param  hateoasLink    whether the parent entity's HATEOAS-aware
 *                        response advertises this relationship as a
 *                        {@code _links} entry (default {@code true};
 *                        no-op when the hosting entity does not opt
 *                        into {@code @Queryable(hateoas = true)} or
 *                        when the relationship has no reachable
 *                        endpoint)
 * @param  childrenEditor whether the parent's generated web form edits this
 *                        collection's ordered children in place
 *                        ({@code CHILDREN_EDITOR}; {@code @OneToMany} only)
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record RelationshipCodegen(
    boolean find, boolean count, boolean exists, boolean link, boolean subResource, boolean patchable,
    boolean hateoasLink, boolean childrenEditor) {

    /**
     * Default: every code-generation flag off, but
     * {@link #hateoasLink} on so a non-link descriptor still
     * cleanly composes with the parent's HATEOAS surface (the
     * link-rel emitter checks the relationship features in
     * addition to {@code hateoasLink}, so an all-off codegen
     * descriptor still emits no link).
     */
    public static final RelationshipCodegen NONE
        = new RelationshipCodegen(false, false, false, false, false, false, true);

    /**
     * Creates the flags of a relationship whose children are not edited in place.
     *
     * @param find        whether to generate a paginated finder method.
     * @param count       whether to generate a count method.
     * @param exists      whether to generate an existence check method.
     * @param link        whether to generate link / unlink operations.
     * @param subResource whether to generate a sub-resource controller.
     * @param patchable   whether the relationship can be replaced wholesale via PATCH.
     * @param hateoasLink whether the parent's HATEOAS response advertises the relationship.
     */
    public RelationshipCodegen(
        final boolean find, final boolean count, final boolean exists, final boolean link, final boolean subResource,
        final boolean patchable, final boolean hateoasLink) {

        this(find, count, exists, link, subResource, patchable, hateoasLink, false);
    }

    /**
     * Returns these flags without the collection reads, for an inverse
     * collection no owning side serves them from.
     *
     * {@snippet :
     *
     * RelationshipCodegen honest = codegen.withoutCollectionReads(); // find() and count() now false
     * }
     *
     * @return the flags with {@link #find()} and {@link #count()} off.
     */
    public RelationshipCodegen withoutCollectionReads() {

        return new RelationshipCodegen(false, false, exists, link, subResource, patchable, hateoasLink, childrenEditor);
    }
}
