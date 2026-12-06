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
 * Image test support with no framework dependency.
 *
 * <p>
 * {@link ImageDimensions} reads the width and height an encoded PNG, JPEG, WebP or AVIF image declares,
 * so a test of image renditions asserts the size each variant names without decoding a format the JDK
 * cannot read, and {@link FfmpegPrecondition} fails such a test by naming the ffmpeg it looked for when
 * the host cannot run it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.file.image;

import org.jspecify.annotations.NullMarked;
