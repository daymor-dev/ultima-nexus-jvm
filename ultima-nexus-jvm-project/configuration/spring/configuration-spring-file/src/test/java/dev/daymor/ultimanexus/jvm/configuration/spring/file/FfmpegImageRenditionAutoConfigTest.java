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
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.StandardEnvironment;

import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg.FfmpegImageRenditions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the ffmpeg image renderer is registered with its defaults, binds
 * {@code ultima-nexus.file.image.ffmpeg.*}, and backs off when the application declares its own renderer.
 *
 * <p>
 * Nothing here runs ffmpeg: registering the renderer starts no process, which is what lets an application
 * boot on a host without it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegImageRenditionAutoConfigTest {

    /** The configured timeout. */
    private static final Duration TIMEOUT = Duration.ofSeconds(45);

    /** The documented default timeout. */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    /** The documented default pixel bound, one hundred megapixels. */
    private static final long DEFAULT_MAX_PIXELS = 100_000_000L;

    /** The configured ffmpeg. */
    private static final String EXECUTABLE = "/opt/ffmpeg/bin/ffmpeg";

    /** The configured pixel bound. */
    private static final long MAX_PIXELS = 50_000_000L;

    /**
     * Runner with the ffmpeg image-renderer auto-configuration, blind to the
     * host's environment variables: a machine that points
     * {@code ULTIMA_NEXUS_FILE_IMAGE_FFMPEG_EXECUTABLE} at its own ffmpeg must not
     * change what the defaults are.
     */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withInitializer(context -> context.getEnvironment()
            .getPropertySources()
            .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
        .withConfiguration(AutoConfigurations.of(FfmpegImageRenditionAutoConfig.class));

    @Test
    void shouldRegisterTheFfmpegRendererWhenNoneIsDeclared() {

        runner.run(
            context -> assertThat(context.getBean(ImageRenditionPort.class)).isInstanceOf(FfmpegImageRenditions.class));
    }

    @Test
    void shouldRunTheFfmpegOnThePathWithinThirtySecondsByDefault() {

        runner.run(context -> assertThat(context.getBean(FfmpegImageProperties.class))
            .isEqualTo(new FfmpegImageProperties("ffmpeg", DEFAULT_TIMEOUT, DEFAULT_MAX_PIXELS)));
    }

    @Test
    void shouldBindTheExecutableTimeoutAndPixelBound() {

        runner
            .withPropertyValues("ultima-nexus.file.image.ffmpeg.executable=" + EXECUTABLE,
                "ultima-nexus.file.image.ffmpeg.timeout=45s", "ultima-nexus.file.image.ffmpeg.max-pixels=" + MAX_PIXELS)
            .run(context -> assertThat(context.getBean(FfmpegImageProperties.class))
                .isEqualTo(new FfmpegImageProperties(EXECUTABLE, TIMEOUT, MAX_PIXELS)));
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnRenderer() {

        runner.withUserConfiguration(CustomRendererConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ImageRenditionPort.class).hasBean("customRenderer"));
    }

    /** An application declaring its own image renderer. */
    @Configuration
    static class CustomRendererConfig {

        @Bean
        ImageRenditionPort customRenderer() {

            return new NoRenditions();
        }
    }

    /** A renderer that renders nothing, standing in for an application's own. */
    private static final class NoRenditions implements ImageRenditionPort {

        @Override
        public List<DerivedFile> render(final UploadedFile source, final ImageRenditionSpec spec) {

            return List.of();
        }
    }
}
