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

package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the framework's own translations: the shipped bundles are complete, and the Kotlin the multiplatform runtime
 * carries is exactly what the generator writes from them.
 *
 * <p>
 * The framework's English, French and Japanese wording lives in {@code ultima-nexus-messages*.properties} of the htmx
 * frontend, where the server resolves it through Spring's {@code MessageSource}. The multiplatform runtime holds a copy
 * as generated Kotlin so a device needs no bundle; this test fails when the copy drifts from the bundles, and
 * the fix is to regenerate it, never to edit it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkTranslationsDriftTest {

    /** The system property naming the working directory the files are resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** Where the shipped bundles are, relative to any ancestor of the working directory. */
    private static final String BUNDLES = "infrastructure/frontend/frontend-htmx/src/main/resources";

    /** The checked-in generated Kotlin, relative to any ancestor of the working directory. */
    private static final String GENERATED
        = "kmp/kmp-frontend/src/commonMain/kotlin/dev/daymor/ultimanexus/kmp/frontend/FrameworkTranslations.kt";

    private static Path locate(final String relativePath) {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(relativePath);

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(relativePath + " was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }

    private static TranslationCatalogue shipped() throws IOException {

        return TranslationCatalogue.read(locate(BUNDLES), "ultima-nexus-messages", "en");
    }

    @Test
    void shouldShipFrenchAndJapaneseCompleteAndWellFormed() throws IOException {

        final TranslationCatalogue catalogue = shipped();

        assertThat(catalogue.languages()).containsExactly("fr", "ja");
        assertThat(TranslationAudit.check(catalogue)).isEmpty();
    }

    @Test
    void shouldMatchTheCheckedInKotlinSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final KmpTranslationEmitter emitter
            = new KmpTranslationEmitter("dev.daymor.ultimanexus.kmp.frontend", "FrameworkTranslations", false, false);
        final String generated = emitter.emit(shipped()).get("FrameworkTranslations.kt");

        assertThat(Files.readString(locate(GENERATED), StandardCharsets.UTF_8))
            .as("regenerate kmp-frontend's FrameworkTranslations.kt from the ultima-nexus-messages bundles")
            .isEqualTo(generated);
    }

    @Test
    void shouldListTheFrameworkKeysAnApplicationMayTranslate() throws IOException {

        final List<String> keys = shipped().keys("en");

        assertThat(keys).isNotEmpty().allMatch(key -> key.startsWith(TranslationAudit.FRAMEWORK_PREFIX));
    }
}
