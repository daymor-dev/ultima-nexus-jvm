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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * What a parent's collection asked for when it declared
 * {@code CREATE_WITH_CHILDREN}: to be created together with its children.
 *
 * <p>
 * The request is written by the child's stack — only the child's side knows the
 * key that ties its rows to the parent and the types it writes them with — so the
 * child's relationship carries what it needs to know about the parent: the field
 * the children are named after, and the parent's boundary types.
 * </p>
 *
 * {@snippet :
 *
 * ChildrenCreation creation = new ChildrenCreation("entries", playlistTypology, playlistSource, playlistEntity);
 *
 * ClassName service = creation.parentService(); // com.example.PlaylistService
 * }
 *
 * @param  collection       the parent's collection field the children are named after.
 * @param  parentTypology   the parent's resolved boundary types.
 * @param  parentSource     the parent's source type.
 * @param  parentEntity     the parent's persistence entity, beside which its service and controller are generated.
 * @param  parentRestricted whether the parent restricts the writing of one of its fields to some roles, which only
 *                          the parent's own surfaces can check.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ChildrenCreation(
    String collection, DtoTypology parentTypology, ClassName parentSource, ClassName parentEntity,
    boolean parentRestricted) {

    /**
     * Creates what a parent asked for, whose fields are all open to write.
     *
     * @param collection     the parent's collection field the children are named after.
     * @param parentTypology the parent's resolved boundary types.
     * @param parentSource   the parent's source type.
     * @param parentEntity   the parent's persistence entity.
     */
    public ChildrenCreation(
        final String collection, final DtoTypology parentTypology, final ClassName parentSource,
        final ClassName parentEntity) {

        this(collection, parentTypology, parentSource, parentEntity, false);
    }

    /**
     * Returns the parent's generated service.
     *
     * @return the parent's service type.
     */
    public ClassName parentService() {

        return ClassName.get(parentEntity.packageName(), parentSource.simpleName() + "Service");
    }

    /**
     * Returns the parent's generated controller, the one a created parent's
     * location points at.
     *
     * @return the parent's controller type.
     */
    public ClassName parentController() {

        return ClassName.get(parentEntity.packageName(), parentSource.simpleName() + "Controller");
    }

    /**
     * Returns the field the parent is carried in, in the request and the
     * response: the parent's name, lower-cased at its first letter.
     *
     * @return the parent's field name.
     */
    public String parentField() {

        return NamingConventions.decapitalize(parentSource.simpleName());
    }

    /**
     * Returns the name the generated types share: the parent, {@code With}, and the
     * collection.
     *
     * @return the shared name prefix, for example {@code PlaylistWithEntries}.
     */
    public String baseName() {

        return parentSource.simpleName() + "With" + NamingConventions.capitalize(collection);
    }

    /**
     * Returns the path segment the request is mapped under, after the parent's
     * collection path.
     *
     * @return {@code with-} followed by the collection in kebab case.
     */
    public String pathSegment() {

        return "with-" + NamingConventions.toKebabCase(collection);
    }
}
