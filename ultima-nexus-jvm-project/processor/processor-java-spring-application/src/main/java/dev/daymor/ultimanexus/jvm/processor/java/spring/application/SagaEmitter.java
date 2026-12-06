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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits one saga's definition, independently of the input language.
 *
 * <p>
 * Both compiler front ends drive this: each discovers the annotated
 * declaration its own way and then hands it here, so a saga written in
 * either language yields the same definition and the same diagnostics.
 * </p>
 *
 * {@snippet :
 *
 * SagaEmitter.emit(sagaType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStepReader
 * @since  0.9.0
 */
public final class SagaEmitter {

    /** The annotation member naming the saga. */
    private static final String VALUE = "value";

    private SagaEmitter() {

        // Not instantiable
    }

    /**
     * Emits the saga definition for the annotated class, when its
     * declaration is sound.
     *
     * @param sagaType    the annotated saga class.
     * @param environment the host compiler services.
     */
    public static void emit(final SourceType sagaType, final SourceEnvironment environment) {

        final List<SagaStepDescriptor> steps = SagaStepReader.read(sagaType, environment);

        if (steps.isEmpty()) {

            return;
        }
        final String className = sagaType.simpleName();

        environment.output()
            .write(new SagaDefinitionGenerator(sagaType.packageName(), className, resolveSagaName(sagaType, className),
                steps).generate(), sagaType);
    }

    private static String resolveSagaName(final SourceType sagaType, final String className) {

        return sagaType.annotation(SagaStepReader.SAGA_FQN)
            .flatMap(saga -> saga.stringValue(VALUE))
            .filter(declared -> !declared.isEmpty())
            .orElseGet(() -> SagaStepReader.kebabCase(className));
    }
}
