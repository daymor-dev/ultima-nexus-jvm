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
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.ShellTestKit.Options;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for where the application shell writes its files: the package of the offline bundle, the entry points of
 * platform modules that are not the shared module, and the platforms left out.
 *
 * <p>
 * A multi-module application keeps its desktop, browser and iOS apps in modules of their own, and its entities may sit
 * in packages that differ between the entities with screens and the ones with an offline repository.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeShellPlatformsTest {

    /** The compiler argument naming the application. */
    private static final String NAME = ComposeShellOptions.NAME_OPTION;

    /** The application's name. */
    private static final String TICKETS = "Tickets";

    /** The desktop entry point's file. */
    private static final String DESKTOP = "DesktopApp.kt";

    /** The browser entry point's file. */
    private static final String WEB = "WebApp.kt";

    /** The iOS entry point's file. */
    private static final String IOS = "IosApp.kt";

    /** The composition root's file. */
    private static final String APP_FILE = "TicketsApp.kt";

    /** The package of the Android classes. */
    private static final String ANDROID_PACKAGE = "com.example.tickets.android";

    /** The Android activity's file. */
    private static final String ACTIVITY = "MainActivity.kt";

    /** The Android platform in the platforms option. */
    private static final String ANDROID = "android";

    /** The directory the scaffolds are written under in a test that names no source set. */
    private static final String ELSEWHERE = "elsewhere";

    /** The directory the generated sources are written under in a test that names no source set. */
    private static final String GENERATED = "generated";

    @Test
    void shouldImportTheOfflineBundleFromThePackageItIsWrittenInWhenItIsNotTheScreensPackage(@TempDir final Path module)
        throws IOException {

        ShellTestKit.emitter(true)
            .writeIfRequested(ShellTestKit.environment(module, Options.of(NAME, TICKETS)),
                "com.example.other.frontend.compose");

        assertThat(ShellTestKit.read(module, APP_FILE))
            .contains("import com.example.other.frontend.compose.OfflineData");
    }

    @Test
    void shouldNotImportTheOfflineBundleWhenItSharesThePackageOfTheComposeRoot(@TempDir final Path module)
        throws IOException {

        ShellTestKit.emitter(true)
            .writeIfRequested(ShellTestKit.environment(module, Options.of(NAME, TICKETS)),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.read(module, APP_FILE)).doesNotContain(".OfflineData");
    }

    @Test
    void shouldWriteEntryPointsIntoTheRootsOfSeparatePlatformModules(@TempDir final Path module) throws IOException {

        final Path desktop = module.resolve("desktop/src/main/kotlin");
        final Path web = module.resolve("web/src/wasmJsMain/kotlin");
        final Path ios = module.resolve("ios/src/main/kotlin");
        final FakeSourceEnvironment environment = ShellTestKit.environment(module,
            Options.of(NAME, TICKETS, ComposeShellOptions.DESKTOP_OPTION, desktop.toString(),
                ComposeShellOptions.WEB_OPTION, web.toString(), ComposeShellOptions.IOS_OPTION, ios.toString()));

        ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

        assertThat(desktop.resolve("com/example/tickets/DesktopApp.kt")).exists();
        assertThat(web.resolve("com/example/tickets/WebApp.kt")).exists();
        assertThat(ios.resolve("com/example/tickets/IosApp.kt")).exists();
        assertThat(ShellTestKit.files(module.resolve("src"))).doesNotContain(DESKTOP, WEB, IOS);
    }

    @Test
    void shouldPlaceEveryEntryPointWithoutNotingWhenThePlatformModulesNameTheirRoots(@TempDir final Path module)
        throws IOException {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, module.resolve(GENERATED).toString())
            .withOption(KmpOutput.SCAFFOLD_OPTION, module.resolve(ELSEWHERE).toString())
            .withOption(NAME, TICKETS)
            .withOption(ComposeShellOptions.DESKTOP_OPTION, module.resolve("d").toString())
            .withOption(ComposeShellOptions.WEB_OPTION, module.resolve("w").toString())
            .withOption(ComposeShellOptions.IOS_OPTION, module.resolve("i").toString())
            .withType(FakeSourceType.of(ShellTestKit.TICKET_TYPE, SourceShape.RECORD, List.of(), List.of()))
            .build();

        ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).contains(DESKTOP, WEB, IOS);
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldWriteOnlyTheListedPlatforms(@TempDir final Path module) throws IOException {

        ShellTestKit.emitter(false)
            .writeIfRequested(
                ShellTestKit.environment(module,
                    Options.of(NAME, TICKETS, ComposeShellOptions.PLATFORMS_OPTION, "desktop")),
                ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).contains(DESKTOP).doesNotContain(WEB, IOS);
    }

    @Test
    void shouldNotNoteWhenOnlyAnAndroidModuleIsListedAndTheScaffoldRootIsElsewhere(@TempDir final Path module)
        throws IOException {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, module.resolve(GENERATED).toString())
            .withOption(KmpOutput.SCAFFOLD_OPTION, module.resolve(ELSEWHERE).toString())
            .withOption(NAME, TICKETS)
            .withOption(ComposeShellOptions.PLATFORMS_OPTION, ANDROID)
            .withOption(ComposeShellOptions.ANDROID_OPTION, module.resolve("a").toString())
            .withOption(ComposeShellOptions.ANDROID_PACKAGE_OPTION, ANDROID_PACKAGE)
            .withType(FakeSourceType.of(ShellTestKit.TICKET_TYPE, SourceShape.RECORD, List.of(), List.of()))
            .build();

        ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

        assertThat(ShellTestKit.files(module)).contains(ACTIVITY).doesNotContain(DESKTOP);
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldRefuseRootsAndPlatformsThatContradictEachOther(@TempDir final Path module) {

        final List<Options> bad = List.of(
            Options.of(NAME, TICKETS, ComposeShellOptions.DESKTOP_OPTION, "relative/desktop"),
            Options.of(NAME, TICKETS, ComposeShellOptions.PLATFORMS_OPTION, "desktop,tv"),
            Options.of(NAME, TICKETS, ComposeShellOptions.PLATFORMS_OPTION, "web", ComposeShellOptions.DESKTOP_OPTION,
                "/tmp/desktop"),
            Options.of(NAME, TICKETS, ComposeShellOptions.PLATFORMS_OPTION, ANDROID),
            Options.of(NAME, TICKETS, ComposeShellOptions.PLATFORMS_OPTION, "web", ComposeShellOptions.ANDROID_OPTION,
                "/tmp/android", ComposeShellOptions.ANDROID_PACKAGE_OPTION, ANDROID_PACKAGE));

        for (final Options options: bad) {

            final FakeSourceEnvironment environment = ShellTestKit.environment(module, options);

            ShellTestKit.emitter(false).writeIfRequested(environment, ShellTestKit.OFFLINE_PACKAGE);

            assertThat(environment.recorded().errors()).as(options.toString()).isNotEmpty();
        }
    }
}
