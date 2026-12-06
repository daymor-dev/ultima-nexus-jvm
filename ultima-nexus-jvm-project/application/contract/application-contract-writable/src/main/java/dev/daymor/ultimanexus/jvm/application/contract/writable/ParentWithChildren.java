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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.List;

/**
 * The body of a command that creates a parent together with its children: the
 * parent, and the children that belong to it.
 *
 * <p>
 * A generated command type implements this for one parent and one collection, so
 * a transport can rebuild it from a command line or a message and hand the two
 * parts to {@link ChildrenCreatable}. The children name no parent: they take the
 * one being created.
 * </p>
 *
 * {@snippet :
 *
 * public record ShelfWithBooksCommand(Shelf shelf, List<Book> books) implements ParentWithChildren<Shelf, Book> {
 *
 *     @Override
 *     public Shelf parent() {
 *
 *         return shelf;
 *     }
 *
 *     @Override
 *     public List<Book> children() {
 *
 *         return books;
 *     }
 * }
 * }
 *
 * @param  <P> The parent type.
 * @param  <C> The child type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ParentWithChildren<P, C> {

    /**
     * Returns the parent to create.
     *
     * @return the parent.
     */
    P parent();

    /**
     * Returns the children to create under the parent, in the order given.
     *
     * @return the children.
     */
    List<C> children();
}
