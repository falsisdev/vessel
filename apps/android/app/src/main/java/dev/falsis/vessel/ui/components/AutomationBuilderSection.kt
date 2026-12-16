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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationBuilderSection(repo: VesselRepository) {
    val palette = LocalVesselPalette.current
    val scope = rememberCoroutineScope()
    val rules by repo.automationRules.collectAsState()
    val themes by repo.themes.collectAsState()

    var editingRuleId by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    // Editor form state
    var ruleName by remember { mutableStateOf("") }
    var triggerType by remember { mutableStateOf("manual") }
    var triggerScreen by remember { mutableStateOf("home") }
    var triggerMediaType by remember { mutableStateOf("") }
    var conditionLogic by remember { mutableStateOf("all") }

    // Conditions
    var useTimeCond by remember { mutableStateOf(false) }
    var timeStartHour by remember { mutableIntStateOf(22) }
    var timeEndHour by remember { mutableIntStateOf(7) }
    var useNetworkCond by remember { mutableStateOf(false) }
    var networkType by remember { mutableStateOf("cellular") }
    var useDeviceCond by remember { mutableStateOf(false) }
    var deviceMode by remember { mutableStateOf("tv") }

    // Actions (chainable list!)
    val draftActions = remember { mutableStateListOf<JsonObject>() }
    var customToastMsg by remember { mutableStateOf("") }

    fun resetEditor() {
        editingRuleId = null
        ruleName = ""
        triggerType = "manual"
        triggerScreen = "home"
        triggerMediaType = ""
        conditionLogic = "all"
        useTimeCond = false
        timeStartHour = 22
        timeEndHour = 7
        useNetworkCond = false
        networkType = "cellular"
        useDeviceCond = false
        deviceMode = "tv"
        draftActions.clear()
        customToastMsg = ""
    }

    fun openEditorFor(rule: AutomationRule?) {
        resetEditor()
        if (rule != null) {
            editingRuleId = rule.id
            ruleName = rule.name
            conditionLogic = rule.conditionLogic
            val trig = rule.trigger as? JsonObject
            triggerType = trig?.get("type")?.jsonPrimitive?.content ?: "manual"
            triggerScreen = trig?.get("screen")?.jsonPrimitive?.content ?: "home"
            triggerMediaType = trig?.get("mediaType")?.jsonPrimitive?.content ?: ""
            rule.conditions.mapNotNull { it as? JsonObject }.forEach { c ->
                when (c["type"]?.jsonPrimitive?.content) {
                    "time_range" -> {
                        useTimeCond = true
                        timeStartHour = c["startHour"]?.jsonPrimitive?.content?.toIntOrNull() ?: 22
                        timeEndHour = c["endHour"]?.jsonPrimitive?.content?.toIntOrNull() ?: 7
                    }
                    "network_type" -> {
                        useNetworkCond = true
                        networkType = c["network"]?.jsonPrimitive?.content ?: "cellular"
                    }
                    "device_mode" -> {
                        useDeviceCond = true
                        deviceMode = c["mode"]?.jsonPrimitive?.content ?: "tv"
                    }
                }
            }
            rule.actions.mapNotNull { it as? JsonObject }.forEach { draftActions.add(it) }
        }
        showEditor = true
    }

    fun triggerLabel(trig: JsonElement?): String {
        val obj = trig as? JsonObject ?: return VesselI18n.tr("shortcuts.trig_manual", "Manual Shortcut")
        return when (obj["type"]?.jsonPrimitive?.content) {
            "app_launch" -> VesselI18n.tr("shortcuts.trig_app_launch", "App Launch")
            "screen_enter" -> "${VesselI18n.tr("shortcuts.trig_screen_enter", "Screen")}: ${obj["screen"]?.jsonPrimitive?.content ?: "home"}"
            "playback_start" -> {
                val mt = obj["mediaType"]?.jsonPrimitive?.content.orEmpty()
                if (mt.isNotBlank()) "${VesselI18n.tr("shortcuts.trig_playback_start", "Playback Start")} ($mt)"
                else VesselI18n.tr("shortcuts.trig_playback_start", "Playback Start")
            }
            "playback_end" -> VesselI18n.tr("shortcuts.trig_playback_end", "Playback End")
            else -> VesselI18n.tr("shortcuts.trig_manual", "Manual Shortcut")
        }
    }

    fun actionSummary(act: JsonObject): String {
        return when (act["type"]?.jsonPrimitive?.content) {
            "apply_theme" -> "${VesselI18n.tr("shortcuts.act_theme", "Theme")}: ${act["themeId"]?.jsonPrimitive?.content ?: ""}"
            "set_device_brightness" -> {
                val on = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                "${VesselI18n.tr("player.use_device_brightness", "Device Brightness")}: ${if (on) "ON" else "OFF"}"
            }
            "set_subtitle_size" -> "${VesselI18n.tr("subtitles.font_size")}: ${act["fontSizePx"]?.jsonPrimitive?.content ?: "32"}px"
            "set_play_behavior" -> "${VesselI18n.tr("settings.play_click")}: ${act["behavior"]?.jsonPrimitive?.content ?: ""}"
            "set_always_proxy" -> "${VesselI18n.tr("settings.always_proxy")}: ${if (act["enabled"]?.jsonPrimitive?.booleanOrNull == true) "ON" else "OFF"}"
            "clear_cache" -> VesselI18n.tr("settings.clear_cache")
            "check_new_episodes" -> VesselI18n.tr("shortcuts.act_check_episodes", "Check New Episodes")
            "show_notification" -> "${VesselI18n.tr("shortcuts.act_notify", "Notify")}: ${act["message"]?.jsonPrimitive?.content ?: ""}"
            else -> act["type"]?.jsonPrimitive?.content ?: "Action"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Quick Templates Card (1-Tap Apple Shortcuts Gallery)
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(VesselI18n.tr("shortcuts.templates_title", "Quick Templates"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    VesselButton(
                        height = 32.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        onClick = { openEditorFor(null) },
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
                            id = "tpl_night_${System.currentTimeMillis()}",
                            name = VesselI18n.tr("shortcuts.tpl_night_cinema", "Night Cinema (22:00-07:00)"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "app_launch") },
                            conditions = listOf(buildJsonObject { put("type", "time_range"); put("startHour", 22); put("endHour", 7) }),
                            actions = listOf(
                                buildJsonObject { put("type", "apply_theme"); put("themeId", "oled-pure-black") },
                                buildJsonObject { put("type", "set_device_brightness"); put("enabled", false) },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_anime_${System.currentTimeMillis() + 1}",
                            name = VesselI18n.tr("shortcuts.tpl_anime_mode", "Anime Big Subtitles"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "playback_start"); put("mediaType", "series") },
                            actions = listOf(
                                buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", 34); put("bold", true) },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_cellular_${System.currentTimeMillis() + 2}",
                            name = VesselI18n.tr("shortcuts.tpl_cellular_ask", "Ask Source on Mobile Data"),
                            enabled = true,
                            trigger = buildJsonObject { put("type", "app_launch") },
                            conditions = listOf(buildJsonObject { put("type", "network_type"); put("network", "cellular") }),
                            actions = listOf(
                                buildJsonObject { put("type", "set_play_behavior"); put("behavior", "always_ask_source") },
                            ),
                        ),
                        AutomationRule(
                            id = "tpl_maint_${System.currentTimeMillis() + 3}",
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
                            height = 32.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            onClick = {
                                scope.launch {
                                    repo.saveAutomationRules(rules + tpl.copy(id = "rule_${System.currentTimeMillis()}"))
                                    repo.notify("+ ${tpl.name}")
                                }
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tpl.name, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Visual Rule Editor Card (shown when creating or editing a rule)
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
                        text = if (editingRuleId == null) VesselI18n.tr("shortcuts.new_rule", "New Rule") else VesselI18n.tr("shortcuts.edit_rule", "Edit Rule"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    VesselOutlinedTextField(
                        value = ruleName,
                        onValueChange = { ruleName = it },
                        placeholder = { Text(VesselI18n.tr("shortcuts.rule_name_placeholder", "Shortcut name…")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 1. WHEN (Trigger)
                    Text(VesselI18n.tr("shortcuts.section_when", "WHEN (Trigger)"), style = MaterialTheme.typography.labelMedium, color = palette.accent, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "manual" to VesselI18n.tr("shortcuts.trig_manual", "Manual Shortcut"),
                            "app_launch" to VesselI18n.tr("shortcuts.trig_app_launch", "App Launch"),
                            "screen_enter" to VesselI18n.tr("shortcuts.trig_screen_enter", "Screen Enter"),
                            "playback_start" to VesselI18n.tr("shortcuts.trig_playback_start", "Playback Start"),
                            "playback_end" to VesselI18n.tr("shortcuts.trig_playback_end", "Playback End"),
                        ).forEach { (key, lbl) ->
                            VesselFilterChip(selected = triggerType == key, onClick = { triggerType = key }, label = lbl)
                        }
                    }
                    if (triggerType == "screen_enter") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("home", "search", "library", "live_tv", "settings").forEach { scr ->
                                VesselFilterChip(selected = triggerScreen == scr, onClick = { triggerScreen = scr }, label = VesselI18n.tr("nav.$scr", scr))
                            }
                        }
                    }
                    if (triggerType == "playback_start") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "" to VesselI18n.tr("common.all", "All"),
                                "movie" to VesselI18n.tr("search.type_movie", "Movies"),
                                "series" to VesselI18n.tr("search.type_series", "Series"),
                                "live" to VesselI18n.tr("nav.live_tv"),
                            ).forEach { (mt, lbl) ->
                                VesselFilterChip(selected = triggerMediaType == mt, onClick = { triggerMediaType = mt }, label = lbl)
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))

                    // 2. IF (Conditions)
                    Text(VesselI18n.tr("shortcuts.section_if", "IF (Optional Conditions)"), style = MaterialTheme.typography.labelMedium, color = palette.accent, fontWeight = FontWeight.Bold)
                    VesselSwitchRow(
                        title = VesselI18n.tr("shortcuts.cond_time_range", "Time of day (22:00–07:00)"),
                        checked = useTimeCond,
                        onCheckedChange = { useTimeCond = it },
                    )
                    if (useTimeCond) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple(22, 7, "22:00–07:00"),
                                Triple(20, 6, "20:00–06:00"),
                                Triple(8, 18, "08:00–18:00"),
                            ).forEach { (s, e, lbl) ->
                                VesselFilterChip(
                                    selected = timeStartHour == s && timeEndHour == e,
                                    onClick = { timeStartHour = s; timeEndHour = e },
                                    label = lbl,
                                )
                            }
                        }
                    }
                    VesselSwitchRow(
                        title = VesselI18n.tr("shortcuts.cond_network", "Network type"),
                        checked = useNetworkCond,
                        onCheckedChange = { useNetworkCond = it },
                    )
                    if (useNetworkCond) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VesselFilterChip(selected = networkType == "wifi", onClick = { networkType = "wifi" }, label = "Wi-Fi")
                            VesselFilterChip(selected = networkType == "cellular", onClick = { networkType = "cellular" }, label = VesselI18n.tr("shortcuts.net_cellular", "Mobile Data"))
                        }
                    }
                    VesselSwitchRow(
                        title = VesselI18n.tr("shortcuts.cond_device", "Device type"),
                        checked = useDeviceCond,
                        onCheckedChange = { useDeviceCond = it },
                    )
                    if (useDeviceCond) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("phone", "tablet", "tv").forEach { dm ->
                                VesselFilterChip(selected = deviceMode == dm, onClick = { deviceMode = dm }, label = VesselI18n.tr("settings.device_mode_$dm", dm))
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f))

                    // 3. DO (Chainable Actions)
                    Text(VesselI18n.tr("shortcuts.section_do", "DO (Actions — chainable)"), style = MaterialTheme.typography.labelMedium, color = palette.accent, fontWeight = FontWeight.Bold)
                    if (draftActions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            draftActions.forEachIndexed { idx, act ->
                                Surface(shape = RoundedCornerShape(8.dp), color = palette.bgElevated) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${idx + 1}. ${actionSummary(act)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        VesselCompactIconButton(size = 26.dp, onClick = { draftActions.removeAt(idx) }) {
                                            Icon(Icons.Default.Delete, contentDescription = VesselI18n.tr("common.remove"), tint = palette.danger, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val firstDarkTheme = themes.firstOrNull { it.isDark }?.id ?: "catppuccin-mocha"
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "apply_theme"); put("themeId", firstDarkTheme) }) },
                        ) { Text("+ ${VesselI18n.tr("shortcuts.act_theme", "Theme")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "set_device_brightness"); put("enabled", false) }) },
                        ) { Text("+ ${VesselI18n.tr("player.use_device_brightness", "Brightness")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "set_subtitle_size"); put("fontSizePx", 34); put("bold", true) }) },
                        ) { Text("+ ${VesselI18n.tr("subtitles.font_size")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "set_play_behavior"); put("behavior", "always_ask_source") }) },
                        ) { Text("+ ${VesselI18n.tr("settings.play_ask")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "set_always_proxy"); put("enabled", true) }) },
                        ) { Text("+ ${VesselI18n.tr("settings.always_proxy")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "clear_cache") }) },
                        ) { Text("+ ${VesselI18n.tr("settings.clear_cache")}", style = MaterialTheme.typography.labelSmall) }
                        VesselOutlinedButton(
                            height = 30.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            onClick = { draftActions.add(buildJsonObject { put("type", "check_new_episodes") }) },
                        ) { Text("+ ${VesselI18n.tr("shortcuts.act_check_episodes", "Check Episodes")}", style = MaterialTheme.typography.labelSmall) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        VesselOutlinedTextField(
                            value = customToastMsg,
                            onValueChange = { customToastMsg = it },
                            placeholder = { Text(VesselI18n.tr("shortcuts.act_notify_hint", "Custom notification message…")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        VesselOutlinedButton(
                            enabled = customToastMsg.isNotBlank(),
                            onClick = {
                                draftActions.add(buildJsonObject { put("type", "show_notification"); put("message", customToastMsg.trim()) })
                                customToastMsg = ""
                            },
                        ) { Text("+") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        VesselTextButton(onClick = { showEditor = false; resetEditor() }) {
                            Text(VesselI18n.tr("common.cancel"))
                        }
                        VesselButton(
                            enabled = ruleName.isNotBlank() && draftActions.isNotEmpty(),
                            onClick = {
                                val trigObj = buildJsonObject {
                                    put("type", triggerType)
                                    if (triggerType == "screen_enter") put("screen", triggerScreen)
                                    if (triggerType == "playback_start" && triggerMediaType.isNotBlank()) put("mediaType", triggerMediaType)
                                }
                                val conds = buildList<JsonElement> {
                                    if (useTimeCond) add(buildJsonObject { put("type", "time_range"); put("startHour", timeStartHour); put("endHour", timeEndHour) })
                                    if (useNetworkCond) add(buildJsonObject { put("type", "network_type"); put("network", networkType) })
                                    if (useDeviceCond) add(buildJsonObject { put("type", "device_mode"); put("mode", deviceMode) })
                                }
                                val newRule = AutomationRule(
                                    id = editingRuleId ?: "rule_${System.currentTimeMillis()}",
                                    name = ruleName.trim(),
                                    enabled = true,
                                    trigger = trigObj,
                                    conditionLogic = conditionLogic,
                                    conditions = conds,
                                    actions = draftActions.toList(),
                                )
                                val nextList = if (editingRuleId != null) {
                                    rules.map { if (it.id == editingRuleId) newRule else it }
                                } else {
                                    rules + newRule
                                }
                                scope.launch {
                                    repo.saveAutomationRules(nextList)
                                    repo.notify(VesselI18n.tr("common.save"))
                                }
                                showEditor = false
                                resetEditor()
                            },
                        ) {
                            Text(VesselI18n.tr("common.save"))
                        }
                    }
                }
            }
        }

        // Saved Rules List
        Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${VesselI18n.tr("v066.shortcuts_title")} (${rules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (rules.isEmpty()) {
                    Text(
                        text = VesselI18n.tr("shortcuts.empty_hint", "No shortcuts yet. Pick a template above or create a custom rule."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                    )
                } else {
                    rules.forEachIndexed { idx, r ->
                        if (idx > 0) HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${triggerLabel(r.trigger)} · ${r.actions.size} ${VesselI18n.tr("shortcuts.actions_count", "actions")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }
                                VesselCompactIconButton(
                                    size = 32.dp,
                                    containerColor = palette.accent.copy(alpha = 0.16f),
                                    onClick = { scope.launch { repo.runAutomationRuleNow(r) } },
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = VesselI18n.tr("shortcuts.run_now", "Run now"), tint = palette.accent, modifier = Modifier.size(17.dp))
                                }
                                VesselCompactIconButton(
                                    size = 32.dp,
                                    containerColor = palette.bgElevated,
                                    onClick = { openEditorFor(r) },
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = VesselI18n.tr("shortcuts.edit_rule", "Edit"), tint = palette.textPrimary, modifier = Modifier.size(15.dp))
                                }
                                Switch(
                                    checked = r.enabled,
                                    onCheckedChange = { on ->
                                        val next = rules.map { if (it.id == r.id) it.copy(enabled = on) else it }
                                        scope.launch { repo.saveAutomationRules(next) }
                                    },
                                )
                                VesselCompactIconButton(
                                    size = 30.dp,
                                    onClick = { scope.launch { repo.saveAutomationRules(rules.filterNot { it.id == r.id }) } },
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = VesselI18n.tr("common.remove"), tint = palette.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (r.actions.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    r.actions.mapNotNull { it as? JsonObject }.forEach { act ->
                                        Surface(shape = RoundedCornerShape(999.dp), color = palette.bgElevated) {
                                            Text(
                                                text = actionSummary(act),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
