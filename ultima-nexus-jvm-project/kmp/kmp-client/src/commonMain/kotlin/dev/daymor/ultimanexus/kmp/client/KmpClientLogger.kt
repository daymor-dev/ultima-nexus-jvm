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

package dev.daymor.ultimanexus.kmp.client

/**
 * Where a client's request and response lines go.
 *
 * Declared here rather than reusing the HTTP library's own logger so an application writes against the framework's
 * contract and the transport stays replaceable. Each target routes it to what that platform reads — `Log.d` on Android,
 * `NSLog` on iOS, `println` on a desktop JVM.
 *
 * ```kotlin
 * val logger = KmpClientLogger { message -> Log.d("api", message) }
 * ```
 */
public fun interface KmpClientLogger {

    /**
     * Records one line.
     *
     * @param message the line to record.
     */
    public fun log(message: String)
}

/**
 * How much of a call is logged.
 *
 * A default of [HEADERS] is what makes a failing call diagnosable — it shows the method, the URL, the status, and
 * whether a credential travelled — without putting request and response bodies in a log, which on a mobile device is
 * where personal data would end up.
 */
public enum class KmpClientLogLevel {

    /** Nothing. */
    NONE,

    /** The method, URL, and status of each call. */
    INFO,

    /** [INFO], plus the headers of each call. */
    HEADERS,

    /** [HEADERS], plus request and response bodies. Diagnostic use only. */
    BODY,
}
