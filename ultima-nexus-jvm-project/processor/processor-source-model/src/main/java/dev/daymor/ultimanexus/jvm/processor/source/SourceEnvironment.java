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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The ambient services a metadata resolver needs from its host compiler.
 *
 * <p>
 * This is the neutral peer of the Java annotation-processing environment:
 * diagnostics, generated-file output (through {@link #output()}), build
 * options, and type lookup by name.
 * Backing it with a Kotlin symbol-processing environment is what lets the same
 * resolvers run under either compiler.
 * </p>
 *
 * {@snippet :
 *
 * environment.error("An entity needs exactly one id property", type);
 * environment.output().write(javaFile, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceEnvironment {

    /**
     * Reports a fatal problem against a source declaration, failing the build.
     *
     * @param message the diagnostic text
     * @param element the declaration the problem concerns
     */
    void error(String message, SourceElement element);

    /**
     * Reports an advisory diagnostic against a source declaration: something
     * the author probably did not intend, but which is valid and must still
     * compile.
     *
     * <p>
     * This contract offers no {@code warning} counterpart, and that omission
     * is deliberate. A processor warning fails any consumer building with
     * {@code -Werror}, and {@code -Xlint:-processing} does <em>not</em> exempt
     * it — that flag suppresses the compiler's own processing lints, not
     * messages a processor emits. So a warning here would turn "your
     * annotation has no effect" into "your build is broken". Every advisory
     * therefore goes out as a note, and a reader needing to stop the build
     * uses {@link #error(String, SourceElement)} instead.
     * </p>
     *
     * @param message the diagnostic text
     * @param element the declaration the note concerns
     */
    void note(String message, SourceElement element);

    /**
     * Returns where generated sources and resources are written.
     *
     * @return the output of this compilation
     */
    SourceOutput output();

    /**
     * Returns the documentation comment attached to a declaration, with the
     * comment markers already stripped.
     *
     * <p>
     * This backs the OpenAPI {@code @Schema(description, example)} enrichment,
     * which lifts a property's prose into the generated contract. A front end
     * whose compiler discards comments returns empty, and the enrichment is
     * then simply omitted — the generated artefact stays valid either way.
     * </p>
     *
     * @param  element the declaration whose comment is read
     * @return         the comment text, or empty when the declaration carries
     *                 none
     */
    Optional<String> docComment(SourceElement element);

    /**
     * Returns whether constructing the type may run code its author wrote.
     *
     * <p>
     * A type that relies only on the constructor the language supplies — a
     * record's implicit canonical constructor, a class's default one — accepts
     * every value it is given. An explicit or compact constructor may validate
     * its arguments and throw, so a caller reasoning about which layer rejects
     * an invalid value must know which case it faces. A front end that cannot
     * see constructor bodies answers {@code true}, the assumption that never
     * promises a construction cannot fail.
     * </p>
     *
     * @param  type the type whose constructors are inspected
     * @return      {@code true} when the type declares a constructor of its own,
     *              or when the front end cannot tell
     */
    boolean declaresConstructor(SourceType type);

    /**
     * Looks up a type declaration by fully qualified name.
     *
     * @param  qualifiedName the type's fully qualified name
     * @return               the declaration, or empty when it is not on the
     *                       compilation classpath
     */
    Optional<SourceType> findType(String qualifiedName);

    /**
     * Returns the type declarations a package contains.
     *
     * <p>
     * This is what lets a capability be discovered from what the framework
     * declares rather than from a list each front end repeats — a new
     * declaration is picked up by every language as soon as it is written.
     * A host that cannot enumerate the package returns an empty list, and the
     * caller falls back to whatever it can resolve by name.
     * </p>
     *
     * @param  packageName the package to enumerate
     * @return             the declarations it contains, never {@code null}
     */
    List<SourceType> typesInPackage(String packageName);

    /**
     * Returns the processor options passed by the build.
     *
     * @return the options, never {@code null}
     */
    Map<String, String> options();
}
