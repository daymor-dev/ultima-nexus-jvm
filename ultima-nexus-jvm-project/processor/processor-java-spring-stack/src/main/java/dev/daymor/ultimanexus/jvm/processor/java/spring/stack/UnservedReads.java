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

import java.util.function.Consumer;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;

/**
 * Reports a read that was declared for this entity to serve and that its stack
 * cannot serve, naming what to declare instead.
 *
 * <p>
 * A read declared on another entity's side — a parent's collection, a target's
 * owners — is served from this entity's surfaces, so the declaration is
 * legal where it is written and unservable only here. Staying silent would let
 * it answer {@code 404} at run time; a note says so at compile time instead,
 * and a note rather than a warning so a {@code -Werror} build does not fail on
 * a legal declaration.
 * </p>
 *
 * {@snippet :
 *
 * UnservedReads unserved = new UnservedReads(metadata, surfaces, notes);
 *
 * unserved.checkFind("Shelf.books", "shelf", true);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubResourceCoordinator
 * @see    ManyToManyCoordinator
 * @since  0.9.0
 */
final class UnservedReads {

    /** The entity whose surfaces serve the read. */
    private final EntityMetadata metadata;

    /** The read surfaces its stack generates. */
    private final QuerySurfaces surfaces;

    /** Where each note goes. */
    private final Consumer<String> notes;

    /**
     * Creates the reporter for one entity.
     *
     * @param entity    the entity whose surfaces serve the read.
     * @param generated the read surfaces its stack generates.
     * @param sink      where each note goes.
     */
    UnservedReads(final EntityMetadata entity, final QuerySurfaces generated, final Consumer<String> sink) {

        this.metadata = entity;
        this.surfaces = generated;
        this.notes = sink;
    }

    /**
     * Returns whether this entity can serve a listing.
     *
     * @return whether it generates a filtered find-all.
     */
    boolean listable() {

        return surfaces.filtered() && metadata.operations().hasFindAll();
    }

    /**
     * Reports a declared {@code FIND} this entity cannot serve.
     *
     * @param declaredBy where the read was declared, for example
     *                   {@code Shelf.books}.
     * @param field      the field on this entity it is served from.
     * @param declared   whether {@code FIND} was declared at all.
     */
    void checkFind(final String declaredBy, final String field, final boolean declared) {

        if (declared && !listable()) {

            notes.accept(served(declaredBy, "FIND", field)
                + " generates no filtered read to serve it from. Declare"
                + " @Queryable(filterable = true) and the FIND_ALL operation on "
                + owner()
                + '.');
        }
    }

    /**
     * Reports a declared {@code COUNT} this entity cannot serve.
     *
     * @param declaredBy where the read was declared.
     * @param field      the field on this entity it is served from.
     * @param declared   whether {@code COUNT} was declared at all.
     */
    void checkCount(final String declaredBy, final String field, final boolean declared) {

        if (declared && !surfaces.counted()) {

            notes.accept(served(declaredBy, "COUNT",
                field) + " generates no count to serve it from. Declare the COUNT" + " operation on " + owner() + '.');
        }
    }

    /**
     * Reports a read a store without joins cannot correlate, because nothing
     * writes the join table it would read the owners from.
     *
     * @param declaredBy where the read was declared.
     * @param field      the many-to-many on this entity it is served from.
     */
    void noJoinTable(final String declaredBy, final String field) {

        notes.accept(declaredBy
            + " declares a read served from "
            + owner()
            + '.'
            + field
            + ", which this store can"
            + " only correlate through the join table the link surface writes. Declare LINK on "
            + owner()
            + '.'
            + field
            + '.');
    }

    private String served(final String declaredBy, final String read, final String field) {

        return declaredBy + " declares " + read + ", served from " + owner() + '.' + field + ", but " + owner();
    }

    private String owner() {

        return metadata.entitySimpleName();
    }
}
