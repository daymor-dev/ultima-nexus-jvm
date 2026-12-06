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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.audio.ffmpeg.FfmpegAudioOptions;
import dev.daymor.ultimanexus.jvm.infrastructure.file.audio.ffmpeg.FfmpegAudioRenditions;

/**
 * Spring Boot auto-configuration registering the ffmpeg audio renderer.
 *
 * <p>
 * Active when the {@code file-audio-ffmpeg} module is on the classpath — the {@code starter-spring-file-audio-ffmpeg}
 * starter puts it there — and the application declares no {@link AudioRenditionPort} of its own, so a renderer over
 * another tool takes over by being declared. The same renderer serves the servlet and the reactive stack:
 * encoding is blocking work the generated code already runs off the event loop. Nothing is started at boot, so an
 * application whose host lacks ffmpeg starts and fails only on the first conversion, naming the executable it
 * looked for.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * ultima-nexus.file.audio.ffmpeg.executable=/opt/ffmpeg/bin/ffmpeg
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegAudioProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(FfmpegAudioRenditions.class)
@EnableConfigurationProperties(FfmpegAudioProperties.class)
public class FfmpegAudioRenditionAutoConfig {

    /**
     * Registers the ffmpeg renderer as the application's audio renderer.
     *
     * @param  properties the bound {@code ultima-nexus.file.audio.ffmpeg.*} properties.
     * @return            the audio renderer.
     */
    @Bean
    @ConditionalOnMissingBean(AudioRenditionPort.class)
    public AudioRenditionPort ultimaNexusAudioRenditions(final FfmpegAudioProperties properties) {

        return new FfmpegAudioRenditions(
            new FfmpegAudioOptions(properties.executable(), properties.timeout(), properties.probeTimeout(),
                properties.maxDuration(), properties.maxOutputSize().toBytes(), properties.threads()));
    }
}
