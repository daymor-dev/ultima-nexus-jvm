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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies entity-target detection agrees between the element-based and
 * language-neutral resolvers on really-compiled Java.
 *
 * <p>
 * A real compiler is used because the resolvers read a field's declared type
 * through the element model, which a fixture can only approximate.
 * </p>
 *
 * <p>
 * The composed-annotation case covers an application's own bundle carrying a
 * generation trigger. It resolves exactly like a framework bundle, because the
 * meta-annotation walk descends into every annotation outside the language
 * platform, whichever package declares it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityTypeDetectionIT {

    /** The package every compiled probe source declares. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The import of the entity generation trigger. */
    private static final String ENTITY_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n\n";

    /** The type whose relationship target is inspected. */
    private static final String HOLDER = "Holder";

    /** The entity trigger written on the target type. */
    private static final String ENTITY_TRIGGER = "@GenerateEntity\n";

    /** The declaration of the relationship target. */
    private static final String TARGET_DECLARATION = "class Target {}\n\n";

    /** The holder declaring one field pointing at the target. */
    private static final String HOLDER_DECLARATION = "public class Holder {\n\n    private Target target;\n}\n";

    @Test
    @DisplayName("Should resolve a directly annotated relationship target as an entity")
    void shouldResolveDirectlyAnnotatedTargetAsEntity(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + ENTITY_IMPORT + ENTITY_TRIGGER + TARGET_DECLARATION + HOLDER_DECLARATION;

        final EntityDetectionProbe.Detection detection = EntityDetectionProbe.detect(tempDir, HOLDER, source);

        assertThat(detection.resolved()).isTrue();
    }

    @Test
    @DisplayName("Should not resolve an unannotated relationship target as an entity")
    void shouldNotResolveUnannotatedTargetAsEntity(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + TARGET_DECLARATION + HOLDER_DECLARATION;

        final EntityDetectionProbe.Detection detection = EntityDetectionProbe.detect(tempDir, HOLDER, source);

        assertThat(detection.resolved()).isFalse();
    }

    @Test
    @DisplayName("Should resolve a target annotated with an application's own bundle as an entity")
    void shouldResolveTargetWhenApplicationBundleCarriesTrigger(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + ENTITY_IMPORT
            + "import java.lang.annotation.Retention;\n"
            + "import java.lang.annotation.RetentionPolicy;\n\n"
            + ENTITY_TRIGGER
            + "@Retention(RetentionPolicy.CLASS)\n"
            + "@interface Composed {}\n\n"
            + "@Composed\n"
            + TARGET_DECLARATION
            + HOLDER_DECLARATION;

        final EntityDetectionProbe.Detection detection = EntityDetectionProbe.detect(tempDir, HOLDER, source);

        assertThat(detection.resolved()).isTrue();
    }
}
