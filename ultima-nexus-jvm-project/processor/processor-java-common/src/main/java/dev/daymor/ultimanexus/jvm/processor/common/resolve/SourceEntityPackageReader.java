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

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the package a generated entity is emitted into, from a
 * language-neutral declaration.
 *
 * <p>
 * An explicit override always wins. Otherwise the entity only moves into a
 * sub-package when the declaration generates a single unified DTO, because
 * that is the mode in which entity and DTO would otherwise collide on the
 * same name.
 * </p>
 *
 * {@snippet :
 *
 * String entityPackage = SourceEntityPackageReader.read(sourceType, "", sourceType.packageName());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceEntityPackageReader {

    private SourceEntityPackageReader() {

        // Not instantiable
    }

    /**
     * Resolves the entity package for the given declaration.
     *
     * {@snippet :
     *
     * String entityPackage = SourceEntityPackageReader.read(sourceType, explicitPackage, defaultPackage);
     * }
     *
     * @param  sourceType      the annotated declaration.
     * @param  explicitPackage the user-supplied package override; empty when
     *                         the attribute was left at its default.
     * @param  defaultPackage  the declaration's own package — the base for
     *                         sub-package composition and the fallback.
     * @return                 the package the entity class is emitted into.
     */
    public static String read(final SourceType sourceType, final String explicitPackage, final String defaultPackage) {

        if (!explicitPackage.isEmpty()) {

            return explicitPackage;
        }

        if (SourceDtoConfigReader.read(sourceType).mode() != DtoConfig.Mode.SINGLE) {

            return defaultPackage;
        }
        return composeSubPackage(sourceType, defaultPackage);
    }

    private static String composeSubPackage(final SourceType sourceType, final String defaultPackage) {

        final DtoNamingConfig naming = SourceDtoConfigReader.readNaming(sourceType);
        final String entitySubPackage = naming.packages().entity();

        if (entitySubPackage.isEmpty()) {

            return defaultPackage;
        }
        return defaultPackage + '.' + entitySubPackage;
    }
}
