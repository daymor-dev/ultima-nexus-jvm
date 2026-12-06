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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines a unique constraint on the generated entity table.
 *
 * {@snippet :
 * // Declaration
 * @Schema(uniqueConstraints = @UniqueConstraint(name = "uk_email", columns = {"email"}))
 * }
 *
 * @author Malcolm Rozé
 * @see    Schema#uniqueConstraints()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface UniqueConstraint {

    /**
     * The constraint name.
     *
     * @return the name, or empty for auto-derived
     */
    String name() default "";

    /**
     * The columns included in the constraint.
     *
     * @return the column names
     */
    String[] columns();
}
