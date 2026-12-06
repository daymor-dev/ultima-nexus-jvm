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
 * Safe {@code toString} rendering utility.
 *
 * <p>
 * Provides {@link dev.daymor.ultimanexus.jvm.application.tostring.SafeToStringWriter},
 * a fluent builder that produces the familiar
 * {@code ClassName(field=value, ...)} shape while honouring
 * {@link dev.daymor.ultimanexus.jvm.annotation.Masked} via the
 * shared {@link dev.daymor.ultimanexus.jvm.annotation.MaskApplier},
 * summarising collections instead of dumping their contents, and
 * rendering relationship references by id only to avoid cycles.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.tostring;

import org.jspecify.annotations.NullMarked;
