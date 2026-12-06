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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * Emits an entity's navigation destinations and the graph that mounts its
 * screens — the routing half of the generated frontend logic.
 *
 * <p>
 * Destinations are generated <em>per entity</em> rather than shared, because
 * type-safe routing keys a destination by its type: one shared {@code List}
 * object would make every entity's list screen the same destination, so two
 * entities could never both appear in one graph. Each is
 * {@code @Serializable}, which is what makes a route a compile-checked object
 * rather than a formatted path string.
 * </p>
 *
 * <p>
 * The graph is emitted as an extension on the navigation builder rather than as
 * a whole {@code NavHost}. An application composes as many entity graphs as it
 * has entities, and chooses its own start destination and its own shell —
 * neither of which the generator can know.
 * </p>
 *
 * {@snippet :
 * ComposeNavigationGenerator generator = new ComposeNavigationGenerator(metadata, storeFiles);
 *
 * output.write(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
public final class ComposeNavigationGenerator {

    /** Suffix of the generated destination holder. */
    public static final String ROUTES_SUFFIX = "Routes";

    /** Suffix of the generated graph-building extension function. */
    public static final String GRAPH_SUFFIX = "Graph";

    /** The whole navigation file: destinations, then the graph mounting the screens. */
    private static final String TEMPLATE
        = """
          package {package}

          import androidx.compose.runtime.Composable
          import androidx.navigation.NavGraphBuilder
          import androidx.navigation.NavHostController
          import androidx.navigation.compose.composable
          import androidx.navigation.toRoute
          import kotlinx.serialization.Serializable
          {attachmentImports}import {runtime}.EntityDestination
          import {runtime}.ViewerRoles

          /**
           * The `{entity}` destinations.
           *
           * Do not edit; regenerated on every build.
           */
          public object {entity}Routes {

              /** The list screen — this family's start destination. */
              @Serializable
              public data object List : EntityDestination

              /**
               * The detail screen.
               *
               * @property id the record to show, as it travels on the wire.
               */
              @Serializable
              public data class Detail(val id: String) : EntityDestination
          {formRoute}}

          /**
           * Mounts the `{entity}` screens into a navigation graph.
           *
           * Call it from your own `NavHost` alongside every other entity graph; the
           * application owns the host, the start destination, and the shell around it.
           *
           * Do not edit; regenerated on every build.
           */
          public fun NavGraphBuilder.{entity}Graph(
              navController: NavHostController,
              state: {entity}ScreenState,
              viewer: ViewerRoles = ViewerRoles.unrestricted(),
          {attachmentParameters}) {
              composable<{entity}Routes.List> {
                  {entity}ListScreen(
                      state = state,
                      onOpen = { id -> navController.navigate({entity}Routes.Detail(id)) },
                      onCreate = { navController.navigate({entity}Routes.Form{emptyForm}) },
                      onBack = backOrNull(navController),
                      viewer = viewer,
                  )
              }
              composable<{entity}Routes.Detail> { entry ->
                  {entity}DetailScreen(
                      state = state,
                      id = entry.toRoute<{entity}Routes.Detail>().id,
          {onEditWiring}            onBack = { navController.popBackStack() },
                      viewer = viewer,
          {attachmentArguments}        )
              }
              composable<{entity}Routes.Form> {{formEntry}
                  {entity}FormScreen(
                      state = state,
          {formIdWiring}            onDone = { navController.popBackStack() },
                      onBack = backOrNull(navController),
          {formViewerWiring}        )
              }
          }

          /**
           * The way back, or nothing when this graph is the host's start destination.
           *
           * A list reached from a hub needs a way back to that hub exactly as much as a detail
           * screen does — and on a platform with no system Back, a screen without one is a
           * one-way door. A screen that IS the start destination has nowhere to go, so it gets
           * no control rather than a dead one.
           */
          private fun backOrNull(navController: NavHostController): (() -> Unit)? =
              if (navController.previousBackStackEntry == null) null else {
                  { navController.popBackStack() }
              }
          """;

    /** The form destination able to name a record, for an entity exposing an update. */
    private static final String EDITABLE_FORM_ROUTE
        = """

              /**
               * The create-and-edit form.
               *
               * @property id the record to edit, or `null` to create a new one.
               */
              @Serializable
              public data class Form(val id: String? = null) : EntityDestination
          """;

    /** The create-only form destination, for an entity exposing no update. */
    private static final String CREATE_ONLY_FORM_ROUTE = """

                                                             /** The create form. */
                                                             @Serializable
                                                             public data object Form : EntityDestination
                                                         """;

    /** Routes the detail screen's edit action to the form, when the entity exposes an update. */
    private static final String ON_EDIT_WIRING
        = "            onEdit = { editedId -> navController.navigate({entity}Routes.Form(editedId)) },\n";

    /** Hands the form the record named by its route, when the entity exposes an update. */
    private static final String FORM_ID_WIRING = "            id = entry.toRoute<{entity}Routes.Form>().id,\n";

    /**
     * The attachment parameters the graph accepts and passes on.
     *
     * <p>
     * Declared here and not only on the screens because the graph is what an
     * application mounts: a screen parameter the graph does not forward is
     * unreachable through the documented way to use it. Both have defaults, so
     * omitting them compiles -- which is exactly why the omission has to be
     * prevented here rather than discovered by a consumer.
     * </p>
     */
    private static final String ATTACHMENT_PARAMETERS = """
                                                            picker: FilePicker? = null,
                                                            onOpenFile: (KmpStoredFile) -> Unit = {},
                                                        """;

    /** The attachment arguments, forwarded to the detail screen that renders them. */
    private static final String ATTACHMENT_ARGUMENTS
        = "                picker = picker,\n                onOpenFile = onOpenFile,\n";

    /** The attachment imports the graph's own signature needs. */
    private static final String ATTACHMENT_IMPORTS = """
                                                     import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
                                                     import dev.daymor.ultimanexus.kmp.frontend.FilePicker
                                                     """;

    /** The entity the navigation is generated for. */
    private final EntityMetadata metadata;

    /** Whether the screens list attachments, which decides the attachment hand-over. */
    private final boolean stores;

    /**
     * Creates a generator for an entity's navigation graph.
     *
     * @param metadata   the entity the navigation is generated for.
     * @param storeFiles the entity's attachments.
     */
    public ComposeNavigationGenerator(final EntityMetadata metadata, final StoreFileConfigs storeFiles) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.stores = ComposeAttachments.of(metadata.entitySimpleName(), storeFiles).uploads();
    }

    /**
     * Returns the package the generated navigation is emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return metadata.packageName() + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + ROUTES_SUFFIX + ".kt";
    }

    /**
     * Renders the destinations and the graph mounting the entity's screens.
     *
     * <p>
     * The form destination carries a record identity only when the entity's
     * operation set exposes an update — type-safe routing is what lets "open
     * the form for this record" exist at all, so the route's shape has to
     * match what the screens can actually do.
     * </p>
     *
     * @return the generated Kotlin source.
     */
    public String generate() {

        final boolean editable = metadata.operations().hasUpdateById();

        // The gated fragments are substituted before {entity}, because they carry {entity} tokens
        // of their own that the final pass resolves.
        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        return TEMPLATE
            .replace("{formRoute}", GeneratedFragments.either(editable, EDITABLE_FORM_ROUTE, CREATE_ONLY_FORM_ROUTE))
            .replace("{emptyForm}", GeneratedFragments.onlyIf(editable, "()"))
            .replace("{onEditWiring}", GeneratedFragments.onlyIf(editable, ON_EDIT_WIRING))
            .replace("{formEntry}", GeneratedFragments.onlyIf(editable, " entry ->"))
            .replace("{attachmentParameters}", GeneratedFragments.onlyIf(stores, ATTACHMENT_PARAMETERS))
            .replace("{attachmentArguments}", GeneratedFragments.onlyIf(stores, ATTACHMENT_ARGUMENTS))
            .replace("{attachmentImports}", GeneratedFragments.onlyIf(stores, ATTACHMENT_IMPORTS))
            .replace("{formIdWiring}", GeneratedFragments.onlyIf(editable, FORM_ID_WIRING))
            .replace("{formViewerWiring}", ComposeOwnership.formViewerWiring(metadata))
            .replace("{package}", packageName())
            .replace("{runtime}", ComposeStateGenerator.RUNTIME_PACKAGE)
            .replace("{entity}", metadata.entitySimpleName());
    }
}
