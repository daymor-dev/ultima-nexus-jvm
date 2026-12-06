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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Contributes the template-method override the {@code FTEventsTest} mixin needs:
 * the accessor over the autowired after-commit event recorder.
 *
 * <p>
 * The recorder field itself and the {@code @Import} of the recorder's test
 * configuration are contributed by the emitter, mirroring how the observability
 * suite receives its registry.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EventsAccessMethods {

    private EventsAccessMethods() {

        // Not instantiable
    }

    /**
     * Adds the event-recorder accessor to the FT builder when the suite applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param events      the resolved {@code @Events} configuration
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final EventsConfig events) {

        if (!FtMixinGates.eventsApply(metadata, flags, events)) {

            return;
        }
        typeBuilder.addMethod(getEventRecorderMethod());
    }

    private static MethodSpec getEventRecorderMethod() {

        return MethodSpec.methodBuilder("getEventRecorder")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_EVENT_RECORDER)
            .addStatement("return eventRecorder")
            .build();
    }
}
