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

package dev.daymor.ultimanexus.kmp.frontend

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps preferences in the app's own shared preferences.
 *
 * `SharedPreferences` rather than a file, because it is the mechanism Android backs up and clears with the app, and an
 * interface preference is exactly what it is for.
 *
 * Reads and writes move off the main thread: `SharedPreferences` reads from disk on first access, and doing that during
 * composition is the stall StrictMode exists to catch.
 *
 * @param context the application context, never an activity — this outlives one.
 * @param name the preference file's name.
 * @see PreferenceStore
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class AndroidPreferenceStore(context: Context, name: String = PREFERENCES_NAME) : PreferenceStore {

    private val preferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override suspend fun read(key: String): String? = withContext(Dispatchers.IO) { preferences.getString(key, null) }

    override suspend fun write(key: String, value: String) {
        withContext(Dispatchers.IO) { preferences.edit().putString(key, value).apply() }
    }

    private companion object {

        /** The preference file's name when none is given. */
        const val PREFERENCES_NAME = "ultima-nexus.preferences"
    }
}
