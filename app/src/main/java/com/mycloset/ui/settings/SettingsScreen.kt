package com.mycloset.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mycloset.BuildConfig
import com.mycloset.R
import com.mycloset.data.AppLanguage
import com.mycloset.data.AppLocale
import com.mycloset.data.AppSettings
import com.mycloset.data.OutfitRepository
import com.mycloset.data.PlaceRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.TempUnit
import com.mycloset.data.ThemeMode
import com.mycloset.data.WeatherRepository
import com.mycloset.data.model.Place
import com.mycloset.data.model.Tag
import com.mycloset.ui.components.ClosetChip
import com.mycloset.ui.components.FieldLabel
import com.mycloset.ui.components.LocalSnackbar
import com.mycloset.ui.components.ScreenHeader
import com.mycloset.ui.components.SectionCard
import com.mycloset.ui.components.SoftIconButton
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.editor.TagNameDialog
import com.mycloset.ui.places.PlacesSheet
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import com.mycloset.ui.theme.OceanColors
import com.mycloset.ui.theme.WineColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val tags: List<Tag> = emptyList(),
    val usage: Map<Long, Int> = emptyMap(),
    val places: List<Place> = emptyList(),
) {
    val activePlace: Place? get() = places.firstOrNull { it.id == settings.activePlaceId } ?: places.firstOrNull()
}

class SettingsViewModel(
    private val repo: OutfitRepository,
    private val settings: SettingsRepository,
    private val weather: WeatherRepository,
    places: PlaceRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> =
        combine(settings.settings, repo.tags, repo.tagUsage, places.places) { s, t, u, p ->
            SettingsUiState(s, t, u, p)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(settings.settings.value))

    fun setTheme(mode: ThemeMode) = settings.setTheme(mode)
    fun setUnit(unit: TempUnit) = settings.setUnit(unit)

    fun setWeather(enabled: Boolean) {
        settings.setWeatherEnabled(enabled)
        weather.refresh(force = enabled)
    }

    fun addTag(name: String) {
        viewModelScope.launch { repo.createTag(name) }
    }

    suspend fun renameTag(id: Long, name: String): Boolean = repo.renameTag(id, name)

    fun deleteTag(id: Long) {
        viewModelScope.launch { repo.deleteTag(id) }
    }
}

@Composable
fun SettingsScreen() {
    val vm = closetViewModel { c, _ -> SettingsViewModel(c.outfits, c.settings, c.weather, c.places) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    val context = LocalContext.current
    val activity = LocalActivity.current
    val s = state.settings

    var showLanguage by rememberSaveable { mutableStateOf(false) }
    var showTags by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var showPlaces by rememberSaveable { mutableStateOf(false) }
    val language = remember { AppLocale.current(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        ScreenHeader(stringResource(R.string.settings_eyebrow), stringResource(R.string.settings_title))

        Spacer(Modifier.height(24.dp))
        FieldLabel(stringResource(R.string.settings_appearance))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeTile(ThemeMode.SYSTEM, s.theme == ThemeMode.SYSTEM, Modifier.weight(1f)) { vm.setTheme(ThemeMode.SYSTEM) }
            ThemeTile(ThemeMode.WINE, s.theme == ThemeMode.WINE, Modifier.weight(1f)) { vm.setTheme(ThemeMode.WINE) }
            ThemeTile(ThemeMode.OCEAN, s.theme == ThemeMode.OCEAN, Modifier.weight(1f)) { vm.setTheme(ThemeMode.OCEAN) }
        }

        Spacer(Modifier.height(24.dp))
        FieldLabel(stringResource(R.string.settings_general))
        SectionCard(padding = 0.dp) {
            SettingRow(
                Icons.Rounded.Translate,
                stringResource(R.string.settings_language),
                onClick = { showLanguage = true },
            ) {
                Value(language.label())
            }
            Divider()
            SettingRow(
                Icons.Rounded.CloudQueue,
                stringResource(R.string.settings_weather),
                subtitle = stringResource(R.string.settings_weather_body),
                onClick = {
                    vm.setWeather(!s.weatherEnabled)
                    if (!s.weatherEnabled && state.places.isEmpty()) showPlaces = true
                },
            ) {
                Switch(
                    checked = s.weatherEnabled,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.fab,
                        checkedThumbColor = c.onFab,
                        checkedBorderColor = c.fab,
                        uncheckedTrackColor = c.soft,
                        uncheckedThumbColor = c.text3,
                        uncheckedBorderColor = c.line,
                    ),
                )
            }
            Divider()
            SettingRow(
                Icons.Rounded.Place,
                stringResource(R.string.settings_places),
                subtitle = state.activePlace?.name ?: stringResource(R.string.settings_places_none),
                onClick = { showPlaces = true },
            ) { Chevron() }
            Divider()
            SettingRow(Icons.Rounded.Thermostat, stringResource(R.string.settings_units)) {
                Segmented(
                    options = listOf(stringResource(R.string.unit_c), stringResource(R.string.unit_f)),
                    selected = if (s.unit == TempUnit.CELSIUS) 0 else 1,
                    onSelect = { vm.setUnit(if (it == 0) TempUnit.CELSIUS else TempUnit.FAHRENHEIT) },
                )
            }
            Divider()
            SettingRow(
                Icons.Rounded.Sell,
                stringResource(R.string.settings_tags),
                subtitle = if (state.tags.isEmpty()) stringResource(R.string.settings_tags_none)
                else pluralStringResource(R.plurals.settings_tags_count, state.tags.size, state.tags.size),
                onClick = { showTags = true },
            ) { Chevron() }
        }

        Spacer(Modifier.height(24.dp))
        FieldLabel(stringResource(R.string.settings_about))
        SectionCard(padding = 0.dp) {
            SettingRow(Icons.Rounded.Lock, stringResource(R.string.settings_privacy))
            Divider()
            SettingRow(Icons.Rounded.TextFields, stringResource(R.string.settings_licenses), onClick = { showLicenses = true }) { Chevron() }
            Divider()
            SettingRow(Icons.Rounded.Info, stringResource(R.string.app_name)) {
                Value(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
            }
        }
        Spacer(Modifier.height(150.dp))
    }

    if (showLanguage) {
        LanguageDialog(
            current = language,
            onPick = { lang ->
                showLanguage = false
                if (lang != language && activity != null) AppLocale.set(activity, lang)
            },
            onDismiss = { showLanguage = false },
        )
    }
    if (showTags) {
        TagsSheet(state, vm, onDismiss = { showTags = false })
    }
    if (showPlaces) {
        PlacesSheet(onDismiss = { showPlaces = false })
    }
    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun AppLanguage.label(): String = when (this) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system)
    AppLanguage.ENGLISH -> stringResource(R.string.language_en)
    AppLanguage.GREEK -> stringResource(R.string.language_el)
}

@Composable
private fun ThemeTile(mode: ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val border by animateColorAsState(if (selected) c.selectedBorder else c.line, label = "themeBorder")
    Column(
        modifier
            .clip(shape)
            .background(c.card)
            .border(if (selected) 2.dp else 1.dp, border, shape)
            .pressable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp))) {
            when (mode) {
                ThemeMode.SYSTEM -> Row(Modifier.fillMaxSize()) {
                    MiniPreview(wine = true, Modifier.weight(1f).fillMaxHeight())
                    MiniPreview(wine = false, Modifier.weight(1f).fillMaxHeight())
                }
                ThemeMode.WINE -> MiniPreview(wine = true, Modifier.fillMaxSize())
                ThemeMode.OCEAN -> MiniPreview(wine = false, Modifier.fillMaxSize())
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(CircleShape).background(c.fab),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = c.onFab, modifier = Modifier.size(13.dp)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                when (mode) {
                    ThemeMode.SYSTEM -> R.string.theme_system
                    ThemeMode.WINE -> R.string.theme_wine
                    ThemeMode.OCEAN -> R.string.theme_ocean
                },
            ),
            style = ClosetType.label,
            color = if (selected) c.text else c.text2,
        )
        Spacer(Modifier.height(2.dp))
    }
}

/** A tiny sketch of the app in one palette. */
@Composable
private fun MiniPreview(wine: Boolean, modifier: Modifier) {
    val p = if (wine) WineColors else OceanColors
    Box(modifier.background(p.background).padding(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(width = 34.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(p.text.copy(alpha = 0.75f)))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(width = 18.dp, height = 24.dp).clip(RoundedCornerShape(5.dp)).background(Brush.linearGradient(p.hero)))
                Box(Modifier.size(width = 18.dp, height = 24.dp).clip(RoundedCornerShape(5.dp)).background(p.bar2))
            }
            Box(Modifier.size(width = 26.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(p.text3))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(16.dp).clip(CircleShape).background(p.fab),
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val c = ClosetTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(scaleDown = 0.99f, onClick = onClick) else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (c.isDark) c.text else c.accent, modifier = Modifier.size(19.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ClosetType.bodyStrong, color = c.text)
            if (subtitle != null) Text(subtitle, style = ClosetType.caption, color = c.text3)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(start = 64.dp).height(1.dp).background(ClosetTheme.colors.line))
}

@Composable
private fun Value(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = ClosetType.label, color = ClosetTheme.colors.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ClosetTheme.colors.text3)
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = ClosetTheme.colors
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(c.soft).padding(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val bg by animateColorAsState(if (on) c.fab else Color.Transparent, label = "seg")
            val fg by animateColorAsState(if (on) c.onFab else c.text2, label = "segFg")
            Box(
                Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .pressable { onSelect(i) }
                    .padding(horizontal = 13.dp, vertical = 6.dp),
            ) { Text(label, style = ClosetType.label, color = fg) }
        }
    }
}

@Composable
private fun LanguageDialog(current: AppLanguage, onPick: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    val c = ClosetTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(26.dp),
        title = { Text(stringResource(R.string.settings_language), style = ClosetType.headline, color = c.text) },
        text = {
            Column {
                AppLanguage.entries.forEach { lang ->
                    val on = lang == current
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) c.selectedBg else Color.Transparent)
                            .pressable(scaleDown = 0.98f) { onPick(lang) }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(lang.label(), style = ClosetType.bodyStrong, color = if (on) c.selectedFg else c.text, modifier = Modifier.weight(1f))
                        if (on) Icon(Icons.Rounded.Check, null, tint = c.selectedFg, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close), style = ClosetType.bodyStrong, color = c.text2) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagsSheet(state: SettingsUiState, vm: SettingsViewModel, onDismiss: () -> Unit) {
    val c = ClosetTheme.colors
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Tag?>(null) }
    var deleting by remember { mutableStateOf<Tag?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(width = 38.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.line))
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.tags_sheet_title), style = ClosetType.headline, color = c.text)
            Spacer(Modifier.height(10.dp))
            if (state.tags.isEmpty()) {
                Text(stringResource(R.string.tags_empty), style = ClosetType.body, color = c.text2, modifier = Modifier.padding(vertical = 18.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(state.tags, key = { it.id }) { tag ->
                        val used = state.usage[tag.id] ?: 0
                        Row(
                            Modifier.fillMaxWidth().animateItem().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Sell, null, tint = if (c.isDark) c.text else c.accent, modifier = Modifier.size(17.dp)) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tag.name, style = ClosetType.bodyStrong, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (used == 0) stringResource(R.string.tag_unused) else pluralStringResource(R.plurals.tag_used_by, used, used),
                                    style = ClosetType.caption,
                                    color = c.text3,
                                )
                            }
                            SoftIconButton(Icons.Rounded.Edit, stringResource(R.string.action_rename), { renaming = tag }, size = 36.dp)
                            Spacer(Modifier.width(6.dp))
                            SoftIconButton(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete), { deleting = tag }, size = 36.dp, tint = c.danger)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ClosetChip(stringResource(R.string.editor_new_tag), false, { adding = true }, icon = Icons.Rounded.Add, dashed = true)
            Spacer(Modifier.height(20.dp))
        }
    }

    if (adding) {
        TagNameDialog(stringResource(R.string.tag_dialog_title), "", { vm.addTag(it); adding = false }, { adding = false })
    }
    renaming?.let { tag ->
        TagNameDialog(
            title = stringResource(R.string.tag_rename_title),
            initial = tag.name,
            onConfirm = { name ->
                renaming = null
                scope.launch {
                    if (!vm.renameTag(tag.id, name)) snackbar.showSnackbar(context.getString(R.string.tag_exists))
                }
            },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = c.surface,
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.tag_delete_title, tag.name), style = ClosetType.headline, color = c.text) },
            text = { Text(stringResource(R.string.tag_delete_body), style = ClosetType.body, color = c.text2) },
            confirmButton = {
                TextButton(onClick = { vm.deleteTag(tag.id); deleting = null }) {
                    Text(stringResource(R.string.action_delete), style = ClosetType.bodyStrong, color = c.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.action_cancel), style = ClosetType.bodyStrong, color = c.text2)
                }
            },
        )
    }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val c = ClosetTheme.colors
    val context = LocalContext.current
    val text = remember {
        listOf("Manrope" to "licenses/manrope_OFL.txt", "Noto Serif Display" to "licenses/noto_serif_display_OFL.txt")
            .joinToString("\n\n") { (name, path) ->
                "— $name —\n\n" + runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }.getOrDefault("")
            }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(26.dp),
        title = { Text(stringResource(R.string.settings_licenses), style = ClosetType.headline, color = c.text) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(text, style = ClosetType.caption, color = c.text2)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close), style = ClosetType.bodyStrong, color = c.text2) }
        },
    )
}
