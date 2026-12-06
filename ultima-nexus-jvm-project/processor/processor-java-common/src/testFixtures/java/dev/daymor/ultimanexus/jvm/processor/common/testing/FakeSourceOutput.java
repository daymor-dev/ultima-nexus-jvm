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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.JavaFile;

/**
 * What a {@link FakeSourceEnvironment} was asked to report and write.
 *
 * <p>
 * Keeping the recorded output apart from the environment lets a test assert on
 * the diagnostics and files a processor produced without the environment's
 * own contract getting in the way.
 * </p>
 *
 * {@snippet :
 *
 * FakeSourceEnvironment environment = new FakeSourceEnvironment();
 *
 * assertThat(environment.recorded().errors()).isEmpty();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceOutput {

    /** The reported error messages, in order. */
    private final List<String> reportedErrors = new ArrayList<>();

    /** The reported note messages, in order. */
    private final List<String> reportedNotes = new ArrayList<>();

    /** The files the caller asked to write. */
    private final List<JavaFile> writtenFiles = new ArrayList<>();

    /** The resources the caller asked to write, keyed by path. */
    private final Map<String, String> writtenResourceContents = new LinkedHashMap<>();

    FakeSourceOutput() {

        // Instantiated by FakeSourceEnvironment, the only writer of this output
    }

    /**
     * Returns the reported errors.
     *
     * @return the error messages, in order
     */
    public List<String> errors() {

        return List.copyOf(reportedErrors);
    }

    /**
     * Returns the reported notes.
     *
     * @return the note messages, in order
     */
    public List<String> notes() {

        return List.copyOf(reportedNotes);
    }

    /**
     * Returns the files the caller asked to write.
     *
     * @return the written files, in order
     */
    public List<JavaFile> written() {

        return List.copyOf(writtenFiles);
    }

    /**
     * Returns the resources the caller asked to write, keyed by path.
     *
     * @return the written resources, in write order
     */
    public Map<String, String> writtenResources() {

        return Collections.unmodifiableMap(new LinkedHashMap<>(writtenResourceContents));
    }

    void recordError(final String message) {

        reportedErrors.add(message);
    }

    void recordNote(final String message) {

        reportedNotes.add(message);
    }

    void recordFile(final JavaFile javaFile) {

        writtenFiles.add(javaFile);
    }

    void recordResource(final String path, final String content) {

        writtenResourceContents.put(path, content);
    }

    boolean recordResourceIfAbsent(final String path, final String content) {

        return writtenResourceContents.putIfAbsent(path, content) == null;
    }
}
