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

package dev.daymor.ultimanexus.jvm.configuration.spring.cli;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.event.CliPrincipal;

/**
 * Configuration for the framework's command-line runtime.
 *
 * <p>
 * Bound from the {@code ultima-nexus.cli.*} namespace. Toggles whether the
 * framework registers the picocli factory and the one-shot command-line
 * runner that assembles the generated entity command groups. The runner
 * executes a command only when the application is started with command-line
 * arguments, so a web application started with none is unaffected.
 * </p>
 *
 * <p>
 * {@code exit-after-command} (default {@code true}) ends the application with the command's status once a command
 * has run; without it a command run on a web application would leave the server listening after the command.
 * </p>
 *
 * <p>
 * It also names the principal the generated commands write as. A command
 * line has no signed-in user, so its roles are configured here rather than
 * taken from an argument; they decide which restricted fields a command may
 * write. Unconfigured, the principal holds no role.
 * </p>
 *
 * {@snippet lang=properties :
 * # showing the defaults, then an operator allowed to write payroll fields
 * ultima-nexus.cli.enabled = true
 * ultima-nexus.cli.exit-after-command = true
 * ultima-nexus.cli.principal.name = payroll-operator
 * ultima-nexus.cli.principal.roles = PAYROLL
 * }
 *
 * @param  enabled          when {@code true} (the default), the framework's
 *                          command-line runtime is registered; set {@code false} to
 *                          disable it without removing the dependency.
 * @param  exitAfterCommand when {@code true} (the default), the application ends with the command's status once a
 *                          command has run.
 * @param  principal        the principal the generated commands write as.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties("ultima-nexus.cli")
public record CliProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("true") boolean exitAfterCommand,
    @DefaultValue Principal principal) {

    /**
     * The principal command-line writes are made as.
     *
     * @param  name  the name the principal is known by.
     * @param  roles the roles it holds; empty by default.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    public record Principal(@DefaultValue(CliPrincipal.ANONYMOUS_NAME) String name, @DefaultValue Set<String> roles) {

        /**
         * Canonical constructor copying the roles, so the configured set cannot
         * be changed through this record.
         *
         * @param name  the name the principal is known by.
         * @param roles the roles it holds.
         */
        public Principal {

            roles = Set.copyOf(roles);
        }

        /**
         * Returns the configured principal as the generated commands use it.
         *
         * @return the command-line principal.
         */
        public CliPrincipal toCliPrincipal() {

            return new CliPrincipal(name, roles);
        }
    }
}
