package dev.falsis.vessel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.AutomationRule
import dev.falsis.vessel.data.PlayerProfile
import dev.falsis.vessel.data.PlayerProfileSettings
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.math.roundToInt

private val COMMON_LANGS = listOf(
    "tr" to "Türkçe",
    "en" to "English",
    "ja" to "日本語",
    "ko" to "한국어",
    "de" to "Deutsch",
    "fr" to "Français",
    "es" to "Español",
    "orig" to "Original",
)

private val SUBTITLE_CONTAINER_SOURCES = listOf(
    "OpenSubtitles",
    "SubDL",
    "SubSource",
    "TurkceAltyazi",
    "YIFY",
    "Addic7ed",
    "TVSubtitles",
    "Kitsunekko",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AutomationBuilderSection(repo: VesselRepository) {
    val palette = LocalVesselPalette.current
    val scope = rememberSafeCoroutineScope(repo)
    val rules by repo.automationRules.collectAsState()
    val profiles by repo.playerProfiles.collectAsState()
    val themes by repo.themes.collectAsState()
    val plugins by repo.plugins.collectAsState()

    // 0 = Shortcuts & Rules, 1 = Player Profiles
    var activeTab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Segmented tab selector: Shortcuts | Player Profiles
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.bgSurface,
            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val tabs = listOf(
                    VesselI18n.tr("shortcuts.tab_rules", "Shortcuts"),
                    VesselI18n.tr("shortcuts.tab_profiles", "Player Profiles"),
                )
                tabs.forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface,
                        border = if (selected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .vesselFocusBorder(RoundedCornerShape(9.dp))
                            .clickable { activeTab = idx },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (idx == 0) Icons.Default.AutoAwesome else Icons.Default.Tune,
                                contentDescription = null,
                                tint = if (selected) palette.accent else palette.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.accent else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            ShortcutsRulesPane(
                repo = repo,
                rules = rules,
                profiles = profiles,
                themeIds = themes.map { it.id to it.name },
                pluginChoices = plugins.map { it.manifest.id to it.manifest.name },
                onSaveRules = { next -> scope.launch { repo.saveAutomationRules(next) } },
            )
        } else {
            PlayerProfilesPane(
                repo = repo,
                profiles = profiles,
                pluginChoices = plugins.map { it.manifest.id to it.manifest.name },
                onSaveProfiles = { next -> scope.launch { repo.savePlayerProfiles(next) } },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 1: SHORTCUTS & AUTOMATION RULES
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutsRulesPane(
    repo: VesselRepository,
    rules: List<AutomationRule>,
    profiles: List<PlayerProfile>,
    themeIds: List<Pair<String, String>>,
    pluginChoices: List<Pair<String, String>>,
    onSaveRules: (List<AutomationRule>) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val scope = rememberSafeCoroutineScope(repo)

    var editingRuleId by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    var ruleName by remember { mutableStateOf("") }
    var triggerType by remember { mutableStateOf("manual") }
    var triggerScreen by remember { mutableStateOf("home") }
    var conditionLogic by remember { mutableStateOf("all") }
    val draftConditions = remember { mutableStateListOf<JsonObject>() }
    val draftActions = remember { mutableStateListOf<JsonObject>() }

    var showConditionPicker by remember { mutableStateOf(false) }
    var showActionPicker by remember { mutableStateOf(false) }

    fun openEditor(rule: AutomationRule?) {
        editingRuleId = rule?.id
        ruleName = rule?.name.orEmpty()
        conditionLogic = rule?.conditionLogic ?: "all"
        val trig = rule?.trigger as? JsonObject
        triggerType = trig?.get("type")?.jsonPrimitive?.content ?: "manual"
        triggerScreen = trig?.get("screen")?.jsonPrimitive?.content ?: "home"
        draftConditions.clear()
        rule?.conditions?.mapNotNull { it as? JsonObject }?.forEach { draftConditions.add(it) }
        draftActions.clear()
        rule?.actions?.mapNotNull { it as? JsonObject }?.forEach { draftActions.add(it) }
        showEditor = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quick Templates Card
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        VesselI18n.tr("shortcuts.templates_title", "Quick Templates"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    VesselButton(
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        onClick = { openEditor(null) },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(VesselI18n.tr("shortcuts.new_rule", "New Rule"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val templates = listOf(
                        AutomationRule(
                            id = "tpl_night",
                            name = VesselI18n.tr("shortcuts.tpl_night_cinema", "Night Cinema (22:00-07:00)"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "playback_start") },
                            conditions = listOf(buildJsonObject { put("type", "time_range"); put("startHour", 22); put("endHour", 7) }),
                            actions = listOf(
                                buildJsonObject { put("type", "set_brightness"); put("percent", -45) },
                                buildJsonObject { put("type", "set_volume"); put("percent", 40) },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_anime",
                            name = VesselI18n.tr("shortcuts.tpl_anime_mode", "Anime Big Subtitles"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "playback_start") },
                            conditions = listOf(buildJsonObject { put("type", "media_type_is"); put("mediaType", "anime") }),
                            actions = listOf(
                                buildJsonObject { put("type", "set_subtitles_enabled"); put("enabled", true) },
                                buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", 34); put("bold", true) },
                                buildJsonObject { put("type", "set_audio_language"); put("language", "ja") },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_cellular",
                            name = VesselI18n.tr("shortcuts.tpl_cellular_ask", "Ask Source on Mobile Data"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "app_launch") },
                            conditions = listOf(buildJsonObject { put("type", "network_type"); put("network", "cellular") }),
                            actions = listOf(
                                buildJsonObject { put("type", "set_play_behavior"); put("behavior", "always_ask_source") },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_maint",
                            name = VesselI18n.tr("shortcuts.tpl_maintenance", "Quick Maintenance & Episodes"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "manual") },
                            actions = listOf(
                                buildJsonObject { put("type", "clear_cache") },
                                buildJsonObject { put("type", "check_new_episodes") },
                                buildJsonObject { put("type", "show_notification"); put("message", VesselI18n.tr("settings.caches_cleared")) },
                            ),
                        ),
                    )
                    templates.forEach { tpl ->
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            onClick = {
                                onSaveRules(rules + tpl.copy(id = "rule_${System.currentTimeMillis()}"))
                                repo.notify("+ ${tpl.name}")
                            },
                        ) {
                            Text("+ ${tpl.name}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Inline Compact Rule Editor
        if (showEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (editingRuleId == null) VesselI18n.tr("shortcuts.new_rule", "New Rule")
                        else VesselI18n.tr("shortcuts.edit_rule", "Edit Rule"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                    )

                    VesselTextField(
                        value = ruleName,
                        onValueChange = { ruleName = it },
                        placeholder = VesselI18n.tr("shortcuts.rule_name_placeholder", "e.g. Night Cinema, Anime Mode"),
                    )

                    // WHEN (Trigger)
                    Text(
                        VesselI18n.tr("shortcuts.when_trigger", "WHEN (Trigger)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "manual" to VesselI18n.tr("shortcuts.trig_manual", "Manual"),
                            "app_launch" to VesselI18n.tr("shortcuts.trig_app_launch", "App Launch"),
                            "playback_start" to VesselI18n.tr("shortcuts.trig_playback_start", "Playback Start"),
                            "playback_end" to VesselI18n.tr("shortcuts.trig_playback_end", "Playback End"),
                            "screen_enter" to VesselI18n.tr("shortcuts.trig_screen_enter", "Screen"),
                        ).forEach { (id, label) ->
                            VesselChip(label = label, selected = triggerType == id, onClick = { triggerType = id })
                        }
                    }
                    if (triggerType == "screen_enter") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("home", "search", "library", "iptv", "downloads", "settings").forEach { scr ->
                                VesselChip(label = scr, selected = triggerScreen == scr, onClick = { triggerScreen = scr })
                            }
                        }
                    }

                    // IF (Conditions) — Compact selected cards + "+ Add Condition"
                    ConditionListSection(
                        conditions = draftConditions,
                        conditionLogic = conditionLogic,
                        pluginChoices = pluginChoices,
                        onLogicChange = { conditionLogic = it },
                        onAddClick = { showConditionPicker = true },
                    )

                    // THEN (Actions) — Compact selected cards + "+ Add Action"
                    ActionListSection(
                        actions = draftActions,
                        themeIds = themeIds,
                        profiles = profiles,
                        onAddClick = { showActionPicker = true },
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VesselOutlinedButton(
                            modifier = Modifier.weight(1f),
                            height = 36.dp,
                            onClick = { showEditor = false },
                        ) {
                            Text(VesselI18n.tr("common.cancel", "Cancel"))
                        }
                        VesselButton(
                            modifier = Modifier.weight(1f),
                            height = 36.dp,
                            onClick = {
                                val finalName = ruleName.trim().ifBlank { VesselI18n.tr("shortcuts.untitled", "My Shortcut") }
                                val trigObj = buildJsonObject {
                                    put("type", triggerType)
                                    if (triggerType == "screen_enter") put("screen", triggerScreen)
                                }
                                val newRule = AutomationRule(
                                    id = editingRuleId ?: "rule_${System.currentTimeMillis()}",
                                    name = finalName,
                                    enabled = true,
                                    trigger = trigObj,
                                    conditionLogic = conditionLogic,
                                    conditions = draftConditions.toList(),
                                    actions = draftActions.toList(),
                                )
                                val next = if (editingRuleId != null) {
                                    rules.map { if (it.id == editingRuleId) newRule else it }
                                } else {
                                    rules + newRule
                                }
                                onSaveRules(next)
                                showEditor = false
                                repo.notify(VesselI18n.tr("common.saved", "Saved"))
                            },
                        ) {
                            Text(VesselI18n.tr("common.save", "Save"))
                        }
                    }
                }
            }
        }

        // Saved Rules List
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${VesselI18n.tr("shortcuts.your_rules", "Your Shortcuts & Rules")} (${rules.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (rules.isEmpty()) {
                    Text(
                        VesselI18n.tr("shortcuts.empty_hint", "Pick a template above or tap 'New Rule' to build custom automations."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                } else {
                    rules.forEachIndexed { idx, r ->
                        if (idx > 0) HorizontalDivider(color = palette.border.copy(alpha = 0.28f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(r.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val condPart = if (r.conditions.isEmpty()) "" else " · ${r.conditions.size} ${VesselI18n.tr("shortcuts.cond_short", "IF")}"
                                Text(
                                    "${triggerSummary(r.trigger)}$condPart · ${r.actions.size} ${VesselI18n.tr("shortcuts.act_short", "THEN")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            VesselOutlinedButton(
                                height = 30.dp,
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                onClick = { scope.launch { repo.runAutomationRuleNow(r) } },
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(15.dp))
                            }
                            VesselOutlinedButton(
                                height = 30.dp,
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                onClick = { openEditor(r) },
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(14.dp))
                            }
                            Switch(
                                checked = r.enabled,
                                onCheckedChange = { on ->
                                    onSaveRules(rules.map { if (it.id == r.id) it.copy(enabled = on) else it })
                                },
                            )
                            VesselOutlinedButton(
                                height = 30.dp,
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                                onClick = { onSaveRules(rules.filterNot { it.id == r.id }) },
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConditionPicker) {
        ConditionPickerSheet(
            pluginChoices = pluginChoices,
            onDismiss = { showConditionPicker = false },
            onSelect = { cond ->
                draftConditions.add(cond)
                showConditionPicker = false
            },
        )
    }
    if (showActionPicker) {
        ActionPickerSheet(
            themeIds = themeIds,
            profiles = profiles,
            subtitlesContainerEnabled = repo.plugins.value.any { it.manifest.id == "subtitles-container" && it.enabled },
            onDismiss = { showActionPicker = false },
            onSelect = { act ->
                draftActions.add(act)
                showActionPicker = false
            },
        )
    }
}

// ---------------------------------------------------------------------------
// TAB 2: PLAYER PROFILES (Session-scoped, priority-ordered)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PlayerProfilesPane(
    repo: VesselRepository,
    profiles: List<PlayerProfile>,
    pluginChoices: List<Pair<String, String>>,
    onSaveProfiles: (List<PlayerProfile>) -> Unit,
) {
    val palette = LocalVesselPalette.current
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    var profileName by remember { mutableStateOf("") }
    var conditionLogic by remember { mutableStateOf("all") }
    val draftConditions = remember { mutableStateListOf<JsonObject>() }
    var draftSettings by remember { mutableStateOf(PlayerProfileSettings()) }

    var showConditionPicker by remember { mutableStateOf(false) }
    var showSettingPicker by remember { mutableStateOf(false) }

    fun openEditor(profile: PlayerProfile?) {
        editingProfileId = profile?.id
        profileName = profile?.name.orEmpty()
        conditionLogic = profile?.conditionLogic ?: "all"
        draftConditions.clear()
        profile?.conditions?.mapNotNull { it as? JsonObject }?.forEach { draftConditions.add(it) }
        draftSettings = profile?.settings ?: PlayerProfileSettings()
        showEditor = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quick Profile Presets
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            VesselI18n.tr("profiles.title", "Player Profiles"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            VesselI18n.tr("profiles.subtitle", "First matching profile applies for the session without altering defaults."),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    VesselButton(
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        onClick = { openEditor(null) },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(VesselI18n.tr("profiles.new", "New Profile"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(
                        PlayerProfile(
                            id = "prof_anime",
                            name = VesselI18n.tr("profiles.preset_anime", "Anime Profile"),
                            conditions = listOf(buildJsonObject { put("type", "media_type_is"); put("mediaType", "anime") }),
                            settings = PlayerProfileSettings(
                                subtitlesEnabled = true,
                                preferredSubtitleLanguage = "tr",
                                preferredAudioLanguage = "ja",
                                subtitleFontSizePx = 34,
                                subtitleBold = true,
                                autoPlayNext = true,
                            ),
                        ),
                        PlayerProfile(
                            id = "prof_night",
                            name = VesselI18n.tr("profiles.preset_night", "Night Cinema"),
                            conditions = listOf(buildJsonObject { put("type", "time_range"); put("startHour", 22); put("endHour", 7) }),
                            settings = PlayerProfileSettings(
                                brightnessPercent = -45,
                                useDeviceBrightness = false,
                                volumePercent = 40,
                            ),
                        ),
                        PlayerProfile(
                            id = "prof_live",
                            name = VesselI18n.tr("profiles.preset_live", "Live TV Profile"),
                            conditions = listOf(buildJsonObject { put("type", "media_type_is"); put("mediaType", "live") }),
                            settings = PlayerProfileSettings(
                                aspectMode = "fill",
                                subtitlesEnabled = false,
                            ),
                        ),
                    )
                    presets.forEach { preset ->
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            onClick = {
                                onSaveProfiles(profiles + preset.copy(id = "prof_${System.currentTimeMillis()}"))
                                repo.notify("+ ${preset.name}")
                            },
                        ) {
                            Text("+ ${preset.name}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Profile Editor
        if (showEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgSurface,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (editingProfileId == null) VesselI18n.tr("profiles.new", "New Profile")
                        else VesselI18n.tr("profiles.edit", "Edit Profile"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                    )
                    VesselTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        placeholder = VesselI18n.tr("profiles.name_placeholder", "e.g. Anime Profile, Movie Night"),
                    )

                    ConditionListSection(
                        conditions = draftConditions,
                        conditionLogic = conditionLogic,
                        pluginChoices = pluginChoices,
                        onLogicChange = { conditionLogic = it },
                        onAddClick = { showConditionPicker = true },
                    )

                    // Profile Playback Overrides (compact cards + "+ Add Setting")
                    ProfileSettingsSection(
                        settings = draftSettings,
                        onChange = { draftSettings = it },
                        onAddClick = { showSettingPicker = true },
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VesselOutlinedButton(
                            modifier = Modifier.weight(1f),
                            height = 36.dp,
                            onClick = { showEditor = false },
                        ) {
                            Text(VesselI18n.tr("common.cancel", "Cancel"))
                        }
                        VesselButton(
                            modifier = Modifier.weight(1f),
                            height = 36.dp,
                            onClick = {
                                val finalName = profileName.trim().ifBlank { VesselI18n.tr("profiles.untitled", "Player Profile") }
                                val nextProf = PlayerProfile(
                                    id = editingProfileId ?: "prof_${System.currentTimeMillis()}",
                                    name = finalName,
                                    enabled = true,
                                    conditionLogic = conditionLogic,
                                    conditions = draftConditions.toList(),
                                    settings = draftSettings,
                                )
                                val next = if (editingProfileId != null) {
                                    profiles.map { if (it.id == editingProfileId) nextProf else it }
                                } else {
                                    profiles + nextProf
                                }
                                onSaveProfiles(next)
                                showEditor = false
                                repo.notify(VesselI18n.tr("common.saved", "Saved"))
                            },
                        ) {
                            Text(VesselI18n.tr("common.save", "Save"))
                        }
                    }
                }
            }
        }

        // Priority-Ordered Profiles List
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${VesselI18n.tr("profiles.list_title", "Active Priority Order")} (${profiles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (profiles.isEmpty()) {
                    Text(
                        VesselI18n.tr("profiles.empty_hint", "Create profiles for Anime, Movies, Live TV, or specific plugins. Higher profiles take priority."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                } else {
                    profiles.forEachIndexed { idx, p ->
                        if (idx > 0) HorizontalDivider(color = palette.border.copy(alpha = 0.28f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "#${idx + 1} ${p.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    profileSummary(p),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx > 0) {
                                VesselOutlinedButton(
                                    height = 28.dp,
                                    contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
                                    onClick = {
                                        val mutable = profiles.toMutableList()
                                        val item = mutable.removeAt(idx)
                                        mutable.add(idx - 1, item)
                                        onSaveProfiles(mutable)
                                    },
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(13.dp))
                                }
                            }
                            if (idx < profiles.lastIndex) {
                                VesselOutlinedButton(
                                    height = 28.dp,
                                    contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
                                    onClick = {
                                        val mutable = profiles.toMutableList()
                                        val item = mutable.removeAt(idx)
                                        mutable.add(idx + 1, item)
                                        onSaveProfiles(mutable)
                                    },
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(13.dp))
                                }
                            }
                            VesselOutlinedButton(
                                height = 28.dp,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                onClick = { openEditor(p) },
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(13.dp))
                            }
                            Switch(
                                checked = p.enabled,
                                onCheckedChange = { on ->
                                    onSaveProfiles(profiles.map { if (it.id == p.id) it.copy(enabled = on) else it })
                                },
                            )
                            VesselOutlinedButton(
                                height = 28.dp,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                onClick = { onSaveProfiles(profiles.filterNot { it.id == p.id }) },
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConditionPicker) {
        ConditionPickerSheet(
            pluginChoices = pluginChoices,
            onDismiss = { showConditionPicker = false },
            onSelect = { cond ->
                draftConditions.add(cond)
                showConditionPicker = false
            },
        )
    }
    if (showSettingPicker) {
        ProfileSettingPickerSheet(
            current = draftSettings,
            subtitlesContainerEnabled = repo.plugins.value.any { it.manifest.id == "subtitles-container" && it.enabled },
            onDismiss = { showSettingPicker = false },
            onSelect = { next ->
                draftSettings = next
                showSettingPicker = false
            },
        )
    }
}

// ---------------------------------------------------------------------------
// SHARED COMPACT CONDITION LIST + CATEGORIZED PICKER SHEET
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionListSection(
    conditions: MutableList<JsonObject>,
    conditionLogic: String,
    pluginChoices: List<Pair<String, String>>,
    onLogicChange: (String) -> Unit,
    onAddClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    VesselI18n.tr("shortcuts.if_conditions", "IF (Conditions)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontWeight = FontWeight.SemiBold,
                )
                if (conditions.size >= 2) {
                    VesselChip(
                        label = if (conditionLogic == "all") VesselI18n.tr("shortcuts.logic_all", "ALL") else VesselI18n.tr("shortcuts.logic_any", "ANY"),
                        selected = true,
                        onClick = { onLogicChange(if (conditionLogic == "all") "any" else "all") },
                    )
                }
            }
            VesselOutlinedButton(
                height = 28.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                onClick = onAddClick,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(VesselI18n.tr("shortcuts.add_condition", "Add Condition"), style = MaterialTheme.typography.labelSmall)
            }
        }

        if (conditions.isEmpty()) {
            Text(
                VesselI18n.tr("shortcuts.no_conditions_hint", "No conditions — always matches."),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted.copy(alpha = 0.75f),
            )
        } else {
            conditions.forEachIndexed { idx, cond ->
                ConditionCompactCard(
                    cond = cond,
                    pluginChoices = pluginChoices,
                    onUpdate = { conditions[idx] = it },
                    onRemove = { conditions.removeAt(idx) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionCompactCard(
    cond: JsonObject,
    pluginChoices: List<Pair<String, String>>,
    onUpdate: (JsonObject) -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val type = cond["type"]?.jsonPrimitive?.content.orEmpty()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.bgElevated,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    conditionTitle(type),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp).clickable { onRemove() },
                )
            }
            when (type) {
                "media_type_is" -> {
                    val cur = (cond["mediaType"] ?: cond["media_type"])?.jsonPrimitive?.content ?: "anime"
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            "movie" to VesselI18n.tr("media.movie", "Movie"),
                            "series" to VesselI18n.tr("media.series", "Series"),
                            "anime" to VesselI18n.tr("media.anime", "Anime"),
                            "live" to VesselI18n.tr("media.live", "Live"),
                        ).forEach { (id, label) ->
                            VesselChip(label = label, selected = cur == id, onClick = {
                                onUpdate(buildJsonObject { put("type", "media_type_is"); put("mediaType", id) })
                            })
                        }
                    }
                }
                "plugin_is" -> {
                    val cur = (cond["pluginId"] ?: cond["plugin_id"])?.jsonPrimitive?.content.orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        pluginChoices.take(12).forEach { (pid, pname) ->
                            VesselChip(label = pname, selected = cur == pid, onClick = {
                                onUpdate(buildJsonObject { put("type", "plugin_is"); put("pluginId", pid) })
                            })
                        }
                    }
                }
                "subtitles_enabled" -> {
                    val enabled = cond["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = VesselI18n.tr("common.on", "ON"), selected = enabled, onClick = {
                            onUpdate(buildJsonObject { put("type", "subtitles_enabled"); put("enabled", true) })
                        })
                        VesselChip(label = VesselI18n.tr("common.off", "OFF"), selected = !enabled, onClick = {
                            onUpdate(buildJsonObject { put("type", "subtitles_enabled"); put("enabled", false) })
                        })
                    }
                }
                "content_language", "audio_language", "subtitle_language" -> {
                    val cur = cond["language"]?.jsonPrimitive?.content ?: "tr"
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        COMMON_LANGS.forEach { (code, label) ->
                            VesselChip(label = label, selected = cur == code, onClick = {
                                onUpdate(buildJsonObject { put("type", type); put("language", code) })
                            })
                        }
                    }
                }
                "time_range" -> {
                    val s = (cond["startHour"] ?: cond["start_hour"])?.jsonPrimitive?.content?.toIntOrNull() ?: 22
                    val e = (cond["endHour"] ?: cond["end_hour"])?.jsonPrimitive?.content?.toIntOrNull() ?: 7
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple(22, 7, "22:00–07:00"),
                            Triple(20, 6, "20:00–06:00"),
                            Triple(8, 18, "08:00–18:00"),
                            Triple(18, 23, "18:00–23:00"),
                        ).forEach { (sh, eh, lbl) ->
                            VesselChip(label = lbl, selected = s == sh && e == eh, onClick = {
                                onUpdate(buildJsonObject { put("type", "time_range"); put("startHour", sh); put("endHour", eh) })
                            })
                        }
                    }
                }
                "network_type" -> {
                    val cur = cond["network"]?.jsonPrimitive?.content ?: "wifi"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = "Wi-Fi", selected = cur == "wifi", onClick = {
                            onUpdate(buildJsonObject { put("type", "network_type"); put("network", "wifi") })
                        })
                        VesselChip(label = VesselI18n.tr("shortcuts.net_cellular", "Mobile Data"), selected = cur == "cellular", onClick = {
                            onUpdate(buildJsonObject { put("type", "network_type"); put("network", "cellular") })
                        })
                    }
                }
                "device_mode" -> {
                    val cur = cond["mode"]?.jsonPrimitive?.content ?: "phone"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("phone" to "Phone", "tablet" to "Tablet", "tv" to "TV").forEach { (id, lbl) ->
                            VesselChip(label = lbl, selected = cur == id, onClick = {
                                onUpdate(buildJsonObject { put("type", "device_mode"); put("mode", id) })
                            })
                        }
                    }
                }
                "is_charging" -> {
                    val cur = cond["charging"]?.jsonPrimitive?.booleanOrNull ?: true
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = VesselI18n.tr("shortcuts.charging_yes", "Charging"), selected = cur, onClick = {
                            onUpdate(buildJsonObject { put("type", "is_charging"); put("charging", true) })
                        })
                        VesselChip(label = VesselI18n.tr("shortcuts.charging_no", "On Battery"), selected = !cur, onClick = {
                            onUpdate(buildJsonObject { put("type", "is_charging"); put("charging", false) })
                        })
                    }
                }
                "battery_below" -> {
                    val pct = cond["percent"]?.jsonPrimitive?.content?.toIntOrNull() ?: 20
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("< $pct%", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = {
                                onUpdate(buildJsonObject { put("type", "battery_below"); put("percent", it.roundToInt()) })
                            },
                            valueRange = 5f..80f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                "orientation" -> {
                    val cur = cond["mode"]?.jsonPrimitive?.content ?: "landscape"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = VesselI18n.tr("shortcuts.orient_landscape", "Landscape"), selected = cur == "landscape", onClick = {
                            onUpdate(buildJsonObject { put("type", "orientation"); put("mode", "landscape") })
                        })
                        VesselChip(label = VesselI18n.tr("shortcuts.orient_portrait", "Portrait"), selected = cur == "portrait", onClick = {
                            onUpdate(buildJsonObject { put("type", "orientation"); put("mode", "portrait") })
                        })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ConditionPickerSheet(
    pluginChoices: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSelect: (JsonObject) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val firstPluginId = pluginChoices.firstOrNull()?.first ?: ""
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.bgSurface) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    VesselI18n.tr("shortcuts.add_condition", "Add Condition"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item {
                PickerCategoryGroup(
                    title = VesselI18n.tr("shortcuts.cat_media_lang", "Media & Language"),
                    items = listOf(
                        conditionTitle("media_type_is") to buildJsonObject { put("type", "media_type_is"); put("mediaType", "anime") },
                        conditionTitle("plugin_is") to buildJsonObject { put("type", "plugin_is"); put("pluginId", firstPluginId) },
                        conditionTitle("subtitles_enabled") to buildJsonObject { put("type", "subtitles_enabled"); put("enabled", true) },
                        conditionTitle("content_language") to buildJsonObject { put("type", "content_language"); put("language", "ja") },
                        conditionTitle("audio_language") to buildJsonObject { put("type", "audio_language"); put("language", "ja") },
                        conditionTitle("subtitle_language") to buildJsonObject { put("type", "subtitle_language"); put("language", "tr") },
                    ),
                    onSelect = onSelect,
                )
            }
            item {
                PickerCategoryGroup(
                    title = VesselI18n.tr("shortcuts.cat_device_time", "Device & Time"),
                    items = listOf(
                        conditionTitle("time_range") to buildJsonObject { put("type", "time_range"); put("startHour", 22); put("endHour", 7) },
                        conditionTitle("network_type") to buildJsonObject { put("type", "network_type"); put("network", "wifi") },
                        conditionTitle("device_mode") to buildJsonObject { put("type", "device_mode"); put("mode", "phone") },
                        conditionTitle("is_charging") to buildJsonObject { put("type", "is_charging"); put("charging", true) },
                        conditionTitle("battery_below") to buildJsonObject { put("type", "battery_below"); put("percent", 20) },
                        conditionTitle("orientation") to buildJsonObject { put("type", "orientation"); put("mode", "landscape") },
                    ),
                    onSelect = onSelect,
                )
            }
            item { Spacer(Modifier.padding(bottom = 16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// SHARED COMPACT ACTION LIST + CATEGORIZED PICKER SHEET
// ---------------------------------------------------------------------------

@Composable
private fun ActionListSection(
    actions: MutableList<JsonObject>,
    themeIds: List<Pair<String, String>>,
    profiles: List<PlayerProfile>,
    onAddClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                VesselI18n.tr("shortcuts.then_actions", "THEN (Do These)"),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontWeight = FontWeight.SemiBold,
            )
            VesselOutlinedButton(
                height = 28.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                onClick = onAddClick,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(VesselI18n.tr("shortcuts.add_action", "Add Action"), style = MaterialTheme.typography.labelSmall)
            }
        }
        if (actions.isEmpty()) {
            Text(
                VesselI18n.tr("shortcuts.no_actions_hint", "Tap 'Add Action' to chain playback, brightness, volume, or app actions."),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted.copy(alpha = 0.75f),
            )
        } else {
            actions.forEachIndexed { idx, act ->
                ActionCompactCard(
                    index = idx,
                    act = act,
                    themeIds = themeIds,
                    profiles = profiles,
                    onUpdate = { actions[idx] = it },
                    onRemove = { actions.removeAt(idx) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionCompactCard(
    index: Int,
    act: JsonObject,
    themeIds: List<Pair<String, String>>,
    profiles: List<PlayerProfile>,
    onUpdate: (JsonObject) -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val type = act["type"]?.jsonPrimitive?.content.orEmpty()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.bgElevated,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${index + 1}. ${actionTitle(type)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp).clickable { onRemove() },
                )
            }
            when (type) {
                "set_brightness" -> {
                    val pct = act["percent"]?.jsonPrimitive?.content?.toIntOrNull() ?: 50
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (pct < 0) "$pct% (${VesselI18n.tr("shortcuts.extra_dim", "Dim")})" else "$pct%",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent,
                        )
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = { onUpdate(buildJsonObject { put("type", "set_brightness"); put("percent", it.roundToInt()) }) },
                            valueRange = -100f..100f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                "set_volume" -> {
                    val pct = act["percent"]?.jsonPrimitive?.content?.toIntOrNull() ?: 60
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("$pct%", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = { onUpdate(buildJsonObject { put("type", "set_volume"); put("percent", it.roundToInt()) }) },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                "set_device_brightness", "set_subtitles_enabled", "set_always_proxy", "set_auto_play_next" -> {
                    val on = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = VesselI18n.tr("common.on", "ON"), selected = on, onClick = {
                            onUpdate(buildJsonObject { put("type", type); put("enabled", true) })
                        })
                        VesselChip(label = VesselI18n.tr("common.off", "OFF"), selected = !on, onClick = {
                            onUpdate(buildJsonObject { put("type", type); put("enabled", false) })
                        })
                    }
                }
                "set_playback_speed" -> {
                    val spd = act["speed"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 1.0f
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { v ->
                            VesselChip(label = "${v}x", selected = spd == v, onClick = {
                                onUpdate(buildJsonObject { put("type", "set_playback_speed"); put("speed", v) })
                            })
                        }
                    }
                }
                "set_aspect_mode" -> {
                    val cur = act["mode"]?.jsonPrimitive?.content ?: "fit"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("fit" to "Fit", "fill" to "Fill", "zoom" to "Zoom").forEach { (id, lbl) ->
                            VesselChip(label = lbl, selected = cur == id, onClick = {
                                onUpdate(buildJsonObject { put("type", "set_aspect_mode"); put("mode", id) })
                            })
                        }
                    }
                }
                "set_subtitle_size" -> {
                    val px = (act["fontSizePx"] ?: act["font_size_px"])?.jsonPrimitive?.content?.toIntOrNull() ?: 32
                    val bold = act["bold"]?.jsonPrimitive?.booleanOrNull ?: false
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${px}px", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                        Slider(
                            value = px.toFloat(),
                            onValueChange = {
                                onUpdate(buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", it.roundToInt()); put("bold", bold) })
                            },
                            valueRange = 16f..52f,
                            modifier = Modifier.weight(1f),
                        )
                        VesselChip(label = "B", selected = bold, onClick = {
                            onUpdate(buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", px); put("bold", !bold) })
                        })
                    }
                }
                "set_subtitle_language", "set_audio_language" -> {
                    val cur = act["language"]?.jsonPrimitive?.content ?: "tr"
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        COMMON_LANGS.forEach { (code, lbl) ->
                            VesselChip(label = lbl, selected = cur == code, onClick = {
                                onUpdate(buildJsonObject { put("type", type); put("language", code) })
                            })
                        }
                    }
                }
                "set_subtitle_source" -> {
                    val cur = act["source"]?.jsonPrimitive?.content ?: "OpenSubtitles"
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SUBTITLE_CONTAINER_SOURCES.forEach { src ->
                            VesselChip(label = src, selected = cur.equals(src, ignoreCase = true), onClick = {
                                onUpdate(buildJsonObject { put("type", "set_subtitle_source"); put("source", src) })
                            })
                        }
                    }
                }
                "apply_theme" -> {
                    val cur = (act["themeId"] ?: act["theme_id"])?.jsonPrimitive?.content.orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        themeIds.take(8).forEach { (tid, tname) ->
                            VesselChip(label = tname, selected = cur == tid, onClick = {
                                onUpdate(buildJsonObject { put("type", "apply_theme"); put("themeId", tid) })
                            })
                        }
                    }
                }
                "apply_player_profile" -> {
                    val cur = (act["profileId"] ?: act["profile_id"])?.jsonPrimitive?.content.orEmpty()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        profiles.forEach { p ->
                            VesselChip(label = p.name, selected = cur == p.id, onClick = {
                                onUpdate(buildJsonObject { put("type", "apply_player_profile"); put("profileId", p.id) })
                            })
                        }
                    }
                }
                "set_play_behavior" -> {
                    val cur = act["behavior"]?.jsonPrimitive?.content ?: "always_ask_source"
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselChip(label = VesselI18n.tr("settings.play_instant", "Instant"), selected = cur == "instant_play", onClick = {
                            onUpdate(buildJsonObject { put("type", "set_play_behavior"); put("behavior", "instant_play") })
                        })
                        VesselChip(label = VesselI18n.tr("settings.play_ask", "Ask Source"), selected = cur == "always_ask_source", onClick = {
                            onUpdate(buildJsonObject { put("type", "set_play_behavior"); put("behavior", "always_ask_source") })
                        })
                    }
                }
                "show_notification" -> {
                    val msg = act["message"]?.jsonPrimitive?.content.orEmpty()
                    VesselTextField(
                        value = msg,
                        onValueChange = { onUpdate(buildJsonObject { put("type", "show_notification"); put("message", it) }) },
                        placeholder = VesselI18n.tr("shortcuts.notify_placeholder", "Notification text..."),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionPickerSheet(
    themeIds: List<Pair<String, String>>,
    profiles: List<PlayerProfile>,
    subtitlesContainerEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelect: (JsonObject) -> Unit,
) {
    val palette = LocalVesselPalette.current
    val defaultTheme = themeIds.firstOrNull()?.first ?: "oled-pure-black"
    val defaultProfile = profiles.firstOrNull()?.id.orEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.bgSurface) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    VesselI18n.tr("shortcuts.add_action", "Add Action"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item {
                PickerCategoryGroup(
                    title = VesselI18n.tr("shortcuts.cat_player", "Player"),
                    items = listOf(
                        actionTitle("set_brightness") to buildJsonObject { put("type", "set_brightness"); put("percent", 50) },
                        actionTitle("set_device_brightness") to buildJsonObject { put("type", "set_device_brightness"); put("enabled", false) },
                        actionTitle("set_volume") to buildJsonObject { put("type", "set_volume"); put("percent", 60) },
                        actionTitle("set_playback_speed") to buildJsonObject { put("type", "set_playback_speed"); put("speed", 1.25f) },
                        actionTitle("set_aspect_mode") to buildJsonObject { put("type", "set_aspect_mode"); put("mode", "fill") },
                        actionTitle("set_auto_play_next") to buildJsonObject { put("type", "set_auto_play_next"); put("enabled", true) },
                        actionTitle("apply_player_profile") to buildJsonObject { put("type", "apply_player_profile"); put("profileId", defaultProfile) },
                    ),
                    onSelect = onSelect,
                )
            }
            item {
                val subAudioItems = buildList {
                    add(actionTitle("set_subtitles_enabled") to buildJsonObject { put("type", "set_subtitles_enabled"); put("enabled", true) })
                    add(actionTitle("set_subtitle_size") to buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", 34); put("bold", true) })
                    add(actionTitle("set_subtitle_language") to buildJsonObject { put("type", "set_subtitle_language"); put("language", "tr") })
                    if (subtitlesContainerEnabled) {
                        add(actionTitle("set_subtitle_source") to buildJsonObject { put("type", "set_subtitle_source"); put("source", "OpenSubtitles") })
                    }
                    add(actionTitle("set_audio_language") to buildJsonObject { put("type", "set_audio_language"); put("language", "ja") })
                }
                PickerCategoryGroup(
                    title = VesselI18n.tr("shortcuts.cat_subs_audio", "Subtitles & Audio"),
                    items = subAudioItems,
                    onSelect = onSelect,
                )
            }
            item {
                PickerCategoryGroup(
                    title = VesselI18n.tr("shortcuts.cat_app", "App & Maintenance"),
                    items = listOf(
                        actionTitle("apply_theme") to buildJsonObject { put("type", "apply_theme"); put("themeId", defaultTheme) },
                        actionTitle("set_play_behavior") to buildJsonObject { put("type", "set_play_behavior"); put("behavior", "always_ask_source") },
                        actionTitle("set_always_proxy") to buildJsonObject { put("type", "set_always_proxy"); put("enabled", true) },
                        actionTitle("clear_cache") to buildJsonObject { put("type", "clear_cache") },
                        actionTitle("check_new_episodes") to buildJsonObject { put("type", "check_new_episodes") },
                        actionTitle("show_notification") to buildJsonObject { put("type", "show_notification"); put("message", "Done") },
                    ),
                    onSelect = onSelect,
                )
            }
            item { Spacer(Modifier.padding(bottom = 16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// PLAYER PROFILE SETTINGS COMPACT CARDS + PICKER SHEET
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileSettingsSection(
    settings: PlayerProfileSettings,
    onChange: (PlayerProfileSettings) -> Unit,
    onAddClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                VesselI18n.tr("profiles.settings_title", "Playback Overrides"),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontWeight = FontWeight.SemiBold,
            )
            VesselOutlinedButton(
                height = 28.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                onClick = onAddClick,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(VesselI18n.tr("profiles.add_setting", "Add Setting"), style = MaterialTheme.typography.labelSmall)
            }
        }

        val hasAny = settings != PlayerProfileSettings()
        if (!hasAny) {
            Text(
                VesselI18n.tr("profiles.no_settings_hint", "Tap 'Add Setting' to override brightness, volume, subtitles, speed, or audio."),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted.copy(alpha = 0.75f),
            )
        }

        settings.brightnessPercent?.let { pct ->
            SettingCard(
                title = actionTitle("set_brightness"),
                onRemove = { onChange(settings.copy(brightnessPercent = null)) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (pct < 0) "$pct% (${VesselI18n.tr("shortcuts.extra_dim", "Dim")})" else "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                    )
                    Slider(
                        value = pct.toFloat(),
                        onValueChange = { onChange(settings.copy(brightnessPercent = it.roundToInt(), useDeviceBrightness = false)) },
                        valueRange = -100f..100f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        settings.useDeviceBrightness?.let { on ->
            SettingCard(
                title = actionTitle("set_device_brightness"),
                onRemove = { onChange(settings.copy(useDeviceBrightness = null)) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VesselChip(label = VesselI18n.tr("common.on", "ON"), selected = on, onClick = { onChange(settings.copy(useDeviceBrightness = true)) })
                    VesselChip(label = VesselI18n.tr("common.off", "OFF"), selected = !on, onClick = { onChange(settings.copy(useDeviceBrightness = false)) })
                }
            }
        }
        settings.volumePercent?.let { pct ->
            SettingCard(
                title = actionTitle("set_volume"),
                onRemove = { onChange(settings.copy(volumePercent = null)) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$pct%", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                    Slider(
                        value = pct.toFloat(),
                        onValueChange = { onChange(settings.copy(volumePercent = it.roundToInt())) },
                        valueRange = 0f..100f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        settings.playbackSpeed?.let { spd ->
            SettingCard(
                title = actionTitle("set_playback_speed"),
                onRemove = { onChange(settings.copy(playbackSpeed = null)) },
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { v ->
                        VesselChip(label = "${v}x", selected = spd == v, onClick = { onChange(settings.copy(playbackSpeed = v)) })
                    }
                }
            }
        }
        settings.aspectMode?.let { mode ->
            SettingCard(
                title = actionTitle("set_aspect_mode"),
                onRemove = { onChange(settings.copy(aspectMode = null)) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("fit" to "Fit", "fill" to "Fill", "zoom" to "Zoom").forEach { (id, lbl) ->
                        VesselChip(label = lbl, selected = mode == id, onClick = { onChange(settings.copy(aspectMode = id)) })
                    }
                }
            }
        }
        settings.subtitlesEnabled?.let { on ->
            SettingCard(
                title = actionTitle("set_subtitles_enabled"),
                onRemove = { onChange(settings.copy(subtitlesEnabled = null)) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VesselChip(label = VesselI18n.tr("common.on", "ON"), selected = on, onClick = { onChange(settings.copy(subtitlesEnabled = true)) })
                    VesselChip(label = VesselI18n.tr("common.off", "OFF"), selected = !on, onClick = { onChange(settings.copy(subtitlesEnabled = false)) })
                }
            }
        }
        settings.preferredSubtitleLanguage?.let { lang ->
            SettingCard(
                title = actionTitle("set_subtitle_language"),
                onRemove = { onChange(settings.copy(preferredSubtitleLanguage = null)) },
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    COMMON_LANGS.forEach { (code, lbl) ->
                        VesselChip(label = lbl, selected = lang == code, onClick = { onChange(settings.copy(preferredSubtitleLanguage = code)) })
                    }
                }
            }
        }
        settings.preferredSubtitleSource?.let { src ->
            SettingCard(
                title = actionTitle("set_subtitle_source"),
                onRemove = { onChange(settings.copy(preferredSubtitleSource = null)) },
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SUBTITLE_CONTAINER_SOURCES.forEach { item ->
                        VesselChip(label = item, selected = src.equals(item, ignoreCase = true), onClick = { onChange(settings.copy(preferredSubtitleSource = item)) })
                    }
                }
            }
        }
        settings.preferredAudioLanguage?.let { lang ->
            SettingCard(
                title = actionTitle("set_audio_language"),
                onRemove = { onChange(settings.copy(preferredAudioLanguage = null)) },
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    COMMON_LANGS.forEach { (code, lbl) ->
                        VesselChip(label = lbl, selected = lang == code, onClick = { onChange(settings.copy(preferredAudioLanguage = code)) })
                    }
                }
            }
        }
        settings.subtitleFontSizePx?.let { px ->
            SettingCard(
                title = actionTitle("set_subtitle_size"),
                onRemove = { onChange(settings.copy(subtitleFontSizePx = null, subtitleBold = null)) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${px}px", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                    Slider(
                        value = px.toFloat(),
                        onValueChange = { onChange(settings.copy(subtitleFontSizePx = it.roundToInt())) },
                        valueRange = 16f..52f,
                        modifier = Modifier.weight(1f),
                    )
                    VesselChip(
                        label = "B",
                        selected = settings.subtitleBold == true,
                        onClick = { onChange(settings.copy(subtitleBold = !(settings.subtitleBold ?: false))) },
                    )
                }
            }
        }
        settings.autoPlayNext?.let { on ->
            SettingCard(
                title = actionTitle("set_auto_play_next"),
                onRemove = { onChange(settings.copy(autoPlayNext = null)) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VesselChip(label = VesselI18n.tr("common.on", "ON"), selected = on, onClick = { onChange(settings.copy(autoPlayNext = true)) })
                    VesselChip(label = VesselI18n.tr("common.off", "OFF"), selected = !on, onClick = { onChange(settings.copy(autoPlayNext = false)) })
                }
            }
        }
    }
}

@Composable
private fun SettingCard(
    title: String,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.bgElevated,
        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp).clickable { onRemove() },
                )
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProfileSettingPickerSheet(
    current: PlayerProfileSettings,
    subtitlesContainerEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelect: (PlayerProfileSettings) -> Unit,
) {
    val palette = LocalVesselPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.bgSurface) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    VesselI18n.tr("profiles.add_setting", "Add Setting"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options = buildList {
                        add(actionTitle("set_brightness") to { current.copy(brightnessPercent = current.brightnessPercent ?: 40, useDeviceBrightness = false) })
                        add(actionTitle("set_device_brightness") to { current.copy(useDeviceBrightness = current.useDeviceBrightness ?: false) })
                        add(actionTitle("set_volume") to { current.copy(volumePercent = current.volumePercent ?: 60) })
                        add(actionTitle("set_playback_speed") to { current.copy(playbackSpeed = current.playbackSpeed ?: 1.0f) })
                        add(actionTitle("set_aspect_mode") to { current.copy(aspectMode = current.aspectMode ?: "fit") })
                        add(actionTitle("set_subtitles_enabled") to { current.copy(subtitlesEnabled = current.subtitlesEnabled ?: true) })
                        add(actionTitle("set_subtitle_language") to { current.copy(preferredSubtitleLanguage = current.preferredSubtitleLanguage ?: "tr") })
                        if (subtitlesContainerEnabled) {
                            add(actionTitle("set_subtitle_source") to { current.copy(preferredSubtitleSource = current.preferredSubtitleSource ?: "OpenSubtitles") })
                        }
                        add(actionTitle("set_audio_language") to { current.copy(preferredAudioLanguage = current.preferredAudioLanguage ?: "ja") })
                        add(actionTitle("set_subtitle_size") to { current.copy(subtitleFontSizePx = current.subtitleFontSizePx ?: 32) })
                        add(actionTitle("set_auto_play_next") to { current.copy(autoPlayNext = current.autoPlayNext ?: true) })
                    }
                    options.forEach { (label, mutator) ->
                        VesselOutlinedButton(
                            height = 34.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            onClick = { onSelect(mutator()) },
                        ) {
                            Text("+ $label", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item { Spacer(Modifier.padding(bottom = 16.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerCategoryGroup(
    title: String,
    items: List<Pair<String, JsonObject>>,
    onSelect: (JsonObject) -> Unit,
) {
    val palette = LocalVesselPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = palette.accent,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (label, obj) ->
                VesselOutlinedButton(
                    height = 34.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    onClick = { onSelect(obj) },
                ) {
                    Text("+ $label", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// LABELS & SUMMARIES
// ---------------------------------------------------------------------------

private fun triggerSummary(trig: JsonElement?): String {
    val obj = trig as? JsonObject ?: return VesselI18n.tr("shortcuts.trig_manual", "Manual")
    return when (obj["type"]?.jsonPrimitive?.content) {
        "app_launch" -> VesselI18n.tr("shortcuts.trig_app_launch", "App Launch")
        "screen_enter" -> "${VesselI18n.tr("shortcuts.trig_screen_enter", "Screen")}: ${obj["screen"]?.jsonPrimitive?.content ?: "home"}"
        "playback_start" -> VesselI18n.tr("shortcuts.trig_playback_start", "Playback Start")
        "playback_end" -> VesselI18n.tr("shortcuts.trig_playback_end", "Playback End")
        else -> VesselI18n.tr("shortcuts.trig_manual", "Manual")
    }
}

private fun conditionTitle(type: String): String = when (type) {
    "media_type_is" -> VesselI18n.tr("shortcuts.cond_media_type", "Media Type")
    "plugin_is" -> VesselI18n.tr("shortcuts.cond_plugin", "Source / Plugin")
    "subtitles_enabled" -> VesselI18n.tr("shortcuts.cond_subtitles_on", "Subtitles Enabled")
    "content_language" -> VesselI18n.tr("shortcuts.cond_content_lang", "Content Language")
    "audio_language" -> VesselI18n.tr("shortcuts.cond_audio_lang", "Audio Language")
    "subtitle_language" -> VesselI18n.tr("shortcuts.cond_sub_lang", "Subtitle Language")
    "time_range" -> VesselI18n.tr("shortcuts.cond_time", "Time Range")
    "network_type" -> VesselI18n.tr("shortcuts.cond_network", "Network")
    "device_mode" -> VesselI18n.tr("shortcuts.cond_device", "Device")
    "is_charging" -> VesselI18n.tr("shortcuts.cond_charging", "Charging Status")
    "battery_below" -> VesselI18n.tr("shortcuts.cond_battery", "Battery Below")
    "orientation" -> VesselI18n.tr("shortcuts.cond_orientation", "Screen Orientation")
    else -> type
}

private fun actionTitle(type: String): String = when (type) {
    "set_brightness" -> VesselI18n.tr("shortcuts.act_brightness", "Set Brightness")
    "set_device_brightness" -> VesselI18n.tr("player.use_device_brightness", "Use Device Brightness")
    "set_volume" -> VesselI18n.tr("shortcuts.act_volume", "Set Volume")
    "set_playback_speed" -> VesselI18n.tr("shortcuts.act_speed", "Playback Speed")
    "set_aspect_mode" -> VesselI18n.tr("shortcuts.act_aspect", "Aspect Ratio")
    "set_subtitles_enabled" -> VesselI18n.tr("shortcuts.act_subs_toggle", "Subtitles On/Off")
    "set_subtitle_size" -> VesselI18n.tr("subtitles.font_size", "Subtitle Size")
    "set_subtitle_language" -> VesselI18n.tr("shortcuts.act_sub_lang", "Subtitle Language")
    "set_subtitle_source" -> VesselI18n.tr("shortcuts.act_sub_source", "Select Subtitle From Source")
    "set_audio_language" -> VesselI18n.tr("shortcuts.act_audio_lang", "Audio Language")
    "set_auto_play_next" -> VesselI18n.tr("shortcuts.act_autoplay_next", "Auto-Play Next")
    "apply_player_profile" -> VesselI18n.tr("shortcuts.act_apply_profile", "Apply Player Profile")
    "apply_theme" -> VesselI18n.tr("shortcuts.act_theme", "Theme")
    "set_play_behavior" -> VesselI18n.tr("settings.play_click", "Play Click")
    "set_always_proxy" -> VesselI18n.tr("settings.always_proxy", "Always Proxy")
    "clear_cache" -> VesselI18n.tr("settings.clear_cache", "Clear Cache")
    "check_new_episodes" -> VesselI18n.tr("shortcuts.act_check_episodes", "Check New Episodes")
    "show_notification" -> VesselI18n.tr("shortcuts.act_notify", "Show Notification")
    else -> type
}

private fun profileSummary(p: PlayerProfile): String {
    val parts = mutableListOf<String>()
    if (p.conditions.isNotEmpty()) parts.add("${p.conditions.size} ${VesselI18n.tr("shortcuts.cond_short", "IF")}")
    p.settings.brightnessPercent?.let { parts.add("${VesselI18n.tr("shortcuts.short_bright", "Bright")} $it%") }
    p.settings.volumePercent?.let { parts.add("${VesselI18n.tr("shortcuts.short_vol", "Vol")} $it%") }
    p.settings.playbackSpeed?.let { parts.add("${it}x") }
    p.settings.aspectMode?.let { parts.add(it.uppercase()) }
    p.settings.preferredAudioLanguage?.let { parts.add("A:$it") }
    p.settings.preferredSubtitleLanguage?.let { parts.add("S:$it") }
    p.settings.preferredSubtitleSource?.let { parts.add("Src:$it") }
    p.settings.subtitleFontSizePx?.let { parts.add("${it}px") }
    return if (parts.isEmpty()) VesselI18n.tr("profiles.no_overrides", "No overrides") else parts.joinToString(" · ")
}

@Composable
private fun VesselTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    VesselOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun VesselChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) palette.accent.copy(alpha = 0.22f) else palette.bgSurface,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border.copy(alpha = 0.5f)),
        modifier = Modifier
            .vesselFocusBorder(RoundedCornerShape(999.dp))
            .clickable { onClick() },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.accent else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
