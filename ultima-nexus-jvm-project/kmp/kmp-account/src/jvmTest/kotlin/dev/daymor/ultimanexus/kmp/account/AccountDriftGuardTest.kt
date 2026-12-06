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

package dev.daymor.ultimanexus.kmp.account

import java.io.File
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests the guards that read the repository rather than run code: the client's routes against the server's, and the
 * Android token libraries the build must never bring in.
 *
 * Gradle runs a module's tests from the module directory, which is where the paths below start.
 */
class AccountDriftGuardTest {

    private val module = File(".").absoluteFile.normalize()

    private val kmp = module.parentFile

    private val project = kmp.parentFile

    private val serverRoutes =
        File(
            project,
            "adapter/input/web/account/web-account/src/main/java/dev/daymor/ultimanexus/jvm/adapter/input/web/account/AccountRoutes.java",
        )

    private fun constants(source: String): Map<String, String> =
        Regex("""public static final String (\w+) = "(/[^"]*)";""")
            .findAll(source)
            .associate { match -> match.groupValues[1] to match.groupValues[2] }
            .filterKeys { name -> name != "ALL" }

    @Test
    fun shouldServeEveryRouteTheClientCallsAndCallEveryRouteTheServerServes() {
        assertTrue(serverRoutes.isFile, "the server's route list was not found at $serverRoutes")

        val server = constants(serverRoutes.readText())
        val client =
            AccountRoutes::class
                .java
                .declaredFields
                .filter { field -> field.type == String::class.java && Modifier.isStatic(field.modifiers) }
                .associate { field -> field.name to field.get(null) as String }

        assertTrue(server.isNotEmpty(), "no route constant was read from the server's list")
        assertEquals(server, client, "the client and the server disagree about the routes")
    }

    @Test
    fun shouldBuildNoModuleOnTheDeprecatedAndroidTokenLibrary() {
        val offenders =
            kmp.listFiles { entry -> entry.isDirectory }
                .orEmpty()
                .map { entry -> File(entry, "build.gradle.kts") }
                .filter { script -> script.isFile && "security-crypto" in script.readText() }
        val catalog = File(project.parentFile, "gradle/libs.versions.toml")

        assertTrue(offenders.isEmpty(), "androidx.security:security-crypto is deprecated; found in $offenders")
        assertTrue(catalog.isFile, "the version catalog was not found at $catalog")
        assertTrue(
            catalog.readLines().none { line -> "androidx.security" in line },
            "androidx.security:security-crypto has no further releases; tokens belong in the Android Keystore store",
        )
    }
}
