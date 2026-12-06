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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the ffmpeg image renderer, bound from {@code ultima-nexus.file.image.ffmpeg.*}.
 *
 * <p>
 * The renderer draws the renditions an {@code @ImageRenditions} attachment declares. Every value has a
 * default, so an application only sets what its host differs in — usually where ffmpeg is installed.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.file.image.ffmpeg.executable=/usr/local/bin/ffmpeg
 * ultima-nexus.file.image.ffmpeg.timeout=45s
 * ultima-nexus.file.image.ffmpeg.max-pixels=50000000
 * }
 *
 * @param  executable the ffmpeg to run: a path, or a name looked up on the {@code PATH}; ffmpeg 8 or later
 *                    reads HEIC and AVIF uploads. The {@code ffprobe} installed beside it reads a tiled image's
 *                    declared size first.
 * @param  timeout    the longest one rendering may take before ffmpeg is killed and the upload refused.
 * @param  maxPixels  the most pixels one uploaded image may decode to; a larger one is refused before it is
 *                    decoded.
 * @author            Malcolm Rozé
 * @see               FfmpegImageRenditionAutoConfig
 * @since             0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.file.image.ffmpeg")
public record FfmpegImageProperties(
    @DefaultValue("ffmpeg") String executable, @DefaultValue("30s") Duration timeout,
    @DefaultValue("100000000") long maxPixels) {

}
