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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.HashSet;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationBuild;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;

/**
 * Generates the Kotlin Multiplatform translations from an application's {@code messages_<language>.properties}.
 *
 * <p>
 * Independent of any entity annotation: an application's words are not declared on a type, they are the bundles it
 * already ships to the server. The run happens once, in the first round, and does nothing unless the build names the
 * bundles; see {@link TranslationBuild} for the arguments.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TranslationBuild
 * @since  0.9.0
 */
@SupportedAnnotationTypes("*")
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class TranslationProcessor extends AbstractProcessor {

    /** Whether the translations have been generated in this compilation. */
    private boolean done;

    @Override
    public Set<String> getSupportedOptions() {

        final Set<String> options = new HashSet<>(TranslationBuild.options());

        options.addAll(Set.of(KmpOutput.OPTION, KmpOutput.SCAFFOLD_OPTION));

        return Set.copyOf(options);
    }

    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        if (!done && !roundEnv.processingOver()) {

            done = true;
            TranslationBuild.run(processingEnv.getOptions(), KmpOutput.forOptions(processingEnv.getOptions()),
                error -> processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, error),
                warning -> processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, warning));
        }

        return false;
    }
}
