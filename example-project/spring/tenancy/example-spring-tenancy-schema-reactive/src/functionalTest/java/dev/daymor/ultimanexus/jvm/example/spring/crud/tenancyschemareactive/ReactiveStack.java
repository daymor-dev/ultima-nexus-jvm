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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemareactive;

/**
 * The test property that boots the functional tests on the reactive stack the application runs on.
 *
 * <p>
 * The functional-test classpath carries Spring MVC next to WebFlux (the framework's shared test fixtures), and the
 * tenancy configuration brings the servlet API. With both stacks present Spring Boot picks MVC and the test starts a
 * servlet server the application has no factory for, so every suite states the stack. The test bootstrapper reads
 * only the test's own inline properties to choose the context, which is why this cannot live in
 * {@code application.properties}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveStack {

    /** Boots the test context as a reactive web application. */
    static final String WEB_APPLICATION_TYPE = "spring.main.web-application-type=reactive";

    private ReactiveStack() {}
}
