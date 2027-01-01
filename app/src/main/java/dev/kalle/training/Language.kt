package dev.kalle.training

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** Keep app language separate from the device locale, user data and export formats. */
internal object AppLanguage {
    private val svenska = Locale.forLanguageTag("sv-SE")
    var swedish by mutableStateOf(false)
        private set
    val locale: Locale get() = if (swedish) svenska else Locale.UK

    private fun prefs(context: Context) = context.getSharedPreferences("interface", Context.MODE_PRIVATE)
    fun restore(tag: String?) { swedish = tag == "sv" }
    private fun savedTag(context: Context) = prefs(context).getString("language", null)
    fun load(context: Context) { restore(savedTag(context)) }
    fun choose(context: Context, useSwedish: Boolean) {
        if (swedish == useSwedish) return
        prefs(context).edit().putString("language", if (useSwedish) "sv" else "en").apply()
        swedish = useSwedish
    }
}

internal fun uiText(english: String, svenska: String): String = if (AppLanguage.swedish) svenska else english

/** Let Material use the same locale without recreating the activity or dropping edits. */
@Composable
internal fun LanguageContent(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = AppLanguage.locale
    val localized = remember(context, configuration, locale) {
        ContextThemeWrapper(context, 0).apply {
            applyOverrideConfiguration(Configuration(configuration).apply { setLocale(locale) })
        }
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
        content = content
    )
}

@Composable
private fun LanguageChoice(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(false to "English", true to "Svenska").forEach { (sv, label) ->
            val selected = AppLanguage.swedish == sv
            Row(
                Modifier.selectable(selected, role = Role.RadioButton) { AppLanguage.choose(context, sv) }
                    .heightIn(min = 48.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected, onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = Sky, unselectedColor = Quiet))
                Text(label, Modifier.padding(start = 8.dp), color = Ink, fontSize = 16.sp)
            }
        }
    }
}

@Composable
internal fun LanguageSetting(modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) uiText("Expanded", "Utökad") else uiText("Collapsed", "Minimerad") }
                .heightIn(min = 52.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(uiText("App language", "Appspråk"), Modifier.weight(1f), color = Ink, fontSize = 16.sp)
            if (!expanded) Text(uiText("English", "Svenska"), color = Quiet, fontSize = 15.sp)
            Spacer(Modifier.width(6.dp))
            Glyph(Mark.Go, Quiet, Modifier.size(18.dp).rotate(if (expanded) -90f else 90f))
        }
        if (expanded) LanguageChoice(Modifier.padding(horizontal = 12.dp))
    }
}

internal fun tabLabel(tab: String) = when (tab) {
    "Workouts" -> uiText(tab, "Pass")
    "Exercises" -> uiText(tab, "Övningar")
    "History" -> uiText(tab, "Historik")
    else -> tab
}

internal fun categoryLabel(value: String): String {
    if (!AppLanguage.swedish) return value
    return when (value) {
        "A–Z" -> "A–Ö"
        "Manual" -> "Manuell"
        "Body part" -> "Kroppsdel"
        "Dumbbell" -> "Hantel"
        "Barbell" -> "Skivstång"
        "Body weight" -> "Kroppsvikt"
        "Other" -> "Övrigt"
        "Chest" -> "Bröst"
        "Back" -> "Rygg"
        "Shoulders" -> "Axlar"
        "Arms" -> "Armar"
        "Legs" -> "Ben"
        "Core" -> "Bål"
        "In progress" -> "Pågår"
        "Completed" -> "Slutfört"
        "Partial" -> "Delvis genomfört"
        else -> value
    }
}

internal fun String.decimalLabel() = if (AppLanguage.swedish) replace('.', ',') else this

/** Match the comma on the numeric keypad without changing the saved or exported value. */
internal fun String.editorLabel() = replace('.', ',')

// Translate only unedited built-ins, including their historical snapshots. User names are literal.
private val defaultNames = classics().associate { it.id to it.name }
private val classicNames = listOf(
    "Bänkpress", "Knäböj", "Marklyft", "Militärpress", "Hantelrodd", "Bicepscurl",
    "Liggande tricepspress", "Sidolyft", "Chins", "Armhävning", "Utfall", "Plankan",
    "Benpress", "Latsdrag"
)

private fun exerciseLabel(id: String, name: String): String {
    if (!AppLanguage.swedish || defaultNames[id] != name) return name
    return classicNames.getOrNull(id.substringAfter("classic-").toInt()) ?: name
}

internal val Exercise.displayName get() = exerciseLabel(id, name)
internal val Occurrence.displayName get() = exerciseLabel(exerciseId, name)
