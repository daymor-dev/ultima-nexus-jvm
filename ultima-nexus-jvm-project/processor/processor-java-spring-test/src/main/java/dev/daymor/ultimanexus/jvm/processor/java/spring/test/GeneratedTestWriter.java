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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.Objects;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Writes a generated test class unless the user hand-authored one.
 *
 * <p>
 * The hand-written class always wins: rather than failing the build on a
 * clash, the generator reports what it skipped so the override is visible.
 * Each class it does write is registered with the SpotBugs filter, because
 * the test bases the generated code extends expose their fixtures through
 * getters that inherently trip {@code EI_EXPOSE_REP}.
 * </p>
 *
 * {@snippet :
 * GeneratedTestWriter writer = new GeneratedTestWriter(environment, filterWriter);
 * writer.writeIfNoEscape(javaFile, sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GeneratedTestWriter {

    /** The environment generated files and diagnostics are emitted through. */
    private final SourceEnvironment environment;

    /** Accumulates the emitted class names exempted from {@code EI_EXPOSE_REP}. */
    private final SpotBugsFilterWriter filterWriter;

    /**
     * Creates a writer bound to one processing round.
     *
     * @param environment  the environment to emit through
     * @param filterWriter the round-spanning SpotBugs filter writer
     */
    GeneratedTestWriter(final SourceEnvironment environment, final SpotBugsFilterWriter filterWriter) {

        this.environment = Objects.requireNonNull(environment, "environment");
        this.filterWriter = Objects.requireNonNull(filterWriter, "filterWriter");
    }

    /**
     * Writes the file unless a hand-authored class already claims its name.
     *
     * @param file        the generated file
     * @param originating the declaration the file was generated from
     */
    void writeIfNoEscape(final JavaFile file, final SourceType originating) {

        final String packageName = file.packageName;
        final String className = file.typeSpec.name;

        if (EscapeHatchDetector.exists(packageName, className, environment)) {

            environment.note("Generation of "
                + className
                + " skipped — a hand-authored class already exists at "
                + packageName
                + "."
                + className
                + " (escape-hatch detection).", originating);
            return;
        }
        environment.output().write(file, originating);
        filterWriter.addClass(packageName + '.' + className);
    }
}
