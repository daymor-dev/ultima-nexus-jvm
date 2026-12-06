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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecatedApi;

/**
 * Hand-written controller exercising the per-method
 * {@code @DeprecatedApi} surface: one endpoint advertises a sunset
 * window, the sibling endpoint stays current. The functional test
 * locks the per-method routing in by asserting only the deprecated
 * endpoint carries the three RFC headers.
 *
 * <p>
 * This is a customized-example showcase because the per-method
 * {@code @DeprecatedApi} header behaviour needs a hand-written
 * {@code @RestController} — the code generator never emits a
 * controller with method-level deprecation, so it cannot live in
 * the pure annotation example.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("/per-method-deprecation")
public class PerMethodDeprecationController {

    /**
     * Endpoint advertised as deprecated via a method-level
     * {@code @DeprecatedApi}.
     *
     * @return     a short marker payload.
     * @deprecated replaced by the v2 legacy endpoint at
     *             {@code https://api.example.com/v2/per-method-deprecation/legacy};
     *             scheduled for removal after the sunset date.
     */
    @Deprecated(since = "2026-06-01", forRemoval = true)
    @DeprecatedApi(
        deprecatedSince = "2026-06-01",
        sunsetAt = "2026-12-31",
        replacedBy = "https://api.example.com/v2/per-method-deprecation/legacy")
    @GetMapping("/legacy")
    public String legacy() {

        return "legacy";
    }

    /**
     * Sibling endpoint without any deprecation annotation — the
     * functional test asserts none of the three headers fire here.
     *
     * @return a short marker payload.
     */
    @GetMapping("/current")
    public String current() {

        return "current";
    }
}
