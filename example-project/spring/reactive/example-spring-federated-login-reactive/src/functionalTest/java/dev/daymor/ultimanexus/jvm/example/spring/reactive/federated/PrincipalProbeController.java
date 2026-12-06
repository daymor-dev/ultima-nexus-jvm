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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Reports who the framework's {@code SecurityContextAccessor} says is signed
 * in, from inside a reactive request.
 *
 * <p>
 * Exists because the name a federated sign-in establishes cannot be observed
 * from outside: the generated endpoints answer {@code 200} whether the session
 * is named after the application's account or after the provider's subject,
 * and only the first is right — row ownership, auditing and every other
 * consumer of the accessor record that name as the acting person.
 * </p>
 *
 * <p>
 * The accessor is read inside {@code fromCallable}: a reactive handler returns
 * its publisher before any work happens, so a value read in the method body
 * would be read outside the request's context.
 * </p>
 *
 * {@snippet :
 *
 * @Import(PrincipalProbeController.class)
 * class SomeFT {}
 * }
 *
 * @param  accessor The accessor the application wired.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@RestController
record PrincipalProbeController(SecurityContextAccessor accessor) {

    /**
     * The signed-in principal's identifier, or an empty body for nobody.
     *
     * @return The identifier.
     */
    // Mapped without the API prefix: the framework prepends it to every application REST controller.
    @GetMapping(value = "/principal-probe", produces = MediaType.TEXT_PLAIN_VALUE)
    Mono<String> probe() {

        return Mono.fromCallable(() -> accessor.currentPrincipal().map(Principal::id).orElse(""));
    }
}
