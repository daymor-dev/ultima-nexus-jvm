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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.PlainPojoEntityEmitter;

/**
 * Chooses the constructors a generated R2DBC entity exposes, which differ
 * by who has to be able to call them.
 *
 * <p>
 * Three consumers pull in different directions. The nested builder needs
 * one covering every field, associations included. A serializer that
 * resolves converters at compile time reads the entity from the same
 * package and binds through whichever constructor it can see — so it must
 * see that same wide one, or it silently drops the references off an
 * incoming body. Spring Data reflects, so it can be handed a private
 * constructor over the mapped columns alone — scalars and foreign keys —
 * which it must be: a transient property cannot be a persistence-constructor
 * argument.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcEntityConstructors constructors = new R2dbcEntityConstructors(hasSerializerMarker, holdsAssociation);
 *
 * builder.addMethod(constructors.noArg());
 * builder.addMethod(constructors.allArgs(idType, stored));
 * }
 *
 * @author Malcolm Rozé
 * @see    PlainPojoEntityEmitter
 * @since  0.9.0
 */
final class R2dbcEntityConstructors {

    /** Whether a compile-time serializer binds this entity directly. */
    private final boolean serialized;

    /** Whether the entity holds an association, which is never a column. */
    private final boolean holdsAssociation;

    /**
     * Creates the constructor chooser for one entity.
     *
     * @param serializedEntity whether a compile-time serializer binds the
     *                         entity directly.
     * @param withAssociation  whether the entity holds an association.
     */
    R2dbcEntityConstructors(final boolean serializedEntity, final boolean withAssociation) {

        this.serialized = serializedEntity;
        this.holdsAssociation = withAssociation;
    }

    /**
     * Returns the no-argument constructor, hidden when a serializer would
     * otherwise choose it.
     *
     * @return the no-argument constructor.
     */
    MethodSpec noArg() {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder();

        // A compile-time serializer picks the "no-arg constructor plus setters" strategy the moment
        // it can see a no-arg constructor, and this entity exposes no setters. Hiding it leaves the
        // all-args constructor as the only way in — the one that actually populates the instance.
        if (serialized) {

            constructor.addModifiers(Modifier.PRIVATE);
        }
        return constructor.build();
    }

    /**
     * Returns the constructor spanning every stored field.
     *
     * @param  idType the boxed id type.
     * @param  stored every property the entity holds a field for.
     * @return        the wide constructor.
     */
    MethodSpec allArgs(final TypeName idType, final List<PropertyDescriptor> stored) {

        if (!serialized) {

            return PlainPojoEntityEmitter.allArgsConstructor(idType, stored);
        }

        if (holdsAssociation) {

            return PlainPojoEntityEmitter.allArgsConstructor(idType, stored,
                PlainPojoEntityEmitter.ConstructorAccess.SAME_PACKAGE);
        }
        return mapped(idType, stored, PlainPojoEntityEmitter.ConstructorAccess.SAME_PACKAGE);
    }

    /**
     * Returns the constructor Spring Data materialises a row through, or
     * {@code null} when the wide one already serves.
     *
     * @param  idType  the boxed id type.
     * @param  columns the properties that map to columns.
     * @return         the mapped constructor, or {@code null}.
     */
    @Nullable
    MethodSpec persistence(final TypeName idType, final List<PropertyDescriptor> columns) {

        if (!serialized || !holdsAssociation) {

            return null;
        }
        return mapped(idType, columns, PlainPojoEntityEmitter.ConstructorAccess.CLOSED);
    }

    private static MethodSpec mapped(
        final TypeName idType, final List<PropertyDescriptor> properties,
        final PlainPojoEntityEmitter.ConstructorAccess access) {

        return PlainPojoEntityEmitter.allArgsConstructor(idType, properties, access)
            .toBuilder()
            .addAnnotation(R2dbcClassNames.PERSISTENCE_CREATOR)
            .build();
    }
}
