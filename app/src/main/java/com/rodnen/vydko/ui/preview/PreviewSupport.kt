package com.rodnen.vydko.ui.preview

import android.content.res.Configuration.UI_MODE_NIGHT_NO
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.VydkoTheme

/**
 * Кілька конфігурацій одразу: світла/темна тема × українська/англійська.
 * Використання: `@ThemePreviews @Composable private fun FooPreview() = VydkoPreview { Foo() }`.
 */
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(name = "Світла · uk", group = "theme", locale = "uk", uiMode = UI_MODE_NIGHT_NO)
@Preview(name = "Темна · uk", group = "theme", locale = "uk", uiMode = UI_MODE_NIGHT_YES)
@Preview(name = "Світла · en", group = "theme", locale = "en", uiMode = UI_MODE_NIGHT_NO)
@Preview(name = "Темна · en", group = "theme", locale = "en", uiMode = UI_MODE_NIGHT_YES)
annotation class ThemePreviews

/** Повноекранні прев'ю (розмір ~Pixel 7), лише дві теми, українською. */
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(
    name = "Світла", group = "screen", locale = "uk",
    uiMode = UI_MODE_NIGHT_NO, device = "spec:width=411dp,height=891dp"
)
@Preview(
    name = "Темна", group = "screen", locale = "uk",
    uiMode = UI_MODE_NIGHT_YES, device = "spec:width=411dp,height=891dp"
)
annotation class ScreenPreviews

/**
 * Обгортка для прев'ю: застосунковий [VydkoTheme] + «сцена» як фон
 * (у застосунку фон малює AppRoot у MainActivity).
 * Тема береться з `uiMode` прев'ю, бо VydkoTheme використовує isSystemInDarkTheme().
 */
@Composable
fun VydkoPreview(fillScreen: Boolean = false, content: @Composable () -> Unit) {
    VydkoTheme {
        Box(
            Modifier
                // Компоненти в застосунку розтягуються на ширину екрана — імітуємо це в прев'ю.
                .then(if (fillScreen) Modifier.fillMaxSize() else Modifier.width(411.dp))
                .background(Vydko.colors.scene)
                .then(if (fillScreen) Modifier else Modifier.padding(12.dp))
        ) { content() }
    }
}
