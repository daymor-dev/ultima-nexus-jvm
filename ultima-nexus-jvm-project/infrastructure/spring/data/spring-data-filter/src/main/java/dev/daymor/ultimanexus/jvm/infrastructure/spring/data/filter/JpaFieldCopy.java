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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;

import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.SingularAttribute;

import org.springframework.util.ReflectionUtils;

/**
 * Copies the named properties of one entity onto another, after checking that
 * every name is one a field write may touch.
 *
 * <p>
 * The persistent attributes come from the JPA metamodel, so a name is judged by
 * what the persistence provider maps, not by what the class happens to declare.
 * An attribute is refused when it is unknown, when it is the identifier or the
 * version (the provider advances the version itself), or when it is not a plain
 * value: an association or a collection is changed through a replacement, which
 * resolves its references, never by copying a reference across persistence
 * contexts. Field access is used for an attribute the provider reads from a
 * field, and the setter for one it reads from a getter, so no setter is needed
 * on an entity that does not declare one.
 * </p>
 *
 * {@snippet :
 *
 * UnaryOperator<TokenEntity> copy
 *     = JpaFieldCopy.onto(entityManager, TokenEntity.class, replacement, Set.of("revokedAt"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JpaConditionalWriter
 * @since  0.9.0
 */
final class JpaFieldCopy {

    /** The prefix of a bean setter. */
    private static final String SETTER_PREFIX = "set";

    private JpaFieldCopy() {

        // Not instantiable
    }

    /**
     * Returns the write that copies the named attributes of {@code source} onto the locked, managed row.
     *
     * @param  <E>                      the entity type.
     * @param  entityManager            the entity manager whose metamodel decides what an attribute is.
     * @param  entityClass              the entity class.
     * @param  source                   carries the new values.
     * @param  fields                   the names of the attributes to copy; never empty.
     * @return                          the write, returning the managed row it changed.
     * @throws IllegalArgumentException when {@code fields} is empty or names an attribute that cannot be copied.
     */
    static <E> UnaryOperator<E> onto(
        final EntityManager entityManager, final Class<E> entityClass, final E source, final Set<String> fields) {

        final Set<Attribute<? super E, ?>> selection = selection(entityManager, entityClass, fields);

        return managed -> {

            for (final Attribute<? super E, ?> attribute: selection) {

                copy(attribute, source, managed);
            }
            return managed;
        };
    }

    private static <E> Set<Attribute<? super E, ?>> selection(
        final EntityManager entityManager, final Class<E> entityClass, final Set<String> fields) {

        if (fields.isEmpty()) {

            throw new IllegalArgumentException("A write by field name needs at least one field");
        }
        final Set<Attribute<? super E, ?>> selection = new LinkedHashSet<>();

        for (final String name: fields) {

            // The metamodel throws IllegalArgumentException itself for a name it does not map.
            final Attribute<? super E, ?> attribute
                = entityManager.getMetamodel().entity(entityClass).getAttribute(name);

            if (!isPlainValue(attribute)) {

                throw new IllegalArgumentException("'"
                    + name
                    + "' of "
                    + entityClass.getSimpleName()
                    + " cannot be written by field name: it is the identifier, the version, an association or a"
                    + " collection");
            }
            selection.add(attribute);
        }
        return selection;
    }

    private static boolean isPlainValue(final Attribute<?, ?> attribute) {

        if (attribute.isCollection() || attribute.isAssociation()) {

            return false;
        }
        return !(attribute instanceof SingularAttribute<?, ?> singular && (singular.isId() || singular.isVersion()));
    }

    private static <E> void copy(final Attribute<? super E, ?> attribute, final E source, final E target) {

        final Member member = attribute.getJavaMember();

        if (member instanceof Field field) {

            ReflectionUtils.makeAccessible(field);
            ReflectionUtils.setField(field, target, ReflectionUtils.getField(field, source));
            return;
        }
        final Method getter = (Method) member;
        final String setterName = SETTER_PREFIX
            + attribute.getName().substring(0, 1).toUpperCase(Locale.ROOT)
            + attribute.getName().substring(1);
        final Method setter = ReflectionUtils.findMethod(target.getClass(), setterName, getter.getReturnType());

        if (setter == null) {

            throw new IllegalArgumentException(
                "'" + attribute.getName() + "' is read through " + getter.getName() + " but has no " + setterName);
        }
        ReflectionUtils.makeAccessible(getter);
        ReflectionUtils.makeAccessible(setter);
        ReflectionUtils.invokeMethod(setter, target, ReflectionUtils.invokeMethod(getter, source));
    }
}
