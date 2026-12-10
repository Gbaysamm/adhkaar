package org.adhkaar.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * A number in the app's language, the way its strings write numbers (Arabic-Indic digits in
 * Arabic, say), so a number drawn on its own matches the sentences around it.
 */
@Composable
@ReadOnlyComposable
fun digits(n: Int): String = digits(n, LocalConfiguration.current.locales[0])

fun digits(n: Int, locale: Locale): String = String.format(locale, "%d", n)

/** The app's language now, for numbers drawn on a canvas (where composables can't be read). */
@Composable
@ReadOnlyComposable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]
