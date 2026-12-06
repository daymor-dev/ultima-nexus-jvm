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
import org.springframework.util.unit.DataSize;

/**
 * Configuration of the ffmpeg audio renderer, bound from {@code ultima-nexus.file.audio.ffmpeg.*}.
 *
 * <p>
 * The renderer encodes the renditions an {@code AudioRenditionDerivation} declares. Every value has a default, so
 * an application only sets what its host differs in: usually where ffmpeg is installed, and how long a track may
 * be.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.file.audio.ffmpeg.executable=/usr/local/bin/ffmpeg
 * ultima-nexus.file.audio.ffmpeg.timeout=15m
 * ultima-nexus.file.audio.ffmpeg.max-duration=2h
 * ultima-nexus.file.audio.ffmpeg.max-output-size=96MB
 * }
 *
 * @param  executable    the ffmpeg to run: a path, or a name looked up on the {@code PATH}. The {@code ffprobe}
 *                       installed beside it inspects the upload.
 * @param  timeout       the longest the encoding run may take before ffmpeg is killed and the conversion is retried.
 * @param  probeTimeout  the longest an inspection of the upload may take.
 * @param  maxDuration   the longest input that is encoded; a longer one is refused before any encoding.
 * @param  maxOutputSize the largest one rendition may be; a rendition is a file on disk, so this bounds disk use,
 *                       not heap.
 * @param  threads       the threads ffmpeg may use for one run.
 * @author               Malcolm Rozé
 * @see                  FfmpegAudioRenditionAutoConfig
 * @since                0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.file.audio.ffmpeg")
public record FfmpegAudioProperties(
    @DefaultValue("ffmpeg") String executable, @DefaultValue("8m") Duration timeout,
    @DefaultValue("30s") Duration probeTimeout, @DefaultValue("3h") Duration maxDuration,
    @DefaultValue("128MB") DataSize maxOutputSize, @DefaultValue("1") int threads) {

}
