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

package dev.daymor.ultimanexus.jvm.processor.common.testing;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput;

/**
 * The {@link SourceOutput} a {@link FakeSourceEnvironment} hands out: every
 * write lands in the environment's {@link FakeSourceOutput} instead of on disk.
 *
 * {@snippet :
 *
 * environment.output().write(javaFile, type);
 *
 * assertThat(environment.recorded().written()).containsExactly(javaFile);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FakeSourceWrites implements SourceOutput {

    /** Where the writes are recorded. */
    private final FakeSourceOutput recorded;

    /**
     * Records writes into the given output.
     *
     * @param recorded where the writes are recorded
     */
    FakeSourceWrites(final FakeSourceOutput recorded) {

        this.recorded = recorded;
    }

    @Override
    public void write(final JavaFile javaFile, final SourceElement origin) {

        recorded.recordFile(javaFile);
    }

    @Override
    public void writeSource(final String qualifiedName, final String source, final SourceElement origin) {

        // Raw sources are accepted and dropped: no test asserts on their content
    }

    @Override
    public void writeResource(final String path, final String content, final SourceElement origin) {

        recorded.recordResource(path, content);
    }

    @Override
    public boolean writeResourceOnce(final String path, final String content, final SourceElement origin) {

        return recorded.recordResourceIfAbsent(path, content);
    }

    @Override
    public void writeAggregateResource(final String path, final String content) {

        recorded.recordResource(path, content);
    }

    // A second write to the same path is what the real filer refuses, so the fake reports it the same way.
    @Override
    public void writeRequiredAggregateResource(final String path, final String content) {

        if (!recorded.recordResourceIfAbsent(path, content)) {

            recorded.recordError("Failed to generate: " + path);
        }
    }
}
