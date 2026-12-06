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

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that an application's own bundle triggers generation on the javac
 * toolchain, whether it is declared in the same module or read from another
 * module's class files.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationBundleIT {

    /** The package line every source starts with. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The imports every bundle declaration needs. */
    private static final String BUNDLE_IMPORTS = PACKAGE_LINE
        + "import java.lang.annotation.Retention;\n"
        + "import java.lang.annotation.RetentionPolicy;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Secured;\n\n";

    /** The stack trigger's import, closing a bundle's import block. */
    private static final String STACK_IMPORT_BLOCK = "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n\n";

    /** The application bundle's simple name. */
    private static final String TEAM_CRUD = "TeamCrud";

    /** The application bundle carrying a REST exposure. */
    private static final String TEAM_API = "TeamApi";

    /** The REST path the exposing application bundle declares. */
    private static final String TEAM_PATH = "/teams";

    /** An application bundle carrying the stack trigger and its REST exposure. */
    private static final String TEAM_API_SOURCE = PACKAGE_LINE
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n"
        + STACK_IMPORT_BLOCK
        + "@GenerateStack\n@ExposeRest(\""
        + TEAM_PATH
        + "\")\npublic @interface TeamApi {}\n";

    /** The application bundle carrying a messaging transport. */
    private static final String TEAM_EVENTS = "TeamEvents";

    /** The input adapter the messaging transport selects. */
    private static final String MESSAGING_INPUT = "MESSAGING";

    /** An application bundle carrying the stack trigger and a messaging transport instead of REST. */
    private static final String TEAM_EVENTS_SOURCE = PACKAGE_LINE
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
        + STACK_IMPORT_BLOCK
        + "@GenerateStack\n@ExposeMessaging(destination = \"teams\")\n"
        + "public @interface TeamEvents {}\n";

    /** The bundle composing the application bundle. */
    private static final String AUDITED_TEAM_CRUD = "AuditedTeamCrud";

    /** The entity using a bundle. */
    private static final String WIDGET = "Widget";

    /** The read role the application bundle declares. */
    private static final String TEAM_ROLE = "TEAM";

    /** An application bundle carrying the stack trigger and security, retained in class files. */
    private static final String TEAM_CRUD_SOURCE = BUNDLE_IMPORTS
        + "@GenerateStack\n@Secured(readRoles = \""
        + TEAM_ROLE
        + "\")\n"
        + "@Retention(RetentionPolicy.CLASS)\npublic @interface TeamCrud {}\n";

    /** The same application bundle, retained in source only. */
    private static final String ERASED_TEAM_CRUD_SOURCE
        = TEAM_CRUD_SOURCE.replace("RetentionPolicy.CLASS", "RetentionPolicy.SOURCE");

    /** A bundle composed of the application bundle. */
    private static final String AUDITED_TEAM_CRUD_SOURCE
        = PACKAGE_LINE + "@TeamCrud\npublic @interface AuditedTeamCrud {}\n";

    @Test
    @DisplayName("Should trigger generation for a type using an application bundle of the same module")
    void shouldTriggerTypeWhenApplicationBundleIsDeclaredInTheSameModule(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir, Map.of(),
            Map.of(TEAM_CRUD, TEAM_CRUD_SOURCE, WIDGET, widgetUsing(TEAM_CRUD)));

        assertThat(resolution.triggered()).containsExactly(WIDGET);
    }

    @Test
    @DisplayName("Should trigger generation for a type using an application bundle read from another module")
    void shouldTriggerTypeWhenApplicationBundleIsReadFromClassFiles(@TempDir final Path tempDir) throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_CRUD, TEAM_CRUD_SOURCE), Map.of(WIDGET, widgetUsing(TEAM_CRUD)));

        assertThat(resolution.triggered()).containsExactly(WIDGET);
    }

    @Test
    @DisplayName("Should trigger generation through a bundle composed of another module's application bundle")
    void shouldTriggerTypeWhenNestedApplicationBundleIsReadFromClassFiles(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_CRUD, TEAM_CRUD_SOURCE, AUDITED_TEAM_CRUD, AUDITED_TEAM_CRUD_SOURCE),
            Map.of(WIDGET, widgetUsing(AUDITED_TEAM_CRUD)));

        assertThat(resolution.triggered()).containsExactly(WIDGET);
    }

    @Test
    @DisplayName("Should read the constituents of an application bundle read from another module")
    void shouldReadConstituentWhenApplicationBundleIsReadFromClassFiles(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_CRUD, TEAM_CRUD_SOURCE, AUDITED_TEAM_CRUD, AUDITED_TEAM_CRUD_SOURCE),
            Map.of(WIDGET, widgetUsing(AUDITED_TEAM_CRUD)));

        assertThat(resolution.readRoles()).containsExactly(TEAM_ROLE);
    }

    @Test
    @DisplayName("Should read the REST exposure an application bundle compiled in another module carries")
    void shouldReadRestExposureWhenApplicationBundleIsReadFromClassFiles(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_API, TEAM_API_SOURCE), Map.of(WIDGET, widgetUsing(TEAM_API)));

        assertThat(resolution.restPaths()).containsExactly(TEAM_PATH);
    }

    @Test
    @DisplayName("Should select the transport an application bundle of the same module carries")
    void shouldSelectMessagingWhenApplicationBundleIsDeclaredInTheSameModule(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir, Map.of(),
            Map.of(TEAM_EVENTS, TEAM_EVENTS_SOURCE, WIDGET, widgetUsing(TEAM_EVENTS)));

        assertThat(resolution.inputs()).containsExactly(MESSAGING_INPUT);
    }

    @Test
    @DisplayName("Should select the transport an application bundle compiled in another module carries")
    void shouldSelectMessagingWhenApplicationBundleIsReadFromClassFiles(@TempDir final Path tempDir)
        throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_EVENTS, TEAM_EVENTS_SOURCE), Map.of(WIDGET, widgetUsing(TEAM_EVENTS)));

        assertThat(resolution.inputs()).containsExactly(MESSAGING_INPUT);
    }

    @Test
    @DisplayName("Should lose the composition of a source-retained bundle read from another module")
    void shouldNotTriggerTypeWhenInnerBundleWasSourceRetained(@TempDir final Path tempDir) throws IOException {

        final BundleResolutionProbe.Resolution resolution = BundleResolutionProbe.resolve(tempDir,
            Map.of(TEAM_CRUD, ERASED_TEAM_CRUD_SOURCE, AUDITED_TEAM_CRUD, AUDITED_TEAM_CRUD_SOURCE),
            Map.of(WIDGET, widgetUsing(AUDITED_TEAM_CRUD)));

        assertThat(resolution.triggered()).isEmpty();
    }

    @Test
    @DisplayName("Should report a source-retained application bundle in the module declaring it")
    void shouldReportErasureWhenApplicationBundleIsSourceRetained(@TempDir final Path tempDir) throws IOException {

        final BundleResolutionProbe.Resolution resolution
            = BundleResolutionProbe.resolve(tempDir, Map.of(), Map.of(TEAM_CRUD, ERASED_TEAM_CRUD_SOURCE));

        assertThat(resolution.erasedTypes()).containsExactly(TEAM_CRUD);
    }

    @Test
    @DisplayName("Should not report an application bundle retained in class files")
    void shouldNotReportErasureWhenApplicationBundleIsClassRetained(@TempDir final Path tempDir) throws IOException {

        final BundleResolutionProbe.Resolution resolution
            = BundleResolutionProbe.resolve(tempDir, Map.of(), Map.of(TEAM_CRUD, TEAM_CRUD_SOURCE));

        assertThat(resolution.erasedTypes()).isEmpty();
    }

    private static String widgetUsing(final String bundle) {

        return PACKAGE_LINE + "@" + bundle + "\npublic record Widget(java.util.UUID id, String name) {}\n";
    }
}
