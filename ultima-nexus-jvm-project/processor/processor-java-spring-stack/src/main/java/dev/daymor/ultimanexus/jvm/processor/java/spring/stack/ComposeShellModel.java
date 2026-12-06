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

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * What the application shell is generated from.
 *
 * <p>
 * Plain facts the emitter collected while the round's entities were generated, so the Kotlin writer has no reason to
 * look at an entity again.
 * </p>
 *
 * {@snippet :
 *
 * ComposeShellModel model = new ComposeShellModel("Tickets",
 *     new ComposeShellModel.Layout("com.example", "com.example.frontend.compose", null),
 *     "com.example.i18n.Translations", new ComposeShellModel.Access(false, null), null,
 *     List.of("com.example.client.kmp.TicketClient"),
 *     List.of(new ComposeShellModel.Screens("com.example", "Ticket", true, false, false)));
 * }
 *
 * @param  name           the application name, a Kotlin type name prefix such as {@code Tickets}.
 * @param  layout         the packages the shell's files are written into.
 * @param  translations   the qualified name of the generated translations object, or {@code null} when the application
 *                        has none.
 * @param  access         whether the application is gated on a session, and the redirect it registered.
 * @param  androidPackage the package of the Android classes, or {@code null} when none are written.
 * @param  clients        the qualified names of every generated client, in a stable order.
 * @param  screens        the entities whose screens are mounted, in a stable order.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
record ComposeShellModel(
    String name, Layout layout, @Nullable String translations, Access access, @Nullable String androidPackage,
    List<String> clients, List<Screens> screens) {

    /**
     * Canonical constructor copying the lists.
     *
     * @param name           the application name.
     * @param layout         the packages of the shell's files.
     * @param translations   the translations object, or {@code null}.
     * @param access         how the application is gated.
     * @param androidPackage the Android package, or {@code null}.
     * @param clients        the clients.
     * @param screens        the entities with screens.
     */
    ComposeShellModel {

        clients = List.copyOf(clients);
        screens = List.copyOf(screens);
    }

    /**
     * Whether any mounted entity is offline, which decides whether the shell opens the offline bundle.
     *
     * @return {@code true} when one is.
     */
    boolean anyOffline() {

        return screens.stream().anyMatch(Screens::offline);
    }

    /**
     * Whether any mounted entity takes a file picker.
     *
     * @return {@code true} when one does.
     */
    boolean anyUploads() {

        return screens.stream().anyMatch(Screens::uploads);
    }

    /**
     * The packages the shell's files are written into.
     *
     * @param entry   the package of the platform entry points.
     * @param compose the package of the service table and the composition root.
     * @param offline the package the offline bundle is written into, or {@code null} when there is none; it differs
     *                from {@code compose} when the entities with an offline repository do not share the package of
     *                the entities with screens.
     */
    record Layout(String entry, String compose, @Nullable String offline) {}

    /**
     * How the application is gated.
     *
     * @param auth     whether the application is composed only while an account session is signed in.
     * @param redirect the redirect URI registered for a provider sign-in, or {@code null}.
     */
    record Access(boolean auth, @Nullable String redirect) {}

    /**
     * One entity whose screens the shell mounts.
     *
     * @param packageName   the entity's package.
     * @param entity        the entity's simple name.
     * @param offline       whether its state holder is built over an offline repository.
     * @param offlineClient whether that holder additionally takes the client, to reach attachments.
     * @param uploads       whether its graph takes a file picker.
     */
    record Screens(String packageName, String entity, boolean offline, boolean offlineClient, boolean uploads) {

        /**
         * The package of the entity's generated frontend.
         *
         * @return the compose package.
         */
        String composePackage() {

            return packageName + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
        }

        /**
         * The property of the offline bundle holding this entity's repository.
         *
         * @return the property name.
         */
        String property() {

            return ComposeOfflineDataGenerator.propertyName(entity);
        }
    }
}
