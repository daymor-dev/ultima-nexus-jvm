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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/**
 * JPA entity listener that populates the server-owned
 * {@code computedTotal} field of the generated {@code BlogPostEntity}
 * before every insert and update.
 *
 * <p>
 * The field is a read-only DTO member (see
 * {@link dev.daymor.ultimanexus.jvm.annotation.DtoField#readOnly()}),
 * so it never arrives from the client; this listener derives it from
 * the post's title and body lengths. Because the listener is wired
 * against the framework-generated entity type it cannot reference at
 * compile time, it reads and writes the entity's fields reflectively
 * — the same {@code Object}-typed hook style as the showcase
 * {@link NormalizingListener}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Reflective field access is intentional: the listener fires on the framework-generated entity,
// whose type it cannot import, so it reads/writes the private fields by name via reflection.
@SuppressWarnings("PMD.AvoidAccessibilityAlteration")
public class BlogPostTotalListener {

    /** Name of the title field on the generated entity. */
    private static final String TITLE_FIELD = "title";

    /** Name of the body field on the generated entity. */
    private static final String BODY_FIELD = "body";

    /** Name of the computed-total field on the generated entity. */
    private static final String TOTAL_FIELD = "computedTotal";

    /** Fragment joining a field name to its owning type in reflection-failure diagnostics. */
    private static final String ON_TYPE = " on ";

    /**
     * Recomputes {@code computedTotal} before the {@code INSERT}.
     *
     * @param entity the entity being persisted.
     */
    @PrePersist
    public void beforeInsert(final Object entity) {

        recompute(entity);
    }

    /**
     * Recomputes {@code computedTotal} before the {@code UPDATE}.
     *
     * @param entity the entity being updated.
     */
    @PreUpdate
    public void beforeUpdate(final Object entity) {

        recompute(entity);
    }

    private void recompute(final Object entity) {

        final int total = lengthOf(entity, TITLE_FIELD) + lengthOf(entity, BODY_FIELD);
        writeField(entity, TOTAL_FIELD, BigDecimal.valueOf(total));
    }

    private static int lengthOf(final Object entity, final String name) {

        final Object value = readField(entity, name);

        if (value == null) {

            return 0;
        }
        return value.toString().length();
    }

    private static Object readField(final Object entity, final String name) {

        try {

            final Field field = entity.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(entity);
        } catch (final ReflectiveOperationException exception) {

            throw new IllegalStateException("Cannot read field " + name + ON_TYPE + entity.getClass(), exception);
        }
    }

    private static void writeField(final Object entity, final String name, final Object value) {

        try {

            final Field field = entity.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(entity, value);
        } catch (final ReflectiveOperationException exception) {

            throw new IllegalStateException("Cannot write field " + name + ON_TYPE + entity.getClass(), exception);
        }
    }
}
