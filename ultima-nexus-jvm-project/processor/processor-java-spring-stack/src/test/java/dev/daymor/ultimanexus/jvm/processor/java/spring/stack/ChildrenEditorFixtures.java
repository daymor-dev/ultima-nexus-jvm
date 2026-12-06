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

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

/**
 * Parent entities for the generator tests of the ordered-children editor: a {@code Shelf} whose {@code books}
 * collection
 * declares {@code CHILDREN_EDITOR}, and one whose collection does not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildrenEditorFixtures {

    /** The package of the JDK collections and identifiers. */
    static final String JAVA_UTIL = "java.util";

    /** The package of the fixture types. */
    static final String PACKAGE = "com.example.library";

    /** The parent's simple name. */
    static final String SHELF = "Shelf";

    /** The parent's collection. */
    static final String BOOKS = "books";

    /** The parent's REST path. */
    static final String SHELVES_PATH = "/shelves";

    /** The type of the parent's identifier. */
    static final ClassName UUID_TYPE = ClassName.get(JAVA_UTIL, "UUID");

    /** The parent's table and the child's property pointing back. */
    private static final String SHELF_TABLE = "shelf";

    private ChildrenEditorFixtures() {

        // Not instantiable
    }

    /**
     * A parent whose {@code books} collection declares the editor.
     *
     * @return the metadata.
     */
    static EntityMetadata shelfWithEditor() {

        return parent(true);
    }

    /**
     * A parent whose {@code books} collection does not declare the editor.
     *
     * @return the metadata.
     */
    static EntityMetadata shelfWithoutEditor() {

        return parent(false);
    }

    private static EntityMetadata parent(final boolean editor) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, ClassName.get(PACKAGE, "BookEntity"),
                ClassName.get(PACKAGE, "Book")),
            new RelationshipMapping(false, "", SHELF_TABLE, false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, false, false, false, false, editor));
        final PropertyDescriptor books = new PropertyDescriptor(BOOKS, ClassName.get(JAVA_UTIL, "List"), List.of(),
            false, false, false, relationship);
        final PropertyDescriptor title
            = new PropertyDescriptor("title", ClassName.get(String.class), List.of(), false, false, false, null);

        return EntityMetadata.builder()
            .naming(PACKAGE, SHELF, ClassName.get(PACKAGE, SHELF), ClassName.get(PACKAGE, "ShelfEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(title, books), List.of())
            .api(CrudOperationSet.all(), SHELVES_PATH)
            .persistence(SHELF_TABLE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
