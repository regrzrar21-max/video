package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.KurdishDialect
import com.example.model.SubtitleColorChoice
import com.example.model.SubtitleFontChoice
import com.example.model.SubtitlePosition
import com.example.model.SubtitleStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kurdisub_studio_prefs"
)

data class StudioPreferences(
    val style: SubtitleStyle = SubtitleStyle(),
    val dialect: KurdishDialect = KurdishDialect.SORANI
)

class SubtitleStyleStore(private val context: Context) {
    private object Keys {
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_SIZE = floatPreferencesKey("font_size")
        val POSITION = stringPreferencesKey("position")
        val COLOR_ID = stringPreferencesKey("color_id")
        val BG_OPACITY = floatPreferencesKey("bg_opacity")
        val SHOW_BG = booleanPreferencesKey("show_bg")
        val TEXT_OUTLINE = booleanPreferencesKey("text_outline")
        val DIALECT = stringPreferencesKey("dialect")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        val font = SubtitleFontChoice.entries.firstOrNull {
            it.id == prefs[Keys.FONT_ID]
        } ?: SubtitleFontChoice.VAZIRMATN
        val position = SubtitlePosition.entries.firstOrNull {
            it.name == prefs[Keys.POSITION]
        } ?: SubtitlePosition.BOTTOM
        val color = SubtitleColorChoice.entries.firstOrNull {
            it.id == prefs[Keys.COLOR_ID]
        } ?: SubtitleColorChoice.WHITE
        val dialect = KurdishDialect.entries.firstOrNull {
            it.id == prefs[Keys.DIALECT]
        } ?: KurdishDialect.SORANI

        StudioPreferences(
            style = SubtitleStyle(
                fontChoice = font,
                fontSizeSp = (prefs[Keys.FONT_SIZE] ?: 20f).coerceIn(14f, 34f),
                position = position,
                textColor = color,
                bgOpacity = (prefs[Keys.BG_OPACITY] ?: 0.72f).coerceIn(0f, 0.95f),
                showBackground = prefs[Keys.SHOW_BG] ?: true,
                textOutline = prefs[Keys.TEXT_OUTLINE] ?: true
            ),
            dialect = dialect
        )
    }

    suspend fun saveStyle(style: SubtitleStyle) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.FONT_ID] = style.fontChoice.id
            prefs[Keys.FONT_SIZE] = style.fontSizeSp
            prefs[Keys.POSITION] = style.position.name
            prefs[Keys.COLOR_ID] = style.textColor.id
            prefs[Keys.BG_OPACITY] = style.bgOpacity
            prefs[Keys.SHOW_BG] = style.showBackground
            prefs[Keys.TEXT_OUTLINE] = style.textOutline
        }
    }

    suspend fun saveDialect(dialect: KurdishDialect) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.DIALECT] = dialect.id
        }
    }
}
