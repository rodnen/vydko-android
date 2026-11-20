package com.rodnen.vydko.core

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** Текст, який можна розв'язати в рядок пізніше (у Compose або з Context). */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plain(val value: String) : UiText

    fun asString(context: Context): String = when (this) {
        is Res -> context.getString(id, *args.toTypedArray())
        is Plain -> value
    }

    @Composable
    fun asString(): String = when (this) {
        is Res -> stringResource(id, *args.toTypedArray())
        is Plain -> value
    }

    companion object {
        fun res(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
        fun plain(value: String): UiText = Plain(value)
    }
}

/** Помилка мережі/API, придатна для показу користувачу. [url] — сторінка, яку можна відкрити вручну. */
open class ApiException(val text: UiText, val url: String? = null, cause: Throwable? = null) :
    Exception((text as? UiText.Plain)?.value ?: text.toString(), cause)
