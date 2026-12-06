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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Reads an entity's field values into the neutral map a revision
 * records.
 *
 * <p>
 * A trail must survive the entity type it describes — a revision recorded
 * today is read back after the class has gained fields, or after the
 * application that wrote it is gone — so the recorded state is a plain
 * map of field name to value rather than a serialized instance of the
 * entity class.
 * </p>
 *
 * <p>
 * Both shapes the framework's generated stack produces are supported: a
 * record's components are read in declaration order, and a bean's
 * readable properties in the order the introspector reports, with the
 * synthetic {@code class} property dropped. Order is preserved so a
 * rendered revision lists fields the way the entity declares them.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> state = EntityStateExtractor.extract(order);
 *
 * Map<String, Object> changed = EntityStateExtractor.diff(previousState, state);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityStateExtractor {

    /** The synthetic bean property every object exposes, never part of an entity's state. */
    private static final String CLASS_PROPERTY = "class";

    private EntityStateExtractor() {

        // Not instantiable
    }

    /**
     * Reads the entity's field values in declaration order.
     *
     * @param  entity the committed entity snapshot, never {@code null}.
     * @return        the field values, never {@code null}.
     */
    public static Map<String, @Nullable Object> extract(final Object entity) {

        Objects.requireNonNull(entity, "entity");

        if (entity.getClass().isRecord()) {

            return extractRecord(entity);
        }
        return extractBean(entity);
    }

    /**
     * Returns only the entries whose value differs between the two
     * states — what a revision records under the diff strategy.
     *
     * <p>
     * A field present in {@code current} but absent from
     * {@code previous} counts as changed, which is what makes the
     * creating revision record the entity in full.
     * </p>
     *
     * @param  previous the state before the change, never {@code null}.
     * @param  current  the state after the change, never {@code null}.
     * @return          the changed field values, never {@code null}.
     */
    public static Map<String, @Nullable Object> diff(
        final Map<String, @Nullable Object> previous, final Map<String, @Nullable Object> current) {

        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
        final Map<String, @Nullable Object> changed = new LinkedHashMap<>();

        for (final Map.Entry<String, @Nullable Object> entry: current.entrySet()) {

            if (!previous.containsKey(entry.getKey())
                || !Objects.equals(previous.get(entry.getKey()), entry.getValue())) {

                changed.put(entry.getKey(), entry.getValue());
            }
        }
        return changed;
    }

    private static Map<String, @Nullable Object> extractRecord(final Object entity) {

        final Map<String, @Nullable Object> state = new LinkedHashMap<>();

        for (final RecordComponent component: entity.getClass().getRecordComponents()) {

            state.put(component.getName(), read(component.getAccessor(), entity));
        }
        return state;
    }

    private static Map<String, @Nullable Object> extractBean(final Object entity) {

        final Map<String, @Nullable Object> state = new LinkedHashMap<>();

        try {

            final BeanInfo info = Introspector.getBeanInfo(entity.getClass());

            for (final PropertyDescriptor property: info.getPropertyDescriptors()) {

                final Method reader = property.getReadMethod();

                if (reader != null && !CLASS_PROPERTY.equals(property.getName())) {

                    state.put(property.getName(), read(reader, entity));
                }
            }
        } catch (final IntrospectionException failure) {

            throw new IllegalStateException(
                "Failed to read the state of " + entity.getClass().getName() + " for its audit trail", failure);
        }
        return state;
    }

    @Nullable
    private static Object read(final Method accessor, final Object entity) {

        try {

            return accessor.invoke(entity);
        } catch (final ReflectiveOperationException failure) {

            throw new IllegalStateException(
                "Failed to read " + entity.getClass().getName() + "." + accessor.getName() + "() for its audit trail",
                failure);
        }
    }
}
