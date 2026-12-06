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

import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg.FfmpegImageRenditions;
import dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg.FfmpegOptions;

/**
 * Spring Boot auto-configuration registering the ffmpeg image renderer.
 *
 * <p>
 * Active when the {@code file-image-ffmpeg} module is on the classpath — the
 * {@code starter-spring-file-image-ffmpeg} starter puts it there — and the application declares no
 * {@link ImageRenditionPort} of its own, so a renderer over another tool takes over by being declared. The
 * same renderer serves the servlet and the reactive stack: rendering is blocking work the generated code
 * already runs off the event loop. Nothing is started at boot, so an application whose host lacks ffmpeg
 * starts and fails only on the first image upload, naming the executable it looked for.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * ultima-nexus.file.image.ffmpeg.executable=/opt/ffmpeg/bin/ffmpeg
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegImageProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(FfmpegImageRenditions.class)
@EnableConfigurationProperties(FfmpegImageProperties.class)
public class FfmpegImageRenditionAutoConfig {

    /**
     * Registers the ffmpeg renderer as the application's image renderer.
     *
     * @param  properties the bound {@code ultima-nexus.file.image.ffmpeg.*} properties.
     * @return            the image renderer.
     */
    @Bean
    @ConditionalOnMissingBean(ImageRenditionPort.class)
    public ImageRenditionPort ultimaNexusImageRenditions(final FfmpegImageProperties properties) {

        return new FfmpegImageRenditions(
            new FfmpegOptions(properties.executable(), properties.timeout(), properties.maxPixels()));
    }
}
