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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An in-memory {@link KmpOutputWriter} standing in for the file system.
 *
 * <p>
 * Recording the writes in a map models the one behaviour the real sink has that
 * matters to a generator: a path that has already been written is occupied, so
 * a scaffolding write must decline it.
 * </p>
 *
 * {@snippet :
 * RecordingKmpOutputWriter writer = new RecordingKmpOutputWriter();
 * KmpOutput output = KmpOutput.forOptions(Map.of(KmpOutput.OPTION, root), writer);
 *
 * output.writeOnce("com.example", "CompanyScreens.kt", source);
 * assertThat(writer.writes()).containsKey(expectedPath);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingKmpOutputWriter implements KmpOutputWriter {

    /** Every path written, in the order the generator wrote them. */
    private final Map<Path, String> written = new LinkedHashMap<>();

    @Override
    public void write(final Path target, final String source) {

        written.put(target, source);
    }

    @Override
    public boolean writeIfAbsent(final Path target, final String source) {

        if (written.containsKey(target)) {

            return false;
        }
        written.put(target, source);
        return true;
    }

    /**
     * The recorded writes.
     *
     * @return the written paths mapped to their rendered source.
     */
    Map<Path, String> writes() {

        return written;
    }
}
