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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * What the application shell tests share: an emitter noted with one entity, an environment over a module directory,
 * and readers of what was written.
 *
 * <p>
 * The entity is {@code com.example.tickets.Ticket}; the module is a temporary directory laid out like a multiplatform
 * module, with the generated sources under {@code build/generated} and the scaffolds under
 * {@code src/commonMain/kotlin}.
 * </p>
 *
 * {@snippet :
 *
 * ComposeShellEmitter shell = ShellTestKit.emitter(false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ShellTestKit {

    /** The entity's package. */
    static final String PACKAGE = "com.example.tickets";

    /** The entity's simple name. */
    static final String ENTITY = "Ticket";

    /** The entity's qualified name. */
    static final String TICKET_TYPE = PACKAGE + ".Ticket";

    /** The package the offline bundle is written into. */
    static final String OFFLINE_PACKAGE = PACKAGE + ".frontend.compose";

    private ShellTestKit() {

        // Not instantiable
    }

    static ComposeShellEmitter emitter(final boolean offline) {

        final ComposeShellEmitter shell = new ComposeShellEmitter();

        shell.noteClient(PACKAGE, ENTITY);
        shell.noteScreens(new ComposeShellModel.Screens(PACKAGE, ENTITY, offline, false, false));
        return shell;
    }

    static FakeSourceEnvironment environment(final Path module, final Options options) {

        final FakeSourceEnvironment.Builder builder = FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, module.resolve("build/generated").toString())
            .withOption(KmpOutput.SCAFFOLD_OPTION, module.resolve("src/commonMain/kotlin").toString())
            .withType(FakeSourceType.of(TICKET_TYPE, SourceShape.RECORD, List.of(), List.of()));

        options.values().forEach(builder::withOption);
        return builder.build();
    }

    static String read(final Path module, final String name) throws IOException {

        try (Stream<Path> files = Files.walk(module)) {

            return Files.readString(files.filter(path -> path.getFileName().toString().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError(name + " was not written")));
        }
    }

    static List<String> files(final Path module) throws IOException {

        try (Stream<Path> files = Files.walk(module)) {

            return files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).sorted().toList();
        }
    }

    /**
     * The compiler arguments of one test.
     *
     * @param values the argument name to value map.
     */
    record Options(Map<String, String> values) {

        static Options of(final String... pairs) {

            final Map<String, String> values = new LinkedHashMap<>();

            for (int index = 0; index < pairs.length; index += 2) {

                values.put(pairs[index], pairs[index + 1]);
            }
            return new Options(values);
        }
    }
}
