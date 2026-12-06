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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.event.SourceEventsConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceSecurityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Assembles the {@link DtoContext} an entity's boundary shape is generated
 * from.
 *
 * <p>
 * The context bundles the seven per-entity concerns that together decide what
 * the generated DTO looks like and how it behaves — its shape and naming, who
 * may read or write each field, and the tracing, logging, caching, and event
 * behaviour woven around it. They are read together because a generator needs
 * all of them at once, and gathering them in one place keeps every processor
 * that generates a stack reading the same set.
 * </p>
 *
 * {@snippet :
 *
 * DtoContext context = SourceDtoContextReader.read(sourceType, environment);
 *
 * DtoConfig shape = context.dtoConfig();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceDtoContextReader {

    private SourceDtoContextReader() {

        // Not instantiable
    }

    /**
     * Reads every per-entity concern the generated boundary depends on.
     *
     * @param  sourceType  the annotated entity declaration.
     * @param  environment the host compiler services diagnostics are reported
     *                     through.
     * @return             the assembled context, never {@code null}.
     */
    public static DtoContext read(final SourceType sourceType, final SourceEnvironment environment) {

        return new DtoContext(SourceDtoConfigReader.read(sourceType), SourceDtoConfigReader.readNaming(sourceType),
            SourceSecurityConfigReader.read(sourceType, environment), ObservedConfigResolver.resolve(sourceType),
            LoggedConfigResolver.resolve(sourceType), CachedConfigResolver.resolve(sourceType),
            SourceEventsConfigReader.read(sourceType, environment));
    }
}
