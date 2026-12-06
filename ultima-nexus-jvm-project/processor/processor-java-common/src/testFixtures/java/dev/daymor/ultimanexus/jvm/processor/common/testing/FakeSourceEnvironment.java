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
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * A {@link SourceEnvironment} that records diagnostics instead of reporting
 * them to a compiler.
 *
 * <p>
 * Capturing the messages lets a test assert that the right diagnostic was
 * raised, which is the behaviour that matters when a resolver rejects a
 * declaration. The types, documentation comments and processor options the
 * environment answers with are declared up front through {@link #builder()}.
 * </p>
 *
 * {@snippet :
 *
 * FakeSourceEnvironment environment = FakeSourceEnvironment.builder().withType(collaborator).build();
 *
 * assertThat(environment.recorded().errors()).isEmpty();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceEnvironment implements SourceEnvironment {

    /** What the caller reported and wrote. */
    private final FakeSourceOutput recordedOutput = new FakeSourceOutput();

    /** The types {@link #findType(String)} resolves, keyed by qualified name. */
    private final Map<String, SourceType> knownTypes;

    /** The seeded documentation comments, keyed by declaration simple name. */
    private final Map<String, String> docComments;

    /** The declared processor options, keyed by name. */
    private final Map<String, String> declaredOptions;

    /**
     * Creates an environment that resolves no type, carries no documentation
     * comment and declares no processor option.
     */
    public FakeSourceEnvironment() {

        this(new Builder());
    }

    private FakeSourceEnvironment(final Builder builder) {

        this.knownTypes = new LinkedHashMap<>(builder.knownTypes);
        this.docComments = new LinkedHashMap<>(builder.docComments);
        this.declaredOptions = new LinkedHashMap<>(builder.declaredOptions);
    }

    /**
     * Creates a builder for an environment that answers with declared types,
     * documentation comments or processor options.
     *
     * @return a new builder
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Returns what the caller reported and wrote through this environment.
     *
     * @return the recorded diagnostics and written output
     */
    public FakeSourceOutput recorded() {

        return recordedOutput;
    }

    @Override
    public void error(final String message, final SourceElement element) {

        recordedOutput.recordError(message);
    }

    @Override
    public void note(final String message, final SourceElement element) {

        recordedOutput.recordNote(message);
    }

    @Override
    public SourceOutput output() {

        return new FakeSourceWrites(recordedOutput);
    }

    @Override
    public Optional<String> docComment(final SourceElement element) {

        return Optional.ofNullable(docComments.get(element.simpleName()));
    }

    /**
     * Reports that no type declares a constructor of its own, so every fixture
     * type is constructed through its canonical or implicit constructor.
     *
     * @param  type the type to inspect
     * @return      always {@code false}
     */
    @Override
    public boolean declaresConstructor(final SourceType type) {

        return false;
    }

    @Override
    public Optional<SourceType> findType(final String qualifiedName) {

        return Optional.ofNullable(knownTypes.get(qualifiedName));
    }

    @Override
    public List<SourceType> typesInPackage(final String packageName) {

        final List<SourceType> types = new ArrayList<>();

        for (final Map.Entry<String, SourceType> entry: knownTypes.entrySet()) {

            final String qualifiedName = entry.getKey();
            final int lastDot = qualifiedName.lastIndexOf('.');

            if (lastDot >= 0 && packageName.equals(qualifiedName.substring(0, lastDot))) {

                types.add(entry.getValue());
            }
        }
        return Collections.unmodifiableList(types);
    }

    @Override
    public Map<String, String> options() {

        return Collections.unmodifiableMap(declaredOptions);
    }

    /**
     * Declares what a {@link FakeSourceEnvironment} answers with.
     *
     * {@snippet :
     *
     * FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
     *     .withType(collaborator)
     *     .withOption("ultimanexus.kmp.output", "build/kmp")
     *     .build();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Builder {

        /** The types the environment resolves, keyed by qualified name. */
        private final Map<String, SourceType> knownTypes = new LinkedHashMap<>();

        /** The seeded documentation comments, keyed by declaration simple name. */
        private final Map<String, String> docComments = new LinkedHashMap<>();

        /** The declared processor options, keyed by name. */
        private final Map<String, String> declaredOptions = new LinkedHashMap<>();

        private Builder() {

            // Instantiated through FakeSourceEnvironment.builder()
        }

        /**
         * Registers a type so cross-type lookup resolves it.
         *
         * <p>
         * A reader that names a collaborator by string rather than receiving its
         * declaration can only be tested when the environment answers that name, so
         * a test declares the collaborators it expects the reader to find.
         * </p>
         *
         * @param  type the type to resolve, keyed by its qualified name
         * @return      this builder, for chaining
         */
        public Builder withType(final SourceType type) {

            knownTypes.put(type.qualifiedName(), type);
            return this;
        }

        /**
         * Seeds the documentation comment reported for a declaration.
         *
         * @param  element the declaration the comment belongs to
         * @param  comment the comment text
         * @return         this builder, for chaining
         */
        public Builder withDocComment(final SourceElement element, final String comment) {

            docComments.put(element.simpleName(), comment);
            return this;
        }

        /**
         * Declares a processor option, as {@code -Akey=value} would on the command line.
         *
         * <p>
         * Without it every option-gated path — the multiplatform output, for one — sees
         * the option absent and returns early, so a test of that path proves nothing.
         * </p>
         *
         * @param  key   the option's name
         * @param  value the option's value
         * @return       this builder, for chaining
         */
        public Builder withOption(final String key, final String value) {

            declaredOptions.put(key, value);
            return this;
        }

        /**
         * Builds the environment.
         *
         * @return an environment answering with what this builder declared
         */
        public FakeSourceEnvironment build() {

            return new FakeSourceEnvironment(this);
        }
    }
}
