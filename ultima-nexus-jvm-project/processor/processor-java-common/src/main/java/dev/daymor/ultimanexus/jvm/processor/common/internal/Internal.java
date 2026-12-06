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

package dev.daymor.ultimanexus.jvm.processor.common.internal;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type, constructor, or method as an internal framework
 * implementation detail that is not part of the supported API.
 *
 * <p>
 * Some helper classes inside the processor modules must be declared
 * {@code public} so that sibling packages in the same module can
 * call them, even though they are conceptually package-private
 * implementation helpers. {@code @Internal} documents that intent:
 * external callers (downstream framework modules, application code,
 * tests outside the owning module) must not depend on these symbols
 * directly. Internal symbols may change shape, contract, or
 * disappear in any future release without notice.
 * </p>
 *
 * <p>
 * This marker has source retention only — it produces no class-file
 * footprint and serves purely as documentation. The framework does
 * not run a compile-time check today; respect the contract by
 * review.
 * </p>
 *
 * {@snippet :
 * @Internal
 * public final class ServiceCacheWeave {
 *
 *     // package-public so sibling packages in processor-java-spring
 *     // can call from ServiceClassGenerator; not part of the public
 *     // API surface and may change in any release.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Documented
@Retention(RetentionPolicy.SOURCE)
@Target({
    ElementType.TYPE, ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.PACKAGE
})
public @interface Internal {

    // no-op marker
}
