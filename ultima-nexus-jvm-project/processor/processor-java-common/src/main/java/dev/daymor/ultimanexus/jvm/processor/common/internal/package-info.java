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
 * Markers and utilities documenting framework-internal contracts
 * across the processor modules.
 *
 * <p>
 * Symbols in this package are themselves part of the framework's
 * public surface (they are used by every other processor module),
 * but they are tools to designate OTHER symbols as
 * implementation-private. See
 * {@link dev.daymor.ultimanexus.jvm.processor.common.internal.Internal}
 * for the rule.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.internal;

import org.jspecify.annotations.NullMarked;
