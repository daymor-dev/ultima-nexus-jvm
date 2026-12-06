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

package dev.daymor.ultimanexus.jvm.processor.common.element;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Converts between getter method names and field names.
 *
 * <p>
 * This utility handles the standard JavaBeans naming convention:
 * {@code get}-prefixed getters for regular types and
 * {@code is}-prefixed getters for primitive {@code boolean} types.
 * </p>
 *
 * {@snippet :
 *
 * String fieldName = GetterNames.toFieldName("getName");
 * // fieldName == "name"
 *
 * String getter = GetterNames.toGetterName("name", TypeName.get(String.class));
 * // getter == "getName"
 *
 * String boolGetter = GetterNames.toGetterName("active", TypeName.BOOLEAN);
 * // boolGetter == "isActive"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GetterNames {

    /**
     * The prefix length for "get" in getter method names.
     */
    private static final int GET_PREFIX_LENGTH = 3;

    /**
     * The prefix length for "is" in boolean getter method names.
     */
    private static final int IS_PREFIX_LENGTH = 2;

    /**
     * The start index of the property name after "get".
     */
    private static final int GET_PROPERTY_START = 4;

    private GetterNames() {}

    /**
     * Converts a getter method name to a field name.
     *
     * <p>
     * Supports both {@code get} and {@code is} prefixes. Returns
     * {@code null} if the method name does not match a valid getter
     * pattern.
     * </p>
     *
     * {@snippet :
     *
     * String name = GetterNames.toFieldName("getName");
     * // name == "name"
     *
     * String active = GetterNames.toFieldName("isActive");
     * // active == "active"
     *
     * String invalid = GetterNames.toFieldName("process");
     * // invalid == null
     * }
     *
     * @param  methodName the getter method name
     * @return            the field name, or {@code null} if not a
     *                    valid getter
     */
    @Nullable
    public static String toFieldName(final String methodName) {

        if (methodName.startsWith("get")
            && methodName.length() > GET_PREFIX_LENGTH
            && Character.isUpperCase(methodName.charAt(GET_PREFIX_LENGTH))) {

            return Character.toLowerCase(methodName.charAt(GET_PREFIX_LENGTH))
                + methodName.substring(GET_PROPERTY_START);
        }

        if (methodName.startsWith("is")
            && methodName.length() > IS_PREFIX_LENGTH
            && Character.isUpperCase(methodName.charAt(IS_PREFIX_LENGTH))) {

            return Character.toLowerCase(methodName.charAt(IS_PREFIX_LENGTH)) + methodName.substring(GET_PREFIX_LENGTH);
        }
        return null;
    }

    /**
     * Converts a field name and type to a getter method name.
     *
     * <p>
     * Uses the {@code is} prefix for primitive {@code boolean}
     * types and the {@code get} prefix for all other types,
     * following standard JavaBeans conventions.
     * </p>
     *
     * {@snippet :
     *
     * TypeName stringType = TypeName.get(String.class);
     *
     * String getter = GetterNames.toGetterName("name", stringType);
     * // getter == "getName"
     *
     * String boolGetter = GetterNames.toGetterName("active", TypeName.BOOLEAN);
     * // boolGetter == "isActive"
     * }
     *
     * @param  fieldName the field name
     * @param  type      the field type
     * @return           the getter method name
     */
    public static String toGetterName(final String fieldName, final TypeName type) {

        final String capitalized = Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);

        if (type.equals(TypeName.BOOLEAN)) {

            return "is" + capitalized;
        }
        return "get" + capitalized;
    }

    /**
     * Converts a field name and type to the read-accessor method
     * name to invoke on an instance of the bearing type, branching
     * on whether that type is a Java record.
     *
     * <p>
     * Bean-style classes (Lombok {@code @Getter}, JPA entities,
     * framework-generated {@code *Model} adapters) expose
     * {@code getXxx()} for reference types and {@code isXxx()} for
     * primitive {@code boolean}. Records expose the bare component
     * accessor ({@code xxx()}) regardless of type. This helper picks
     * the right form so generated code reading from the target can
     * compile against either shape.
     * </p>
     *
     * {@snippet :
     *
     * TypeName stringType = TypeName.get(String.class);
     *
     * String classAcc = GetterNames.toAccessorName("name", stringType, OwnerShape.BEAN);
     * // classAcc == "getName"
     *
     * String recordAcc = GetterNames.toAccessorName("name", stringType, OwnerShape.RECORD);
     * // recordAcc == "name"
     * }
     *
     * @param  fieldName  the field / component name
     * @param  type       the field / component type
     * @param  ownerShape whether the bearing type is a record or a
     *                    bean-style class
     * @return            the accessor method name
     */
    public static String toAccessorName(final String fieldName, final TypeName type, final OwnerShape ownerShape) {

        if (ownerShape == OwnerShape.RECORD) {

            return fieldName;
        }
        return toGetterName(fieldName, type);
    }

    /**
     * Distinguishes a record-shaped owner (component accessors
     * {@code x()}) from a bean-shaped owner (getters {@code getX()})
     * for {@link #toAccessorName}.
     */
    public enum OwnerShape {

        /** A Java record — read via the bare component accessor. */
        RECORD,

        /** A bean-style class — read via {@code getX()} / {@code isX()}. */
        BEAN
    }

    /**
     * Converts a field name to a setter method name.
     *
     * <p>
     * Setters always use the {@code set} prefix regardless of the
     * field type — unlike getters, JavaBeans does not vary the
     * setter prefix for {@code boolean} properties.
     * </p>
     *
     * {@snippet :
     *
     * String setter = GetterNames.toSetterName("active");
     * // setter == "setActive"
     * }
     *
     * @param  fieldName the field name
     * @return           the setter method name
     */
    public static String toSetterName(final String fieldName) {

        return "set" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
    }
}
