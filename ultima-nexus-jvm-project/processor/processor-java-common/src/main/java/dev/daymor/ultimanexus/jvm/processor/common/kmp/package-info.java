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
 * The emission channel for generated Kotlin Multiplatform sources.
 *
 * <p>
 * Every other generator writes through the annotation-processing filer,
 * because its output is compiled by the same compilation that produced it.
 * Multiplatform sources are not: they are compiled by a different toolchain
 * for Android, iOS and desktop targets, so they belong to a separate
 * module's source tree. This package carries that destination
 * ({@link dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput}), the
 * sink it writes through
 * ({@link dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutputWriter}),
 * and the mapping from the framework's generated Java types to their Kotlin
 * equivalents
 * ({@link dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import org.jspecify.annotations.NullMarked;
