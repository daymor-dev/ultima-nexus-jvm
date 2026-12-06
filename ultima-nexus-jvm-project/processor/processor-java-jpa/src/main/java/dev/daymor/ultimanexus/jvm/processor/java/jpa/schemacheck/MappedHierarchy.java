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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

/**
 * The generated types a mapping is made of, and the answers the persistence
 * provider derives from their hierarchy: which table an entity's rows live
 * in, which key identifies them, and which fields map into that table.
 *
 * <p>
 * Table names are the physical names the provider resolves, as
 * {@link PhysicalNames} derives them.
 * </p>
 *
 * {@snippet :
 *
 * MappedHierarchy hierarchy = new MappedHierarchy(types, keyWrappers);
 *
 * String table = hierarchy.tableOf(ClassName.get("com.example", "CompanyEntity"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MappedHierarchy {

    /** The strategy storing a whole hierarchy in its root's table. */
    static final String SINGLE_TABLE = "SINGLE_TABLE";

    /** The strategy storing each subtype in a table of its own joined to its parent's. */
    static final String JOINED = "JOINED";

    /** The strategy storing each concrete type in a complete table of its own. */
    static final String TABLE_PER_CLASS = "TABLE_PER_CLASS";

    /** The {@code strategy} member of {@code @Inheritance}. */
    private static final String STRATEGY = "strategy";

    /** Every generated type, by name. */
    private final Map<ClassName, TypeSpec> types;

    /** The single column of each generated key wrapper, by wrapper type. */
    private final Map<ClassName, KeyColumn> keyWrappers;

    /** Finds the key fields of an entity. */
    private final KeyFields keyFields = new KeyFields(this);

    /**
     * Creates the hierarchy over the generated types.
     *
     * @param types       every generated type, by name.
     * @param keyWrappers the column of each key wrapper generated as raw
     *                    source, by wrapper type.
     */
    MappedHierarchy(final Map<ClassName, TypeSpec> types, final Map<ClassName, KeyColumn> keyWrappers) {

        this.types = types;
        this.keyWrappers = keyWrappers;
    }

    /**
     * Returns the finder of the fields declaring an entity's key.
     *
     * @return the finder.
     */
    KeyFields keys() {

        return keyFields;
    }

    /**
     * Returns every generated entity the view can resolve, in the order the
     * types were added.
     *
     * <p>
     * An entity with no key field anywhere in its added hierarchy — a subtype
     * whose generated parent was not added — declares neither its key nor, for
     * a single-table hierarchy, its table; it is left out rather than resolved
     * as if it stood alone.
     * </p>
     *
     * @return the entity types.
     */
    List<ClassName> entities() {

        final List<ClassName> entities = new ArrayList<>();

        for (final Map.Entry<ClassName, TypeSpec> type: types.entrySet()) {

            if (MappingAnnotations.has(type.getValue().annotations, MappingAnnotations.ENTITY)
                && keyFields.first(type.getKey()) != null) {

                entities.add(type.getKey());
            }
        }
        return entities;
    }

    /**
     * Returns a generated type.
     *
     * @param  type the type name.
     * @return      its specification, or {@code null} when it was not
     *              generated.
     */
    @Nullable
    TypeSpec specOf(final TypeName type) {

        return types.get(rawClass(type));
    }

    /**
     * Returns whether a type is a generated entity.
     *
     * @param  type the type name.
     * @return      whether it is mapped as an entity.
     */
    boolean isEntity(final TypeName type) {

        return MappingAnnotations.has(annotationsOf(type), MappingAnnotations.ENTITY);
    }

    /**
     * Returns whether a type is a generated embeddable or a key wrapper.
     *
     * @param  type the type name.
     * @return      whether its fields map into its owner's table.
     */
    boolean isEmbeddable(final TypeName type) {

        return keyWrappers.containsKey(rawClass(type))
            || MappingAnnotations.has(annotationsOf(type), MappingAnnotations.EMBEDDABLE);
    }

    /**
     * Returns the entity whose table holds the hierarchy's shared state.
     *
     * @param  entity an entity.
     * @return        its topmost entity ancestor, or itself.
     */
    ClassName rootOf(final ClassName entity) {

        ClassName root = entity;

        for (final ClassName ancestor: ancestorsOf(entity)) {

            if (isEntity(ancestor)) {

                root = ancestor;
            }
        }
        return root;
    }

    /**
     * Returns whether an entity extends another entity.
     *
     * @param  entity an entity.
     * @return        whether it is a subtype in an entity hierarchy.
     */
    boolean hasEntityParent(final ClassName entity) {

        return !rootOf(entity).equals(entity);
    }

    /**
     * Returns the inheritance strategy of an entity's hierarchy.
     *
     * @param  entity an entity.
     * @return        the root's declared strategy, the single-table default
     *                when it declares none.
     */
    String strategyOf(final ClassName entity) {

        final @Nullable AnnotationSpec inheritance
            = MappingAnnotations.find(annotationsOf(rootOf(entity)), MappingAnnotations.INHERITANCE);
        final String strategy = MappingAnnotations.constant(inheritance, STRATEGY);

        if (strategy.isEmpty()) {

            return SINGLE_TABLE;
        }
        return strategy;
    }

    /**
     * Returns the table an entity's own fields map into.
     *
     * @param  entity an entity.
     * @return        the physical table name.
     */
    String tableOf(final ClassName entity) {

        if (hasEntityParent(entity) && SINGLE_TABLE.equals(strategyOf(entity))) {

            return tableOf(rootOf(entity));
        }
        final String declared = MappingAnnotations
            .string(MappingAnnotations.find(annotationsOf(entity), MappingAnnotations.TABLE), MappingAnnotations.NAME);

        if (declared.isEmpty()) {

            return PhysicalNames.physical(entity.simpleName());
        }
        return PhysicalNames.physical(declared);
    }

    /**
     * Returns the fields mapping into an entity's own table: its own, and
     * those it inherits from a mapped superclass — or, when every concrete
     * type has a complete table, from every ancestor — root first.
     *
     * @param  entity an entity.
     * @return        the fields, root first.
     */
    List<FieldSpec> fieldsOf(final ClassName entity) {

        final boolean completeTable = TABLE_PER_CLASS.equals(strategyOf(entity));
        final List<FieldSpec> fields = new ArrayList<>();
        final List<ClassName> contributors = new ArrayList<>();

        for (final ClassName ancestor: ancestorsOf(entity)) {

            if (!completeTable && isEntity(ancestor)) {

                break;
            }
            contributors.addFirst(ancestor);
        }
        contributors.add(entity);

        for (final ClassName contributor: contributors) {

            fields.addAll(persistentFieldsOf(contributor));
        }
        return fields;
    }

    /**
     * Returns the column of a key wrapper generated as raw source.
     *
     * @param  type the wrapper type.
     * @return      its column, or {@code null} when it is not a registered
     *              wrapper.
     */
    @Nullable
    KeyColumn keyWrapperOf(final TypeName type) {

        return keyWrappers.get(rawClass(type));
    }

    /**
     * Returns the fields of a type that map to columns: every instance field
     * not marked transient.
     *
     * @param  type the type.
     * @return      its persistent fields, in declaration order.
     */
    List<FieldSpec> persistentFieldsOf(final TypeName type) {

        final TypeSpec spec = specOf(type);

        if (spec == null) {

            return List.of();
        }
        return spec.fieldSpecs.stream()
            .filter(field -> !field.modifiers.contains(Modifier.STATIC)
                && !MappingAnnotations.has(field.annotations, MappingAnnotations.TRANSIENT))
            .toList();
    }

    /**
     * Returns the class-level annotations of a generated type.
     *
     * @param  type the type.
     * @return      its annotations, empty when it was not generated.
     */
    List<AnnotationSpec> annotationsOf(final TypeName type) {

        final TypeSpec spec = specOf(type);

        if (spec == null) {

            return List.of();
        }
        return spec.annotations;
    }

    // Nearest first, and only through generated entities and mapped superclasses: a hand-written
    // base class maps nothing unless the provider is told it is a mapped superclass.
    List<ClassName> ancestorsOf(final ClassName type) {

        final List<ClassName> ancestors = new ArrayList<>();
        final Set<ClassName> visited = new LinkedHashSet<>();
        TypeSpec spec = specOf(type);

        while (spec != null && visited.add(rawClass(spec.superclass))) {

            final ClassName parent = rawClass(spec.superclass);

            if (!isEntity(parent)
                && !MappingAnnotations.has(annotationsOf(parent), MappingAnnotations.MAPPED_SUPERCLASS)) {

                break;
            }
            ancestors.add(parent);
            spec = specOf(parent);
        }
        return ancestors;
    }

    /**
     * Returns the class a type names, without its type arguments.
     *
     * @param  type the type.
     * @return      its raw class, {@code Object} when it names none.
     */
    static ClassName rawClass(final TypeName type) {

        final TypeName plain = type.withoutAnnotations();

        if (plain instanceof final ParameterizedTypeName parameterized) {

            return parameterized.rawType;
        }

        if (plain instanceof final ClassName className) {

            return className;
        }
        return ClassName.OBJECT;
    }
}
