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

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationBuild;

/**
 * The compiler arguments of the application shell, read and checked.
 *
 * <p>
 * Every value is checked before it is used in generated source, because a value that reaches a Kotlin string or a file
 * path from a build argument is input like any other: the name must be a type name, the Android package a package
 * name, the Android root an absolute path, and the redirect a URI an app can register. A value that fails is reported
 * and nothing is written.
 * </p>
 *
 * {@snippet :
 *
 * ComposeShellOptions options = ComposeShellOptions.read(Map.of("ultimanexus.kmp.shell", "Tickets"));
 *
 * boolean usable = options.requested() && options.problems().isEmpty();
 * }
 *
 * @param  name           the application name, or {@code null} when the shell is not requested.
 * @param  access         whether the application is gated on an account session, and its registered redirect URI.
 * @param  roots          the Kotlin source roots of the platform application modules, each {@code null} when the
 *                        entry point is written beside the shared module instead.
 * @param  androidPackage the package of the Android classes, or {@code null}.
 * @param  translations   the qualified name of the generated translations object, or {@code null}.
 * @param  platforms      the platforms whose entry points are written; empty means desktop, web and iOS beside the
 *                        shared module, and Android when its root is named.
 * @param  problems       what is wrong with the arguments, empty when they can be used.
 * @author                Malcolm Rozé
 * @see                   ComposeShellEmitter
 * @since                 0.9.0
 */
record ComposeShellOptions(
    @Nullable String name, ComposeShellModel.Access access, Roots roots, @Nullable String androidPackage,
    @Nullable String translations, Set<String> platforms, List<String> problems) {

    /** The compiler argument that turns the shell on and names the application. */
    static final String NAME_OPTION = "ultimanexus.kmp.shell";

    /** The compiler argument that gates the application on an account session. */
    static final String AUTH_OPTION = "ultimanexus.kmp.shell.auth";

    /** The compiler argument naming the Android application module's Kotlin source root. */
    static final String ANDROID_OPTION = "ultimanexus.kmp.shell.android";

    /** The compiler argument naming the package of the Android classes. */
    static final String ANDROID_PACKAGE_OPTION = "ultimanexus.kmp.shell.android.package";

    /** The compiler argument naming the desktop application module's Kotlin source root. */
    static final String DESKTOP_OPTION = "ultimanexus.kmp.shell.desktop";

    /** The compiler argument naming the browser application module's Kotlin source root. */
    static final String WEB_OPTION = "ultimanexus.kmp.shell.web";

    /** The compiler argument naming the iOS application module's Kotlin source root. */
    static final String IOS_OPTION = "ultimanexus.kmp.shell.ios";

    /** The compiler argument listing the platforms whose entry points are written. */
    static final String PLATFORMS_OPTION = "ultimanexus.kmp.shell.platforms";

    /** The desktop platform. */
    static final String DESKTOP = "desktop";

    /** The browser platform. */
    static final String WEB = "web";

    /** The iOS platform. */
    static final String IOS = "ios";

    /** The Android platform. */
    static final String ANDROID = "android";

    /** The compiler argument naming the redirect URI registered for the application. */
    static final String REDIRECT_OPTION = "ultimanexus.kmp.shell.redirect";

    /** The end of the problem about a path that is not absolute. */
    private static final String ABSOLUTE = " must be an absolute path.";

    /** The end of the problem about a root for a platform the platforms option leaves out. */
    private static final String LEAVES_OUT = " leaves out.";

    /** A type name short enough for the Keystore alias the Android application derives from it. */
    private static final Pattern NAME = Pattern.compile("[A-Z][A-Za-z0-9]{0,39}");

    /** A dotted lower-case package name. */
    private static final Pattern PACKAGE = Pattern.compile("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+");

    /** An https link or a reverse-domain private-use scheme, each with a plain path. */
    private static final Pattern REDIRECT = Pattern.compile(
        "(https://[a-z0-9.-]+(:[0-9]{1,5})?/[A-Za-z0-9._~/-]+|[a-z][a-z0-9+.-]*\\.[a-z0-9+.-]+:/[A-Za-z0-9._~/-]+)");

    /**
     * Canonical constructor copying the problems.
     *
     * @param name           the application name.
     * @param access         whether the application is gated, and its registered redirect URI.
     * @param roots          the explicit source roots of the platform modules.
     * @param androidPackage the Android package.
     * @param translations   the translations object.
     * @param platforms      the platforms to write, empty for the default.
     * @param problems       what is wrong.
     */
    ComposeShellOptions {

        platforms = Set.copyOf(platforms);
        problems = List.copyOf(problems);
    }

    /**
     * Reads and checks the arguments.
     *
     * @param  options the compiler arguments.
     * @return         the options; {@link #requested()} is {@code false} when the shell was not asked for.
     */
    static ComposeShellOptions read(final Map<String, String> options) {

        final String name = value(options, NAME_OPTION);
        final Roots roots
            = new Roots(absolute(value(options, ANDROID_OPTION)), absolute(value(options, DESKTOP_OPTION)),
                absolute(value(options, WEB_OPTION)), absolute(value(options, IOS_OPTION)));
        final String androidPackage = value(options, ANDROID_PACKAGE_OPTION);
        final String redirect = value(options, REDIRECT_OPTION);
        final boolean auth = Boolean.parseBoolean(value(options, AUTH_OPTION));
        final Set<String> platforms = platforms(value(options, PLATFORMS_OPTION));
        final List<String> problems = new ArrayList<>();

        if (name != null) {

            check(problems, NAME.matcher(name).matches(),
                NAME_OPTION + " must be a type name such as Tickets, but was '" + name + "'.");
            checkRoots(problems, options, roots, platforms);
            checkAndroid(problems, value(options, ANDROID_OPTION), roots.android(), androidPackage);
            checkRedirect(problems, redirect, auth);
        }

        return new ComposeShellOptions(name, new ComposeShellModel.Access(auth, redirect), roots, androidPackage,
            translations(options), platforms, problems);
    }

    /**
     * Whether an entry point is written for a platform.
     *
     * @param  platform {@code desktop}, {@code web}, {@code ios} or {@code android}.
     * @return          {@code true} when the build asked for it, or by default when it is not left out.
     */
    boolean writes(final String platform) {

        if (!platforms.isEmpty()) {

            return platforms.contains(platform);
        }

        return !ANDROID.equals(platform) || roots.android() != null;
    }

    /**
     * Whether the build asked for the shell.
     *
     * @return {@code true} when the name argument is set.
     */
    boolean requested() {

        return name != null;
    }

    /**
     * The compiler arguments the shell reads.
     *
     * @return the argument names.
     */
    static Set<String> names() {

        return Set.of(NAME_OPTION, AUTH_OPTION, ANDROID_OPTION, ANDROID_PACKAGE_OPTION, REDIRECT_OPTION, DESKTOP_OPTION,
            WEB_OPTION, IOS_OPTION, PLATFORMS_OPTION);
    }

    private static Set<String> platforms(final @Nullable String raw) {

        if (raw == null) {

            return Set.of();
        }
        final Set<String> listed = new LinkedHashSet<>();

        for (final String item: raw.split(",")) {

            listed.add(item.strip().toLowerCase(Locale.ROOT));
        }
        return listed;
    }

    private static void checkRoots(
        final List<String> problems, final Map<String, String> options, final Roots roots,
        final Set<String> platforms) {

        for (final String platform: platforms) {

            check(problems, List.of(DESKTOP, WEB, IOS, ANDROID).contains(platform),
                PLATFORMS_OPTION + " lists desktop, web, ios and android, but named '" + platform + "'.");
        }
        check(problems, platforms.isEmpty() || !platforms.contains(ANDROID) || roots.android() != null,
            PLATFORMS_OPTION + " lists android, which needs " + ANDROID_OPTION + ".");
        checkRoot(problems, options, DESKTOP_OPTION, roots.desktop(), DESKTOP, platforms);
        checkRoot(problems, options, WEB_OPTION, roots.web(), WEB, platforms);
        checkRoot(problems, options, IOS_OPTION, roots.ios(), IOS, platforms);
        check(problems, platforms.isEmpty() || roots.android() == null || platforms.contains(ANDROID),
            ANDROID_OPTION + " names a root for android, which " + PLATFORMS_OPTION + LEAVES_OUT);
    }

    private static void checkRoot(
        final List<String> problems, final Map<String, String> options, final String option, final @Nullable Path root,
        final String platform, final Set<String> platforms) {

        if (value(options, option) == null) {

            return;
        }
        check(problems, root != null, option + ABSOLUTE);
        check(problems, platforms.isEmpty() || platforms.contains(platform),
            option + " names a root for " + platform + ", which " + PLATFORMS_OPTION + LEAVES_OUT);
    }

    private static void checkAndroid(
        final List<String> problems, final @Nullable String root, final @Nullable Path absolute,
        final @Nullable String androidPackage) {

        if (root != null) {

            check(problems, absolute != null, ANDROID_OPTION + ABSOLUTE);
            check(problems, androidPackage != null,
                ANDROID_OPTION + " needs " + ANDROID_PACKAGE_OPTION + ", the package of the Android classes.");
        }

        if (androidPackage != null) {

            check(problems, PACKAGE.matcher(androidPackage).matches(),
                ANDROID_PACKAGE_OPTION
                    + " must be a package name such as com.example.tickets, but was '"
                    + androidPackage
                    + "'.");
        }
    }

    private static
        void checkRedirect(final List<String> problems, final @Nullable String redirect, final boolean auth) {

        if (redirect == null) {

            return;
        }
        check(problems, REDIRECT.matcher(redirect).matches(),
            REDIRECT_OPTION
                + " must be an https link or a reverse-domain scheme with a path, such as "
                + "com.example.tickets:/oauth2redirect, but was '"
                + redirect
                + "'.");
        check(problems, auth, REDIRECT_OPTION + " only applies to a gated application: set " + AUTH_OPTION + "=true.");
    }

    private static void check(final List<String> problems, final boolean valid, final String message) {

        if (!valid) {

            problems.add(message);
        }
    }

    private static @Nullable Path absolute(final @Nullable String raw) {

        if (raw == null) {

            return null;
        }
        final Path path = parse(raw);

        if (path.isAbsolute()) {

            return path;
        }
        return null;
    }

    private static Path parse(final String raw) {

        try {

            return Path.of(raw);
        } catch (final InvalidPathException e) {

            return Path.of("");
        }
    }

    private static @Nullable String translations(final Map<String, String> options) {

        final String kotlinPackage = value(options, TranslationBuild.PACKAGE_OPTION);

        if (kotlinPackage == null) {

            return null;
        }
        return kotlinPackage + '.' + options.getOrDefault(TranslationBuild.NAME_OPTION, "Translations");
    }

    private static @Nullable String value(final Map<String, String> options, final String key) {

        final String raw = options.get(key);

        if (raw == null || raw.isBlank()) {

            return null;
        }
        return raw.trim();
    }

    /**
     * The Kotlin source roots of the platform application modules.
     *
     * @param android the Android application module's root, or {@code null}.
     * @param desktop the desktop application module's root, or {@code null} to write beside the shared module.
     * @param web     the browser application module's root, or {@code null} to write beside the shared module.
     * @param ios     the iOS application module's root, or {@code null} to write beside the shared module.
     */
    record Roots(@Nullable Path android, @Nullable Path desktop, @Nullable Path web, @Nullable Path ios) {}
}
