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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Writes the Kotlin of the application shell from its templates: the service table, the composition root and the entry
 * point of each platform.
 *
 * <p>
 * The service table is regenerated on every build because it holds nothing to edit. The composition root and the entry
 * points are scaffolds, written once and then the application's, so they are plain readable Kotlin over the
 * {@code kmp-shell} runtime rather than anything that must stay in step with this generator.
 * </p>
 *
 * {@snippet :
 *
 * ComposeShellGenerator generator = new ComposeShellGenerator(model);
 *
 * String root = generator.render(ComposeShellGenerator.APP_TEMPLATE);
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeShellEmitter
 * @since  0.9.0
 */
final class ComposeShellGenerator {

    /** The service table's file and object name. */
    static final String SERVICE_TABLE = "AppServices";

    /** The template of the service table. */
    static final String SERVICES_TEMPLATE = "services.kt.tpl";

    /** The template of the composition root. */
    static final String APP_TEMPLATE = "app.kt.tpl";

    /** The template of the desktop entry point. */
    static final String DESKTOP_TEMPLATE = "desktop.kt.tpl";

    /** The template of the browser entry point. */
    static final String WEB_TEMPLATE = "web.kt.tpl";

    /** The template of the iOS entry point. */
    static final String IOS_TEMPLATE = "ios.kt.tpl";

    /** The template of the Android activity. */
    static final String ACTIVITY_TEMPLATE = "activity.kt.tpl";

    /** The template of the Android application class. */
    static final String APPLICATION_TEMPLATE = "application.kt.tpl";

    /** The template of the Android redirect activity. */
    static final String REDIRECT_TEMPLATE = "redirect.kt.tpl";

    /** The file name of the Android redirect activity. */
    static final String REDIRECT_FILE = "AuthRedirectActivity.kt";

    /** The suffix of a state holder variable. */
    private static final String STATE_SUFFIX = "State";

    /** The start of a state holder declaration. */
    private static final String VAL = "    val ";

    /** The start of the remembered creation. */
    private static final String REMEMBER = "        remember(";

    /** The rest of the remember call head. */
    private static final String SCOPE_OPEN = ", scope) { ";

    /** The longest line the formatter keeps on one line. */
    private static final int MAX_LINE = 120;

    /** The flag of a gated application. */
    private static final String FLAG_AUTH = "auth";

    /** The flag of an application with offline data. */
    private static final String FLAG_OFFLINE = "offline";

    /** The key of the registered redirect URI. */
    private static final String FLAG_REDIRECT = "redirect";

    /** The key of the compose package of an entity. */
    private static final String KEY_COMPOSE_PACKAGE = "composePackage";

    /** The key of the compose package of the application. */
    private static final String COMPOSE = "compose";

    /** The key of an entity name. */
    private static final String KEY_ENTITY = "entity";

    /** The key of a package. */
    private static final String KEY_PACKAGE = "package";

    /** What to write. */
    private final ComposeShellModel model;

    /** The package of the service table and the composition root. */
    private final String composeName;

    /**
     * Creates a generator.
     *
     * @param model what to write.
     */
    ComposeShellGenerator(final ComposeShellModel model) {

        this.model = Objects.requireNonNull(model, "model");
        this.composeName = model.layout().compose();
    }

    /**
     * The package of the service table and the composition root.
     *
     * @return the package.
     */
    String composePackage() {

        return composeName;
    }

    /**
     * The package of the platform entry points.
     *
     * @return the common package of the mounted entities.
     */
    String entryPackage() {

        return model.layout().entry();
    }

    /**
     * The name of the composition root.
     *
     * @return {@code <Name>App}.
     */
    String appName() {

        return model.name() + "App";
    }

    /**
     * Renders one template of the shell.
     *
     * @param  template the template's file name, one of the constants of this class.
     * @return          the Kotlin source.
     */
    String render(final String template) {

        return ShellTemplate.render(template, common());
    }

    private Map<String, Object> common() {

        final Map<String, Object> values = new HashMap<>();
        final boolean auth = model.access().auth();
        final boolean offline = model.anyOffline();
        final boolean translated = model.translations() != null;

        values.put("name", model.name());
        values.put("app", appName());
        values.put(KEY_PACKAGE, model.layout().entry());
        values.put(COMPOSE, composeName);
        values.put("store", model.name().toLowerCase(Locale.ROOT));
        values.put("androidPackage", Objects.toString(model.androidPackage(), ""));
        values.put("translations", Objects.toString(model.translations(), ""));
        values.put(FLAG_REDIRECT, Objects.toString(model.access().redirect(), ""));
        values.put(FLAG_AUTH, auth);
        values.put("open", !auth);
        values.put(FLAG_OFFLINE, offline);
        values.put("authOffline", auth && offline);
        values.put("offlineAuth", auth && offline);
        values.put("uploads", model.anyUploads());
        values.put("translated", translated);
        values.put("untranslated", !translated);
        values.put("offlinePackage", Objects.toString(model.layout().offline(), composeName));
        values.put("offlineForeign", offline && !composeName.equals(model.layout().offline()));
        values.put("redirecting", model.access().redirect() != null);
        values.put("credentials", credentials(auth));
        values.put("gateText", gateText(auth));
        values.put("first", model.screens().getFirst().entity());
        values.put("screens", screens());
        values.put("clients", clients());
        return values;
    }

    private List<Object> clients() {

        final List<Object> items = new ArrayList<>();

        for (final String client: model.clients()) {

            items.add(Map.of("type", client, "simple", client.substring(client.lastIndexOf('.') + 1)));
        }
        return items;
    }

    private static String credentials(final boolean auth) {

        if (auth) {

            return ", credentials = session.credentials";
        }
        return "";
    }

    private static String gateText(final boolean auth) {

        if (auth) {

            return "The application is composed only while the session is signed in.";
        }
        return "The application is shown to everybody.";
    }

    private List<Object> screens() {

        final List<Object> items = new ArrayList<>();

        for (final ComposeShellModel.Screens screens: model.screens()) {

            items.add(item(screens, composeName));
        }
        return items;
    }

    private static Map<String, Object> item(final ComposeShellModel.Screens screens, final String composeName) {

        final Map<String, Object> item = new HashMap<>();
        final String entity = screens.entity();

        item.put(KEY_ENTITY, entity);
        item.put(KEY_PACKAGE, screens.packageName());
        item.put(KEY_COMPOSE_PACKAGE, screens.composePackage());
        item.put("variable", ComposeOfflineDataGenerator.propertyName(entity) + STATE_SUFFIX);
        item.put("key", key(screens));
        item.put("arguments", arguments(screens));
        item.put("graphPicker", picker(screens));
        item.put("foreign", !screens.composePackage().equals(composeName));
        item.put("state", state(screens));
        return item;
    }

    private static String state(final ComposeShellModel.Screens screens) {

        final String variable = ComposeOfflineDataGenerator.propertyName(screens.entity()) + STATE_SUFFIX;
        final String head = VAL + variable + " =\n";
        final String create = screens.entity() + "ScreenState(" + arguments(screens) + "scope = scope)";
        final String line = REMEMBER + key(screens) + SCOPE_OPEN + create + " }";

        final String single = VAL + variable + " = remember(" + key(screens) + SCOPE_OPEN + create + " }";

        if (single.length() <= MAX_LINE) {

            return single;
        }

        if (line.length() <= MAX_LINE) {

            return head + line;
        }
        return head + REMEMBER + key(screens) + ", scope) {\n            " + create + "\n        }";
    }

    private static String key(final ComposeShellModel.Screens screens) {

        if (screens.offline()) {

            return FLAG_OFFLINE;
        }
        return "transport";
    }

    private static String picker(final ComposeShellModel.Screens screens) {

        if (screens.uploads()) {

            return ", picker = picker";
        }
        return "";
    }

    private static String arguments(final ComposeShellModel.Screens screens) {

        final String client = "client = " + screens.entity() + "Client(transport), ";

        if (!screens.offline()) {

            return client;
        }
        final String repository = "repository = offline." + screens.property() + ", ";

        if (screens.offlineClient()) {

            return repository + client;
        }
        return repository;
    }
}
