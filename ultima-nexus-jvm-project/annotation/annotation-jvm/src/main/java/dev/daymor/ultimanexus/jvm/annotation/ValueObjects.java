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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Container annotation for repeatable {@link ValueObject}
 * annotations on a type.
 *
 * <p>
 * This annotation is automatically applied by the compiler when
 * multiple {@link ValueObject} annotations are placed on the
 * same type. It should not be used directly.
 * </p>
 *
 * {@snippet :
 * // Compiler translates this:
 * @ValueObject(className = "Address")
 * @ValueObject(className = "ContactInfo")
 * public record Company(...) {}
 *
 * // Into this:
 * @ValueObjects({
 *     @ValueObject(className = "Address"),
 *     @ValueObject(className = "ContactInfo")
 * })
 * public record Company(...) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ValueObject
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ValueObjects {

    /**
     * The repeated {@link ValueObject} annotations.
     *
     * @return the value object configurations
     */
    ValueObject[] value();
}
