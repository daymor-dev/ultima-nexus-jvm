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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationBuild;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.ShellTestKit.Options;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the application shell emitter.
 *
 * <p>
 * The shell is opt in, the service table is regenerated, the composition root and the entry points are written once,
 * and a gated application composes its content only inside the session gate. Each decision is pinned by a test that
 * fails when it is reversed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeShellEmitterTest {

    /** The compiler argument naming the application. */
    private static final String NAME = ComposeShellOptions.NAME_OPTION;

    /** The application's name. */
    private static final String TICKETS = "Tickets";

    /** The desktop entry point's file. */
    private static final String DESKTOP = "DesktopApp.kt";

    /** The browser entry point's file. */
    private static final String WEB = "WebApp.kt";

    /** The service table's file. */
    private static final String SERVICES = "AppServices.kt";

    /** The call of the content composable. */
    private static final String CONTENT_CALL = "TicketsContent(";

    /** A true flag. */
    private static final String TRUE = "true";

    /** A file the application owns. */
    private static final String MINE = "mine";

    /** The composition root's file. */
    private static final String APP_FILE = "TicketsApp.kt";

    @Test
    void shouldWriteNothingWhenTheShellIsNotRequested(@TempDir final Path module) throws IOException {

        final ComposeShellEmitter shell = ShellTestKit.emitter(true);

        shell.writeIfRequested(ShellTestKit.environment(module, Options.of()), ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).isEmpty();
    }

    @Test
    void shouldWriteTheServiceTableAndTheCompositionRootAndEveryEntryPoint(@TempDir final Path module)
        throws IOException {

        ShellTestKit.emitter(false)
            .writeIfRequested(ShellTestKit.environment(module, Options.of(NAME, TICKETS)),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).contains(SERVICES, APP_FILE, DESKTOP, WEB, "IosApp.kt");
        final String services = ShellTestKit.read(module, SERVICES);

        assertThat(services).contains("TicketClient.SERVICE").contains("STORE_NAME: String = \"tickets\"");
        final String app = ShellTestKit.read(module, APP_FILE);

        assertThat(app).contains("AppShell(")
            .contains("TicketGraph(navController, ticketState, viewer)")
            .contains("ViewerRoles.unrestricted()")
            .doesNotContain("SessionGate")
            .doesNotContain("OfflineData");
    }

    @Test
    void shouldOpenTheOfflineBundleOnlyForAnOfflineEntity(@TempDir final Path module) throws IOException {

        ShellTestKit.emitter(true)
            .writeIfRequested(ShellTestKit.environment(module, Options.of(NAME, TICKETS)),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.read(module, APP_FILE)).contains("OfflineData.open(transport, stores)")
            .contains("repository = offline.ticket");
        assertThat(ShellTestKit.read(module, DESKTOP)).contains("platformOfflineStores(AppServices.STORE_NAME)");
    }

    @Test
    void shouldComposeTheContentOnlyInsideTheSessionGateWhenGated(@TempDir final Path module) throws IOException {

        ShellTestKit.emitter(true)
            .writeIfRequested(
                ShellTestKit.environment(module, Options.of(NAME, TICKETS, ComposeShellOptions.AUTH_OPTION, TRUE)),
                ShellTestKit.OFFLINE_PACKAGE);
        final String app = ShellTestKit.read(module, APP_FILE);

        assertThat(app).contains("session: AccountSession,")
            .contains("SessionGate(")
            .doesNotContain("viewer: ViewerRoles =");
        assertThat(count(app, CONTENT_CALL)).as("one declaration and one call, inside the gate").isEqualTo(2);
        assertThat(app.indexOf(CONTENT_CALL)).isGreaterThan(app.indexOf("{ viewer ->"));
        assertThat(app).contains("session.state.collect").contains("offline.forgetLocalData()");
        assertThat(ShellTestKit.read(module, DESKTOP)).contains("shellSession(")
            .contains("credentials = session.credentials");
        assertThat(ShellTestKit.read(module, WEB)).contains("cookieSession = true");
    }

    @Test
    void shouldNotOverwriteAnEntryPointTheApplicationOwns(@TempDir final Path module) throws IOException {

        final Path desktop = module.resolve("src/jvmMain/kotlin/com/example/tickets/DesktopApp.kt");

        Files.createDirectories(desktop.getParent());
        Files.writeString(desktop, MINE);

        ShellTestKit.emitter(false)
            .writeIfRequested(ShellTestKit.environment(module, Options.of(NAME, TICKETS)),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(Files.readString(desktop)).isEqualTo(MINE);
    }

    @Test
    void shouldWriteTheAndroidClassesIntoTheNamedModule(@TempDir final Path module) throws IOException {

        final Path android = module.resolve("android/src/main/kotlin");

        ShellTestKit.emitter(true)
            .writeIfRequested(
                ShellTestKit.environment(module,
                    Options.of(NAME, TICKETS, ComposeShellOptions.AUTH_OPTION, TRUE, ComposeShellOptions.ANDROID_OPTION,
                        android.toString(), ComposeShellOptions.ANDROID_PACKAGE_OPTION, "com.example.tickets.android",
                        ComposeShellOptions.REDIRECT_OPTION, "com.example.tickets:/oauth2redirect")),
                ShellTestKit.OFFLINE_PACKAGE);

        final Path directory = android.resolve("com/example/tickets/android");

        assertThat(Files.readString(directory.resolve("MainActivity.kt"))).contains("enableEdgeToEdge()")
            .contains("app.authorizationBrowser.attach(this)");
        assertThat(Files.readString(directory.resolve("TicketsApplication.kt"))).contains("AndroidSilentTokenStore")
            .contains("REDIRECT_URI = \"com.example.tickets:/oauth2redirect\"");
        assertThat(Files.readString(directory.resolve("AuthRedirectActivity.kt")))
            .contains("RedirectUri.matches(address.toString(), REDIRECT_URI)");
    }

    @Test
    void shouldRefuseOptionsThatCouldNotBeSafelyUsedInGeneratedSource(@TempDir final Path module) {

        final List<Options> bad = List.of(Options.of(ComposeShellOptions.NAME_OPTION, "tickets\"; evil()"),
            Options.of(NAME, TICKETS, ComposeShellOptions.ANDROID_OPTION, "relative/path",
                ComposeShellOptions.ANDROID_PACKAGE_OPTION, "com.example"),
            Options.of(NAME, TICKETS, ComposeShellOptions.ANDROID_OPTION, "/tmp/x"),
            Options.of(NAME, TICKETS, ComposeShellOptions.ANDROID_PACKAGE_OPTION, "Com.Bad"),
            Options.of(NAME, TICKETS, ComposeShellOptions.AUTH_OPTION, TRUE, ComposeShellOptions.REDIRECT_OPTION,
                "javascript:alert(1)"),
            Options.of(NAME, TICKETS, ComposeShellOptions.AUTH_OPTION, TRUE, ComposeShellOptions.REDIRECT_OPTION,
                "tickets:/cb"),
            Options.of(NAME, TICKETS, ComposeShellOptions.REDIRECT_OPTION, "com.example.tickets:/cb"));

        for (final Options options: bad) {

            final FakeSourceEnvironment environment = ShellTestKit.environment(module, options);

            ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

            assertThat(environment.recorded().errors()).as(options.toString()).isNotEmpty();
        }
    }

    @Test
    void shouldNoteWhenScaffoldRootIsNotCommonSourceSet(@TempDir final Path module) throws IOException {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, module.resolve("generated").toString())
            .withOption(KmpOutput.SCAFFOLD_OPTION, module.resolve("elsewhere").toString())
            .withOption(NAME, TICKETS)
            .withType(FakeSourceType.of(ShellTestKit.TICKET_TYPE, SourceShape.RECORD, List.of(), List.of()))
            .build();

        ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).contains(APP_FILE).doesNotContain(DESKTOP);
        assertThat(environment.recorded().notes()).singleElement().asString().contains("no source root of its own");
    }

    @Test
    void shouldTakeTheLanguagesFromTheGeneratedTranslations(@TempDir final Path module) throws IOException {

        ShellTestKit.emitter(false)
            .writeIfRequested(
                ShellTestKit.environment(module,
                    Options.of(NAME, TICKETS, TranslationBuild.PACKAGE_OPTION, "com.example.tickets.i18n")),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.read(module, APP_FILE)).contains("import com.example.tickets.i18n.Translations")
            .contains("ProvideUiText(Translations.catalogue, language)")
            .contains("Translations.catalogue.offered");
    }

    private static int count(final String text, final String part) {

        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
