package dev.falsis.vessel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.parseHexColor
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

private const val MAX_RENDER_DEPTH = 16

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content

private fun JsonObject.bool(key: String, fallback: Boolean = false): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull ?: fallback

private fun JsonObject.intVal(key: String, fallback: Int = 0): Int =
    (this[key] as? JsonPrimitive)?.intOrNull ?: fallback

private fun JsonObject.floatVal(key: String, fallback: Float = 0f): Float =
    (this[key] as? JsonPrimitive)?.floatOrNull ?: fallback

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.arr(key: String): JsonArray =
    (this[key] as? JsonArray) ?: JsonArray(emptyList())

@Composable
fun PluginDslComposeRenderer(
    node: JsonObject,
    onAction: (JsonObject) -> Unit,
    onInteract: (actionId: String, payload: JsonObject) -> Unit,
    modifier: Modifier = Modifier,
    depth: Int = 0,
) {
    if (depth > MAX_RENDER_DEPTH) return
    val palette = LocalVesselPalette.current
    val type = node.str("type").orEmpty()

    when (type) {
        "column" -> {
            val gap = (node.intVal("gap", 8)).dp
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                node.arr("children").forEach { child ->
                    (child as? JsonObject)?.let {
                        PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                    }
                }
            }
        }

        "row" -> {
            val gap = (node.intVal("gap", 8)).dp
            val wrap = node.bool("wrap", false)
            if (wrap) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    node.arr("children").forEach { child ->
                        (child as? JsonObject)?.let {
                            PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                        }
                    }
                }
            } else {
                Row(
                    modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    node.arr("children").forEach { child ->
                        (child as? JsonObject)?.let {
                            PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                        }
                    }
                }
            }
        }

        "grid" -> {
            val cols = node.intVal("cols", 2).coerceIn(1, 4)
            val gap = (node.intVal("gap", 8)).dp
            val children = node.arr("children").mapNotNull { it as? JsonObject }
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                children.chunked(cols).forEach { rowNodes ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        rowNodes.forEach { child ->
                            Box(modifier = Modifier.weight(1f)) {
                                PluginDslComposeRenderer(child, onAction, onInteract, depth = depth + 1)
                            }
                        }
                        repeat(cols - rowNodes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        "card" -> {
            val accent = node.str("accent")?.let { parseHexColor(it, palette.border) }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.bgSurface,
                border = BorderStroke(1.dp, (accent ?: palette.border).copy(alpha = 0.55f)),
                modifier = modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    node.str("title")?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    node.str("subtitle")?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    }
                    node.obj("child")?.let {
                        PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                    }
                }
            }
        }

        "tabs" -> {
            val tabs = node.arr("tabs").mapNotNull { it as? JsonObject }
            if (tabs.isNotEmpty()) {
                var selectedId by remember(tabs) {
                    mutableStateOf(node.str("activeId") ?: tabs.first().str("id").orEmpty())
                }
                Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tabs.forEach { tab ->
                            val id = tab.str("id").orEmpty()
                            VesselFilterChip(
                                selected = selectedId == id,
                                onClick = { selectedId = id },
                                label = tab.str("label").orEmpty(),
                            )
                        }
                    }
                    val current = tabs.firstOrNull { it.str("id") == selectedId } ?: tabs.first()
                    current.obj("content")?.let {
                        PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                    }
                }
            }
        }

        "accordion" -> {
            var expanded by remember { mutableStateOf(node.bool("expanded", false)) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.bgElevated.copy(alpha = 0.55f),
                modifier = modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .vesselFocusBorder(RoundedCornerShape(8.dp))
                            .clickable { expanded = !expanded }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(node.str("title").orEmpty(), fontWeight = FontWeight.SemiBold)
                        Text(if (expanded) "−" else "+", color = palette.accent, fontWeight = FontWeight.Bold)
                    }
                    AnimatedVisibility(visible = expanded) {
                        node.obj("child")?.let {
                            Box(modifier = Modifier.padding(top = 8.dp)) {
                                PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1)
                            }
                        }
                    }
                }
            }
        }

        "split_pane" -> {
            Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    node.obj("left")?.let { PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1) }
                }
                Box(modifier = Modifier.weight(1f)) {
                    node.obj("right")?.let { PluginDslComposeRenderer(it, onAction, onInteract, depth = depth + 1) }
                }
            }
        }

        "scroll_row", "media_card_row" -> {
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                node.str("title")?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (type == "media_card_row") {
                        node.arr("items").mapNotNull { it as? JsonObject }.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.bgElevated,
                                modifier = Modifier
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .vesselFocusBorder(RoundedCornerShape(10.dp))
                                    .clickable { item.obj("action")?.let(onAction) },
                            ) {
                                Column {
                                    item.str("poster")?.let { url ->
                                        AsyncImage(
                                            model = url,
                                            contentDescription = item.str("title"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(158.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.padding(7.dp)) {
                                        Text(
                                            item.str("title").orEmpty(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        item.str("subtitle")?.let {
                                            Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        node.arr("children").mapNotNull { it as? JsonObject }.forEach { child ->
                            PluginDslComposeRenderer(child, onAction, onInteract, depth = depth + 1)
                        }
                    }
                }
            }
        }

        "hero_banner" -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.bgElevated,
                modifier = modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(node.str("title").orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    node.str("subtitle")?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                    node.str("ctaLabel")?.let { cta ->
                        VesselButton(onClick = { node.obj("action")?.let(onAction) }) {
                            Text(cta)
                        }
                    }
                }
            }
        }

        "stat_tile" -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.bgElevated.copy(alpha = 0.7f),
                modifier = modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(node.str("label").orEmpty(), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text(node.str("value").orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    node.str("delta")?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                }
            }
        }

        "progress_bar" -> {
            val pct = (node.intVal("percent", 0).coerceIn(0, 100)) / 100f
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    node.str("label")?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    node.str("valueLabel")?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted) }
                }
                LinearProgressIndicator(
                    progress = { pct },
                    color = palette.accent,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                )
            }
        }

        "sparkline" -> {
            val vals = node.arr("values").mapNotNull { (it as? JsonPrimitive)?.floatOrNull }
            val accentColor = palette.accent
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                node.str("label")?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted) }
                if (vals.size >= 2) {
                    val minV = vals.minOrNull() ?: 0f
                    val maxV = vals.maxOrNull() ?: 1f
                    val span = (maxV - minV).coerceAtLeast(0.001f)
                    Canvas(modifier = Modifier.fillMaxWidth().height(38.dp)) {
                        val path = Path()
                        vals.forEachIndexed { idx, v ->
                            val x = idx.toFloat() / (vals.size - 1).coerceAtLeast(1) * size.width
                            val y = size.height - ((v - minV) / span) * (size.height - 6.dp.toPx()) - 3.dp.toPx()
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = accentColor, style = Stroke(width = 2.dp.toPx()))
                    }
                }
            }
        }

        "key_value_table" -> {
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                node.arr("rows").mapNotNull { it as? JsonObject }.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.str("key").orEmpty(), style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                        Text(row.str("value").orEmpty(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    HorizontalDivider(color = palette.border.copy(alpha = 0.25f))
                }
            }
        }

        "badge" -> {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.accent.copy(alpha = 0.16f),
                modifier = modifier,
            ) {
                Text(
                    node.str("text").orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        "live_dot" -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                Text(node.str("label").orEmpty(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        "markdown_text" -> {
            Text(node.str("content").orEmpty(), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
        }

        "poster_thumb" -> {
            node.str("url")?.let { url ->
                AsyncImage(
                    model = url,
                    contentDescription = node.str("alt"),
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                        .width(96.dp)
                        .height(142.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .vesselFocusBorder(RoundedCornerShape(8.dp))
                        .clickable(enabled = node.obj("action") != null) {
                            node.obj("action")?.let(onAction)
                        },
                )
            }
        }

        "timeline", "calendar_grid" -> {
            val entries = (if (type == "timeline") node.arr("entries") else node.arr("days"))
                .mapNotNull { it as? JsonObject }
            Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                node.str("heading")?.let {
                    Text(it, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                entries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = palette.bgElevated.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .vesselFocusBorder(RoundedCornerShape(9.dp))
                            .clickable(enabled = entry.obj("action") != null) {
                                entry.obj("action")?.let(onAction)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(entry.str("timeLabel").orEmpty(), style = MaterialTheme.typography.labelSmall, color = palette.accent, fontWeight = FontWeight.Bold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.str("title").orEmpty(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                entry.str("subtitle")?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = palette.textMuted) }
                            }
                            if (entry.bool("live", false)) {
                                Text("CANLI", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        "countdown" -> {
            val targetMs = (node["targetEpochMs"] as? JsonPrimitive)?.longOrNull ?: 0L
            val diffMins = remember(targetMs) { ((targetMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L) }
            Surface(shape = RoundedCornerShape(9.dp), color = palette.bgElevated) {
                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(node.str("label").orEmpty(), style = MaterialTheme.typography.labelMedium)
                    Text("${diffMins} dk", style = MaterialTheme.typography.labelMedium, color = palette.accent, fontWeight = FontWeight.Bold)
                }
            }
        }

        "button" -> {
            val variant = node.str("variant")
            if (variant == "primary") {
                VesselButton(onClick = { node.obj("action")?.let(onAction) }) {
                    Text(node.str("label").orEmpty())
                }
            } else {
                VesselOutlinedButton(onClick = { node.obj("action")?.let(onAction) }) {
                    Text(node.str("label").orEmpty())
                }
            }
        }

        "button_group" -> {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                node.arr("buttons").mapNotNull { it as? JsonObject }.forEach { btn ->
                    PluginDslComposeRenderer(btn, onAction, onInteract, depth = depth + 1)
                }
            }
        }

        "search_box" -> {
            var q by remember(node) { mutableStateOf(node.str("value").orEmpty()) }
            val actionId = node.str("actionId").orEmpty()
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VesselOutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text(node.str("placeholder").orEmpty()) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                VesselButton(onClick = {
                    onInteract(actionId, buildJsonObject { put("query", q) })
                }) {
                    Text("Ara")
                }
            }
        }

        "filter_chips", "select" -> {
            val actionId = node.str("actionId").orEmpty()
            val selected = node.str("selected") ?: node.str("value")
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                node.arr("options").mapNotNull { it as? JsonObject }.forEach { opt ->
                    val valStr = opt.str("value").orEmpty()
                    VesselFilterChip(
                        selected = selected == valStr,
                        onClick = {
                            onInteract(actionId, buildJsonObject { put("value", valStr) })
                        },
                        label = opt.str("label").orEmpty(),
                    )
                }
            }
        }

        "toggle" -> {
            var checked by remember(node) { mutableStateOf(node.bool("checked", false)) }
            val actionId = node.str("actionId").orEmpty()
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(node.str("label").orEmpty(), style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = checked,
                    onCheckedChange = {
                        checked = it
                        onInteract(actionId, buildJsonObject { put("checked", it) })
                    },
                )
            }
        }

        "slider" -> {
            val min = node.floatVal("min", 0f)
            val max = node.floatVal("max", 100f).coerceAtLeast(min + 1f)
            var current by remember(node) { mutableStateOf(node.floatVal("value", min)) }
            val actionId = node.str("actionId").orEmpty()
            Column(modifier = modifier.fillMaxWidth()) {
                Text("${node.str("label").orEmpty()}: ${current.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = current,
                    valueRange = min..max,
                    onValueChange = { current = it },
                    onValueChangeFinished = {
                        onInteract(actionId, buildJsonObject { put("value", current.toDouble()) })
                    },
                )
            }
        }

        "spacer" -> Spacer(Modifier.height((node.intVal("sizePx", 8)).dp))

        else -> {
            node.str("title")?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
        }
    }
}
