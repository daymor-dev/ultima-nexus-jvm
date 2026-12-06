/*
 * Copyright (C) 2026 daymor.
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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput.Scaffold;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Collects what the application shell needs while the round's entities are generated, and writes it when the round
 * ends.
 *
 * <p>
 * The shell is opt in: without the {@code ultimanexus.kmp.shell} argument nothing is written. The service table is
 * regenerated on every build; the composition root and the platform entry points are scaffolds, written once and then
 * the application's. The arguments are checked first, see {@link ComposeShellOptions}.
 * </p>
 *
 * {@snippet :
 *
 * ComposeShellEmitter shell = new ComposeShellEmitter();
 *
 * shell.noteClient("com.example", "Ticket");
 * shell.noteScreens(new ComposeShellModel.Screens("com.example", "Ticket", false, false, false));
 * shell.writeIfRequested(environment, "com.example.frontend.compose");
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeShellGenerator
 * @since  0.9.0
 */
public final class ComposeShellEmitter {

    /** The qualified names of the generated clients. */
    private final Set<String> clients = new TreeSet<>();

    /** The entities whose screens are mounted. */
    private final List<ComposeShellModel.Screens> screens = new ArrayList<>();

    /**
     * The compiler arguments the shell reads.
     *
     * @return the argument names.
     */
    public static Set<String> options() {

        return ComposeShellOptions.names();
    }

    /**
     * Records a generated client.
     *
     * @param packageName the entity's package.
     * @param entity      the entity's simple name.
     */
    void noteClient(final String packageName, final String entity) {

        clients
            .add(packageName + KmpClientGenerator.CLIENT_SUBPACKAGE + '.' + entity + KmpClientGenerator.CLIENT_SUFFIX);
    }

    /**
     * Records an entity whose generated screens the shell mounts.
     *
     * @param mounted the entity.
     */
    void noteScreens(final ComposeShellModel.Screens mounted) {

        screens.add(mounted);
    }

    /**
     * Writes the shell when the build asked for it.
     *
     * @param environment    the host compiler services carrying the options and the diagnostics.
     * @param offlinePackage the package the round's offline bundle is written into, or {@code null} when it has none.
     */
    public void writeIfRequested(final SourceEnvironment environment, final @Nullable String offlinePackage) {

        final ComposeShellOptions options = ComposeShellOptions.read(environment.options());
        final KmpOutput output = KmpOutput.forOptions(environment.options());

        if (!options.requested() || screens.isEmpty() || !output.isActive()) {

            return;
        }
        final String host = screens.stream()
            .map(mounted -> mounted.packageName() + '.' + mounted.entity())
            .sorted()
            .findFirst()
            .orElseThrow();

        if (!options.problems().isEmpty()) {

            options.problems()
                .forEach(problem -> environment.findType(host).ifPresent(source -> environment.error(problem, source)));
            return;
        }
        final List<ComposeShellModel.Screens> sorted
            = screens.stream().sorted(Comparator.comparing(ComposeShellModel.Screens::entity)).toList();
        final String common
            = ComposeThemeEmitter.commonPackage(sorted.stream().map(ComposeShellModel.Screens::packageName).toList());
        final ComposeShellModel model = new ComposeShellModel(options.name(),
            new ComposeShellModel.Layout(common, common + ComposeStateGenerator.COMPOSE_SUBPACKAGE, offlinePackage),
            options.translations(), options.access(), options.androidPackage(), List.copyOf(clients), sorted);
        final ComposeShellGenerator generator = new ComposeShellGenerator(model);

        output.write(generator.composePackage(), ComposeShellGenerator.SERVICE_TABLE + ".kt",
            generator.render(ComposeShellGenerator.SERVICES_TEMPLATE));
        output.writeOnce(generator.composePackage(), generator.appName() + ".kt",
            generator.render(ComposeShellGenerator.APP_TEMPLATE));
        writeEntryPoints(output, generator, options, environment, host);
    }

    private static void writeEntryPoints(
        final KmpOutput output, final ComposeShellGenerator generator, final ComposeShellOptions options,
        final SourceEnvironment environment, final String host) {

        boolean unplaced = false;

        for (final EntryPoint entry: EntryPoint.values()) {

            if (!options.writes(entry.platform)) {

                continue;
            }
            final Scaffold file = scaffold(generator, entry);
            final Path root = entry.root(options.roots());

            if (root != null) {

                output.writeOnceAt(root, file);
            } else if (output.sourceSetRoot(entry.sourceSet) == null) {

                unplaced = true;
            } else {

                output.writeOnceInSourceSet(entry.sourceSet, file);
            }
        }

        if (unplaced) {

            environment.findType(host)
                .ifPresent(source -> environment.note("The application shell is on, but "
                    + KmpOutput.SCAFFOLD_OPTION
                    + " does not name a module's src/commonMain/kotlin, so an entry point with no source root of its "
                    + "own is not written. Name its module's root with "
                    + ComposeShellOptions.DESKTOP_OPTION
                    + ", "
                    + ComposeShellOptions.WEB_OPTION
                    + " or "
                    + ComposeShellOptions.IOS_OPTION
                    + ", leave the platform out with "
                    + ComposeShellOptions.PLATFORMS_OPTION
                    + ", or write it by hand.", source));
        }
        writeAndroid(output, generator, options);
    }

    private static Scaffold scaffold(final ComposeShellGenerator generator, final EntryPoint entry) {

        return new Scaffold(generator.entryPackage(), entry.file, generator.render(entry.template));
    }

    private static void writeAndroid(
        final KmpOutput output, final ComposeShellGenerator generator, final ComposeShellOptions options) {

        final Path root = options.roots().android();
        final String pack = options.androidPackage();

        if (root == null || pack == null || !options.writes(ComposeShellOptions.ANDROID)) {

            return;
        }
        final String name = options.name();

        output.writeOnceAt(root,
            new Scaffold(pack, "MainActivity.kt", generator.render(ComposeShellGenerator.ACTIVITY_TEMPLATE)));

        if (options.access().auth()) {

            output.writeOnceAt(root, new Scaffold(pack, name + "Application.kt",
                generator.render(ComposeShellGenerator.APPLICATION_TEMPLATE)));
        }

        if (options.access().redirect() != null) {

            output.writeOnceAt(root, new Scaffold(pack, ComposeShellGenerator.REDIRECT_FILE,
                generator.render(ComposeShellGenerator.REDIRECT_TEMPLATE)));
        }
    }

    /** The entry points written beside the shared module or into the module of their own. */
    private enum EntryPoint {

        /** The desktop window. */
        DESKTOP(ComposeShellOptions.DESKTOP, "jvmMain", "DesktopApp.kt", ComposeShellGenerator.DESKTOP_TEMPLATE),

        /** The browser page. */
        WEB(ComposeShellOptions.WEB, "wasmJsMain", "WebApp.kt", ComposeShellGenerator.WEB_TEMPLATE),

        /** The iOS view controller. */
        IOS(ComposeShellOptions.IOS, "iosMain", "IosApp.kt", ComposeShellGenerator.IOS_TEMPLATE);

        /** The platform name used by the options. */
        private final String platform;

        /** The sibling source set of the shared module the entry point goes to by default. */
        private final String sourceSet;

        /** The file name. */
        private final String file;

        /** The template. */
        private final String template;

        EntryPoint(final String platform, final String sourceSet, final String file, final String template) {

            this.platform = platform;
            this.sourceSet = sourceSet;
            this.file = file;
            this.template = template;
        }

        private @Nullable Path root(final ComposeShellOptions.Roots roots) {

            return switch (this) {

                case DESKTOP -> roots.desktop();
                case WEB -> roots.web();
                case IOS -> roots.ios();
            };
        }
    }
}
