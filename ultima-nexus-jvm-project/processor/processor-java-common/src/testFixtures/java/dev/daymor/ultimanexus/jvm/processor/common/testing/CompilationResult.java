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

import java.util.List;
import java.util.Locale;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

/**
 * What a test compilation produced: whether it succeeded, every diagnostic
 * the compiler and the processors reported, and the compiler's own text output.
 *
 * {@snippet :
 *
 * CompilationResult result = ProcessorCompilation.of(StackProcessor.class).compile(paths, entity);
 *
 * assertThat(result.errors()).isEmpty();
 * }
 *
 * @param  succeeded   Whether the compiler reported success.
 * @param  diagnostics Every diagnostic reported, in order.
 * @param  output      The compiler's text output.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record CompilationResult(
    boolean succeeded, List<Diagnostic<? extends JavaFileObject>> diagnostics, String output) {

    /**
     * Creates a result, copying the diagnostics.
     *
     * @param succeeded   Whether the compiler reported success.
     * @param diagnostics Every diagnostic reported, in order.
     * @param output      The compiler's text output.
     */
    public CompilationResult {

        diagnostics = List.copyOf(diagnostics);
    }

    /**
     * Returns the messages of the reported errors.
     *
     * @return The error messages, in order.
     */
    public List<String> errors() {

        return messages(Diagnostic.Kind.ERROR);
    }

    /**
     * Returns the messages of the diagnostics of one kind.
     *
     * @param  kind The kind to keep.
     * @return      Their messages, in order.
     */
    public List<String> messages(final Diagnostic.Kind kind) {

        return diagnostics.stream()
            .filter(diagnostic -> diagnostic.getKind() == kind)
            .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
            .toList();
    }
}
