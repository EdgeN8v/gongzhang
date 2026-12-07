package com.gongzhang.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.gongzhang.app.Vm
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import androidx.compose.ui.zIndex
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import java.time.YearMonth

val Brand = Color(0xFF1F5F8B)
private val BrandDark = Color(0xFF4A9BD1)

@Composable
fun GzTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    // surfaceTint = the surface colour: dialogs and menus stay plain instead of being washed with the accent colour.
    val scheme = if (dark) darkColorScheme(primary = BrandDark, onPrimary = Color(0xFF0B1620), background = Color(0xFF11161B), surface = Color(0xFF1A2128), surfaceTint = Color(0xFF1A2128), surfaceVariant = Color(0xFF222B33), surfaceContainer = Color(0xFF1A2128), surfaceContainerHigh = Color(0xFF212932), surfaceContainerHighest = Color(0xFF27313B), primaryContainer = Color(0xFF1F2D3A), onPrimaryContainer = BrandDark, secondary = BrandDark, secondaryContainer = Color(0xFF263B4D), onSecondaryContainer = Color(0xFFCFE6F7), outlineVariant = Color(0xFF2B343D))
    else lightColorScheme(primary = Brand, onPrimary = Color.White, background = Color(0xFFF5F6F8), surface = Color.White, surfaceTint = Color.White, onSurface = Color(0xFF1C1E21), surfaceVariant = Color(0xFFF1F3F5), surfaceContainerLow = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White, primaryContainer = Color(0xFFE8F0F6), onPrimaryContainer = Brand, secondary = Brand, secondaryContainer = Color(0xFFE3EEF7), onSecondaryContainer = Color(0xFF123F5E), outline = Color(0xFFC6CCD2), outlineVariant = Color(0xFFECEEF0))
    val base = Typography()
    MaterialTheme(
        colorScheme = scheme,
        typography = base.copy(
            bodyLarge = base.bodyLarge.copy(fontSize = 18.sp), bodyMedium = base.bodyMedium.copy(fontSize = 16.sp),
            bodySmall = base.bodySmall.copy(fontSize = 14.sp), titleMedium = base.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
        ),
        content = {
            content()
            datePick?.let { (current, onPicked) -> DateDialog(current, onPicked) { datePick = null } }
        },
    )
}

@Composable
fun SectionCard(step: Int?, title: String, sum: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (step != null) {
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("$step", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (sum != null) Text(sum, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .8f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f), fontSize = 14.sp, modifier = modifier)

@Composable
fun BigButton(text: String, primary: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (primary) Button(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
    else FilledTonalButton(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun AddButton(text: String, onClick: () -> Unit) =
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(top = 6.dp)) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }

/** Tap-to-pick buttons in an even grid: three to a row for short words (names), two for longer ones (vehicles). */
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T?, onReorder: ((List<T>) -> Unit)? = null, onPick: (T) -> Unit) {
    val drag = rememberDragOrder(options.map { it.first })
    val names = options.toMap()
    val columns = if (options.all { it.second.length <= 4 }) 3 else 2
    Column(if (onReorder != null) Modifier.dragArea(drag, onReorder) else Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        drag.keys.mapNotNull { k -> names[k]?.let { k to it } }.chunked(columns).forEach { line ->
            Row(Modifier.zIndex(if (line.any { drag.onTop(it.first) }) 1f else 0f).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEach { (key, label) ->
                    val on = key == selected
                    Surface(
                        onClick = { onPick(key) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).dragItem(drag, key),
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ) { Box(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), contentAlignment = Alignment.Center) { Text(label, fontSize = 15.sp, textAlign = TextAlign.Center) } }
                }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A soft rounded box with its small label always on top, typed or not, so nothing jumps around. */
@Composable
private fun BoxField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier, keyboard: KeyboardOptions) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true, keyboardOptions = keyboard,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp))
                    .background(if (focused) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(label, fontSize = 14.sp, maxLines = 1, color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                Box(Modifier.fillMaxWidth().heightIn(min = 28.dp), contentAlignment = Alignment.CenterStart) { inner() }
            }
        },
    )
}

@Composable
fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = true) =
    BoxField(label, value, { v -> onChange(v.filter { it.isDigit() || (decimal && it == '.') }) }, modifier, KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))

@Composable
fun TextField2(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) =
    BoxField(label, value, onChange, modifier, KeyboardOptions.Default)

/** A form in a dialog: scrollable body, big save button, optional delete. */
@Composable
fun FormDialog(
    title: String, onDismiss: () -> Unit, saveText: String = "保存", onSave: () -> Unit,
    extra: (@Composable () -> Unit)? = null, onDelete: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            val scroll = rememberScrollState()
            CompositionLocalProvider(LocalDragScroll provides scroll) {
                Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
            }
        },
        confirmButton = {
            // Two tidy lines instead of letting the buttons wrap: the main actions, then delete / cancel.
            Column(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (extra != null) Box(Modifier.weight(1f), propagateMinConstraints = true) { extra() }
                    Button(onClick = onSave, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(saveText, fontSize = 17.sp) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    if (onDelete != null) TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error, fontSize = 16.sp) }
                    TextButton(onClick = onDismiss) { Text("取消", fontSize = 16.sp) }
                }
            }
        },
    )
}

private var datePick by mutableStateOf<Pair<String, (String) -> Unit>?>(null)

/** Opens the app's own calendar (drawn by GzTheme). */
fun pickDate(current: String, onPicked: (String) -> Unit) { datePick = current to onPicked }

/** One tap on a day picks it and closes. Weeks start on Monday. */
@Composable
private fun DateDialog(current: String, onPicked: (String) -> Unit, onDismiss: () -> Unit) {
    val chosen = LocalDate.parse(current)
    val today = LocalDate.now()
    var month by remember(current) { mutableStateOf(YearMonth.from(chosen)) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上个月", Modifier.size(32.dp)) }
                    Text("${month.year}年${month.monthValue}月", fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "下个月", Modifier.size(32.dp)) }
                }
                Row(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    "一二三四五六日".forEach { Muted("$it", Modifier.weight(1f).wrapContentWidth()) }
                }
                val lead = month.atDay(1).dayOfWeek.value - 1
                // Always six rows, so the buttons do not jump when the month changes.
                repeat(6) { week ->
                    Row {
                        repeat(7) { col ->
                            val n = week * 7 + col - lead + 1
                            Box(Modifier.weight(1f).height(46.dp), contentAlignment = Alignment.Center) {
                                if (n in 1..month.lengthOfMonth()) {
                                    val day = month.atDay(n)
                                    Box(
                                        Modifier.size(42.dp).clip(CircleShape)
                                            .background(if (day == chosen) MaterialTheme.colorScheme.primary else if (day == today) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                            .clickable { onPicked(day.toString()); onDismiss() },
                                        contentAlignment = Alignment.Center,
                                    ) { Text("$n", fontSize = 18.sp, color = if (day == chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onPicked(today.toString()); onDismiss() }) { Text("今天", fontSize = 18.sp) }
                    TextButton(onClick = onDismiss) { Text("取消", fontSize = 18.sp) }
                }
            }
        }
    }
}

fun fmtNum(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()

/** Pull down anywhere on a page: sends what is queued, fetches the server's copy and looks for a newer app version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefresh(vm: Vm, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    if (state.isRefreshing) {
        LaunchedEffect(Unit) {
            vm.sync()
            vm.checkUpdate(force = true)
            state.endRefresh()
        }
    }
    Box(modifier.clipToBounds().nestedScroll(state.nestedScrollConnection)) {
        content()
        PullToRefreshContainer(state, Modifier.align(Alignment.TopCenter))
    }
}

/** The five characters after the province letters of a plate, one box each. One real text field sits invisibly on top, so typing and deleting just work. */
@Composable
fun PlateInput(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value, onValueChange = { v -> onChange(v.uppercase().filter { it.isLetterOrDigit() }.take(5)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
        textStyle = TextStyle(fontSize = 24.sp, color = Color.Transparent), cursorBrush = SolidColor(Color.Transparent), modifier = modifier,
        decorationBox = { inner ->
            Box {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(5) { i ->
                        val on = i == value.length.coerceAtMost(4)
                        Box(
                            Modifier.weight(1f).height(56.dp).border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
                            contentAlignment = Alignment.Center,
                        ) { Text(value.getOrNull(i)?.toString().orEmpty(), fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                    }
                }
                Box(Modifier.matchParentSize().alpha(0f)) { inner() }
            }
        },
    )
}
