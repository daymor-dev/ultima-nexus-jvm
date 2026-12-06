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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Collects the context-free unit tiers for one entity.
 *
 * <p>
 * These suites exercise plain code — mappers, specifications, validators,
 * and use cases — so they need no Spring context and are emitted from the
 * metadata alone.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> files = new ArrayList<>();
 * UnitTestCollector.collect(files, element, metadata, queryConfig, config, processorName);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class UnitTestCollector {

    private UnitTestCollector() {

        // Not instantiable
    }

    /**
     * Adds every applicable unit suite to {@code files}.
     *
     * @param files         the accumulating file list
     * @param element       the entity declaration
     * @param metadata      the resolved entity metadata
     * @param queryConfig   the resolved query block
     * @param config        the resolved test configuration
     * @param processorName the processor name stamped into {@code @Generated}
     */
    public static void collect(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final QueryConfig queryConfig, final GenerateTestsConfig config, final String processorName) {

        if (!config.unit()) {

            return;
        }
        addIfNonNull(files, MapperUnitTestEmitter.emit(metadata, processorName, config.profile()));
        addIfNonNull(files, SpecificationsUnitTestEmitter.emit(metadata, queryConfig, processorName, config.profile()));
        addIfNonNull(files, ValidatorUnitTestEmitter.emit(metadata, processorName, config.profile()));
        addIfNonNull(files, ActionUseCaseUnitTestEmitter.emit(element, metadata, processorName, config.profile()));
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
