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

/**
 * Fills the placeholders of a message.
 *
 * The same syntax the server's `java.text.MessageFormat` reads, restricted to what a bundle shared by both can say
 * without surprise: `{0}`, `{1}`, ... stand for the arguments, `''` is one apostrophe, and a run between single
 * apostrophes is literal text, so `'{'0'}'` prints `{0}`. Typed placeholders such as `{0,number}` are not supported;
 * the generator's key check refuses a message that uses one, so it never reaches a device.
 *
 * Arguments are written with `toString()`. A number that must read as `1 234` in French and `1,234` in English is
 * formatted by the caller and passed as text, because no formatter is common to every target.
 *
 * Total on purpose: a placeholder with no argument is left as written rather than throwing, since a screen that crashes
 * over a mistranslated sentence is a worse failure than the sentence.
 *
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public object MessageTemplate {

    private const val QUOTE = '\''
    private const val OPEN = '{'
    private const val CLOSE = '}'

    /**
     * The message with its placeholders filled.
     *
     * @param template the message as written in the bundle.
     * @param args the arguments, by position.
     * @return the text to show.
     */
    public fun format(template: String, vararg args: Any?): String {
        val out = StringBuilder(template.length + ARGUMENT_ROOM)
        var index = 0
        var quoted = false

        while (index < template.length) {
            val current = template[index]

            when {
                current == QUOTE && template.getOrNull(index + 1) == QUOTE -> {
                    out.append(QUOTE)
                    index += 2
                }
                current == QUOTE -> {
                    quoted = !quoted
                    index++
                }
                current == OPEN && !quoted -> index = placeholder(template, index, args, out)
                else -> {
                    out.append(current)
                    index++
                }
            }
        }

        return out.toString()
    }

    /** Appends the argument a placeholder at [start] names, or the placeholder as written; returns where to resume. */
    private fun placeholder(template: String, start: Int, args: Array<out Any?>, out: StringBuilder): Int {
        val end = template.indexOf(CLOSE, start)
        val position = if (end < 0) null else template.substring(start + 1, end).toIntOrNull()

        if (end < 0 || position == null || position < 0 || position >= args.size) {
            out.append(OPEN)

            return start + 1
        }
        out.append(args[position].toString())

        return end + 1
    }

    private const val ARGUMENT_ROOM = 16
}
