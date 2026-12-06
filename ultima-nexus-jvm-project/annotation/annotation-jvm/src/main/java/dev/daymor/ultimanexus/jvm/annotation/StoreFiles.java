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
 * Container for repeated {@link StoreFile} declarations.
 *
 * <p>
 * Required by the language: {@code @Repeatable} needs a container whose single
 * {@code value} is an array of the repeated type. It is never written by hand —
 * declaring {@code @StoreFile} twice produces this, and reading either form is the
 * processor's job rather than the author's.
 * </p>
 *
 * {@snippet :
 * @StoreFile(name = "audio", contentTypes = "audio/*")
 * @StoreFile(name = "artwork", contentTypes = "image/*")
 * public record Track(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFile
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface StoreFiles {

    /**
     * The repeated attachment declarations.
     *
     * @return the declarations
     */
    StoreFile[] value();
}
