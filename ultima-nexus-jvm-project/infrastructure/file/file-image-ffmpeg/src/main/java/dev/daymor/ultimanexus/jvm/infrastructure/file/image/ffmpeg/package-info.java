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
 * An image renderer running ffmpeg as a separate process.
 *
 * <p>
 * Provides {@link dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg.FfmpegImageRenditions}, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort} that renders the
 * renditions an {@code @ImageRenditions} attachment declares, configured by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg.FfmpegOptions}. An image decoder is
 * the part of a server most exposed to hostile input, so ffmpeg runs as its own process — a decoder that
 * crashes or is tricked takes down one conversion, not the server — with its arguments passed as a list,
 * never through a shell, its standard input closed, both output streams collected in files, and a hard
 * timeout after which it is killed. Its inputs are fenced: only local files, only image demuxers, and a
 * bound on the pixels one image may decode to.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg;

import org.jspecify.annotations.NullMarked;
