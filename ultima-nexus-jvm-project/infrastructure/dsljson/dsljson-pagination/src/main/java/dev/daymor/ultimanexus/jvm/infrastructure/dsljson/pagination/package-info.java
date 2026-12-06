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

/**
 * DSL-JSON writers for the framework's pagination record types.
 *
 * <p>
 * {@code OffsetPage<T>} and {@code CursorPage<T>} cannot be analysed by
 * DSL-JSON's runtime analyser because their generic content list erases
 * to {@code List<Object>} at runtime. This package contributes a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer}
 * that installs hand-written writers for both record types, plus their
 * page-request siblings, so DSL-JSON can emit the wire format without
 * its runtime analyser ever being invoked for those classes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.pagination;

import org.jspecify.annotations.NullMarked;
