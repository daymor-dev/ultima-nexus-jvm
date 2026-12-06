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
import org.springframework.util.unit.DataSize;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.infrastructure.file.audio.ffmpeg.FfmpegAudioRenditions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the ffmpeg audio renderer is registered with its defaults, binds
 * {@code ultima-nexus.file.audio.ffmpeg.*}, and backs off when the application declares its own renderer.
 *
 * <p>
 * Nothing here runs ffmpeg: registering the renderer starts no process, which is what lets an application boot on
 * a host without it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioRenditionAutoConfigTest {

    /** The documented default encoding timeout. */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(8);

    /** The documented default inspection timeout. */
    private static final Duration DEFAULT_PROBE_TIMEOUT = Duration.ofSeconds(30);

    /** The documented default longest input. */
    private static final Duration DEFAULT_MAX_DURATION = Duration.ofHours(3);

    /** The documented default rendition size bound. */
    private static final DataSize DEFAULT_MAX_OUTPUT = DataSize.ofMegabytes(128);

    /** The configured encoding timeout. */
    private static final Duration CONFIGURED_TIMEOUT = Duration.ofMinutes(15);

    /** The configured inspection timeout. */
    private static final Duration CONFIGURED_PROBE_TIMEOUT = Duration.ofSeconds(5);

    /** The configured longest input. */
    private static final Duration CONFIGURED_MAX_DURATION = Duration.ofHours(2);

    /** The configured ffmpeg. */
    private static final String EXECUTABLE = "/opt/ffmpeg/bin/ffmpeg";

    /** The configured size bound. */
    private static final DataSize MAX_OUTPUT = DataSize.ofMegabytes(96);

    /** The configured thread count. */
    private static final int THREADS = 2;

    /**
     * Runner with the ffmpeg audio-renderer auto-configuration, blind to the host's environment variables: a machine
     * that points {@code ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE} at its own ffmpeg must not change what the
     * defaults are.
     */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withInitializer(context -> context.getEnvironment()
            .getPropertySources()
            .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
        .withConfiguration(AutoConfigurations.of(FfmpegAudioRenditionAutoConfig.class));

    @Test
    void shouldRegisterTheFfmpegRendererWhenNoneIsDeclared() {

        runner.run(
            context -> assertThat(context.getBean(AudioRenditionPort.class)).isInstanceOf(FfmpegAudioRenditions.class));
    }

    @Test
    void shouldBoundTheRunsByDefault() {

        runner.run(
            context -> assertThat(context.getBean(FfmpegAudioProperties.class)).isEqualTo(new FfmpegAudioProperties(
                "ffmpeg", DEFAULT_TIMEOUT, DEFAULT_PROBE_TIMEOUT, DEFAULT_MAX_DURATION, DEFAULT_MAX_OUTPUT, 1)));
    }

    @Test
    void shouldBindEveryLimit() {

        runner
            .withPropertyValues("ultima-nexus.file.audio.ffmpeg.executable=" + EXECUTABLE,
                "ultima-nexus.file.audio.ffmpeg.timeout=15m", "ultima-nexus.file.audio.ffmpeg.probe-timeout=5s",
                "ultima-nexus.file.audio.ffmpeg.max-duration=2h", "ultima-nexus.file.audio.ffmpeg.max-output-size=96MB",
                "ultima-nexus.file.audio.ffmpeg.threads=" + THREADS)
            .run(context -> assertThat(context.getBean(FfmpegAudioProperties.class))
                .isEqualTo(new FfmpegAudioProperties(EXECUTABLE, CONFIGURED_TIMEOUT, CONFIGURED_PROBE_TIMEOUT,
                    CONFIGURED_MAX_DURATION, MAX_OUTPUT, THREADS)));
    }

    @Test
    void shouldRefuseLimitThatCouldNotRunAtStartup() {

        runner.withPropertyValues("ultima-nexus.file.audio.ffmpeg.threads=0")
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnRenderer() {

        runner.withUserConfiguration(CustomRendererConfig.class)
            .run(context -> assertThat(context).hasSingleBean(AudioRenditionPort.class).hasBean("customRenderer"));
    }

    /** An application declaring its own audio renderer. */
    @Configuration
    static class CustomRendererConfig {

        @Bean
        AudioRenditionPort customRenderer() {

            return new NoRenditions();
        }
    }

    /** A renderer that renders nothing, standing in for an application's own. */
    private static final class NoRenditions implements AudioRenditionPort {

        @Override
        public List<DerivedFile> render(final UploadedFile source, final AudioRenditionSpec spec) {

            return List.of();
        }
    }
}
