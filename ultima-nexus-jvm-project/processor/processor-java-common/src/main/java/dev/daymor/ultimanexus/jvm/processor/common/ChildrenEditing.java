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
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * What a parent's collection asked for when it declared
 * {@code CHILDREN_EDITOR}: its ordered children edited in place on the parent's
 * generated web form.
 *
 * <p>
 * The accessor the form reads and saves the children through is written by the
 * child's stack - only the child knows the key tying its rows to the parent and
 * the types it is written with - so the child's relationship carries what it needs
 * to know about the parent: the collection the editor is named after, the parent's
 * source type and the type of its identifier.
 * </p>
 *
 * {@snippet :
 *
 * ChildrenEditing editing = new ChildrenEditing("books", shelfSource, shelfModel, ClassName.get(UUID.class));
 *
 * String accessor = editing.accessorName(); // ShelfBooksFrontendChildrenAccessor
 * }
 *
 * @param  collection   the parent's collection field the editor is named after.
 * @param  parentSource the parent's source type.
 * @param  parentModel  the type a child holds its parent as: the parent's domain type.
 * @param  parentIdType the type of the parent's identifier, boxed.
 * @param  parentEntity the parent's persistence entity, beside which its service is generated.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record ChildrenEditing(
    String collection, ClassName parentSource, ClassName parentModel, TypeName parentIdType, ClassName parentEntity) {

    /** The suffix of the generated accessor. */
    public static final String ACCESSOR_SUFFIX = "FrontendChildrenAccessor";

    /**
     * Creates the declaration of a parent whose service sits beside its source type.
     *
     * @param collection   the parent's collection field the editor is named after.
     * @param parentSource the parent's source type.
     * @param parentModel  the type a child holds its parent as.
     * @param parentIdType the type of the parent's identifier, boxed.
     */
    public ChildrenEditing(
        final String collection, final ClassName parentSource, final ClassName parentModel,
        final TypeName parentIdType) {

        this(collection, parentSource, parentModel, parentIdType, parentSource);
    }

    /**
     * Returns the parent's generated service: the one that reads the parent as its own pages do, and that decides
     * whether the caller may change it.
     *
     * @return the service type.
     */
    public ClassName parentService() {

        return ClassName.get(parentEntity.packageName(), parentSource.simpleName() + "Service");
    }

    /**
     * Returns the simple name of the generated accessor.
     *
     * @return the parent, the collection and {@code FrontendChildrenAccessor}.
     */
    public String accessorName() {

        return accessorName(parentSource.simpleName(), collection);
    }

    /**
     * Returns the simple name of the accessor generated for a collection.
     *
     * @param  parent     the parent's simple name.
     * @param  collection the parent's collection field.
     * @return            the parent, the collection and {@code FrontendChildrenAccessor}.
     */
    public static String accessorName(final String parent, final String collection) {

        return parent + NamingConventions.capitalize(collection) + ACCESSOR_SUFFIX;
    }

    /**
     * Returns the simple name of the generated authorizer applying the child's role rules to the editor.
     *
     * @return the parent, the collection and {@code ChildrenAuthorizer}.
     */
    public String authorizerName() {

        return parentSource.simpleName() + NamingConventions.capitalize(collection) + "ChildrenAuthorizer";
    }

    /**
     * Returns the path an editor of a collection is served at.
     *
     * @param  collection the parent's collection field.
     * @return            the parent's identifier, then the collection in kebab case and {@code -editor}.
     */
    public static String restPath(final String collection) {

        return "/{id}/" + NamingConventions.toKebabCase(collection) + "-editor";
    }

    /**
     * Returns the path, below the parent's REST path, the editor is served at for a client that has no page of its
     * own: a read answering the whole editor and a replace storing the list.
     *
     * @return the parent's identifier, then the collection in kebab case and {@code -editor}.
     */
    public String restPath() {

        return restPath(collection);
    }

    /**
     * Returns the simple name of the generated controller serving the editor to a client that has no page of its own.
     *
     * @return the parent, the collection and {@code ChildrenEditorController}.
     */
    public String controllerName() {

        return parentSource.simpleName() + NamingConventions.capitalize(collection) + "ChildrenEditorController";
    }
}
