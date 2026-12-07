package com.gongzhang.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gongzhang.app.Vm
import com.gongzhang.app.data.*
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.round

private val KIND_NAME = mapOf("fuel" to "加油", "repair" to "维修费", "hired" to "外雇车", "other" to "其他费用", "overtime" to "加班费")

private sealed interface Dlg {
    data class EntryD(val kind: String, val existing: Entry?, val key: Int = 0) : Dlg
    data class HaulD(val existing: Haul?) : Dlg
    data object AttD : Dlg
}

@Composable
fun TodayScreen(vm: Vm) {
    val context = LocalContext.current
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var sharing by remember { mutableStateOf(false) }
    val d = vm.day
    val today = LocalDate.now().toString()
    var open by remember { mutableStateOf(setOf<String>()) }
    fun toggle(k: String) { open = if (k in open) open - k else open + k }
    val soft = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f)

    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.date = LocalDate.parse(vm.date).minusDays(1).toString() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.KeyboardArrowLeft, "前一天", modifier = Modifier.size(30.dp)) }
                    Column(Modifier.weight(1f).clickable { pickDate(vm.date) { vm.date = it } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val rel = when (vm.date) { today -> " · 今天"; LocalDate.parse(today).minusDays(1).toString() -> " · 昨天"; else -> "" }
                        Text("${cnDate(vm.date)} ${weekOf(vm.date)}$rel ▾", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = { vm.date = LocalDate.parse(vm.date).plusDays(1).toString() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.KeyboardArrowRight, "后一天", modifier = Modifier.size(30.dp)) }
                }
                Text(yuan(d.total), fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Text("当天合计" + if (vm.syncText.isNotBlank()) " · ${vm.syncText}" else "", fontSize = 13.sp, color = soft)
                if (vm.date != today) TextButton(onClick = { vm.date = today }) { Text("回到今天", fontSize = 15.sp) }
            }
        }
        if (vm.syncing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp)) else HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PullRefresh(vm, Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                if (!vm.hasData) {
                    SectionCard(null, "还没有数据") { Muted("第一次需要联网。连上网络后，在这个页面往下拉刷新。"); Spacer(Modifier.height(8.dp)); BigButton("刷新", false) { vm.refresh() } }
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        AttendanceRows(d, "att" in open, { toggle("att") }) { dlg = Dlg.AttD }
                        Line(); EntryRows(d, "fuel", "fuel" in open, { toggle("fuel") }) { dlg = Dlg.EntryD("fuel", it) }
                        Line(); HaulRows(d, "haul" in open, { toggle("haul") }) { dlg = Dlg.HaulD(it) }
                        for (kind in listOf("repair", "hired", "other", "overtime")) { Line(); EntryRows(d, kind, kind in open, { toggle(kind) }) { dlg = Dlg.EntryD(kind, it) } }
                    }
                }
            }
        }
        if (vm.hasData) Button(onClick = { sharing = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(52.dp)) {
            Icon(Icons.Filled.Share, null); Spacer(Modifier.width(10.dp)); Text("分享到微信", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    if (sharing) ShareDayDialog(vm) { sharing = false }

    when (val x = dlg) {
        is Dlg.EntryD -> key(x.key) { EntryDialog(vm, x.kind, x.existing, { dlg = null }) { again -> dlg = if (again) Dlg.EntryD(x.kind, null, x.key + 1) else null } }
        is Dlg.HaulD -> HaulDialog(vm, x.existing) { dlg = null }
        Dlg.AttD -> AttendanceDialog(vm) { dlg = null }
        null -> {}
    }
}

@Composable
private fun Line() = HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)

/**
 * One category of the day. With something recorded, tapping the row folds the details open and shut and the button on the
 * right records more; with nothing recorded the whole row records.
 */
@Composable
private fun CategoryRow(title: String, sub: String?, value: String?, expanded: Boolean, onToggle: () -> Unit, onAction: () -> Unit) {
    val has = sub != null
    val soft = MaterialTheme.colorScheme.onSurface.copy(alpha = .5f)
    Row(Modifier.fillMaxWidth().clickable(onClick = if (has) onToggle else onAction).heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                if (has) Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (expanded) "收起" else "展开", tint = soft, modifier = Modifier.padding(start = 2.dp).size(22.dp))
            }
            if (sub != null) Muted(sub)
        }
        if (value != null) Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 10.dp))
        FilledTonalIconButton(onClick = onAction, modifier = Modifier.size(38.dp)) { Icon(Icons.Filled.Add, "记$title", modifier = Modifier.size(22.dp)) }
    }
}

/** A recorded line inside an opened category; tap to change it. */
@Composable
private fun Item(name: String, sub: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(name, fontSize = 17.sp); if (sub.isNotBlank()) Muted(sub) }
        Text(value, fontSize = 17.sp)
    }
}

@Composable
private fun AttendanceRows(d: Day, expanded: Boolean, onToggle: () -> Unit, openList: () -> Unit) {
    val here = d.att.filter { it.factor > 0 }
    val half = here.count { it.factor < 1 }
    val sub = "到 ${here.size} 人" + if (half > 0) " · 半天 $half 人" else ""
    CategoryRow("出勤", sub.takeIf { here.isNotEmpty() }, if (here.isEmpty()) "" else yuan(d.labor), expanded, onToggle, openList)
    if (expanded) here.forEach { a -> Item(a.name, "", if (a.factor < 1) "半天" else "全天", openList) }
}

/** Roll call: everybody on the payroll, nobody ticked until recorded. Tick who came, tap 确定. */
@Composable
private fun AttendanceDialog(vm: Vm, onDismiss: () -> Unit) {
    val have = remember { vm.day.att.associateBy { it.resourceId } }
    val people = remember { vm.res.filter { !it.isVehicle && (it.active || have.containsKey(it.id)) } }
    val states = remember { mutableStateMapOf<Int, Double>().also { m -> people.forEach { m[it.id] = have[it.id]?.factor ?: 0.0 } } }
    val groups = remember { people.groupBy { it.category.ifBlank { if (it.isVehicle) "车辆" else "其他" } } }
    val here = states.values.count { it > 0 }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.9f)) {
            Column(Modifier.padding(top = 16.dp)) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${cnDate(vm.date)} 出勤", style = MaterialTheme.typography.titleMedium)
                        Muted("到 $here / 共 ${people.size}，来的打勾")
                    }
                    TextButton(onClick = { people.forEach { states[it.id] = 1.0 } }) { Text("全部勾选", fontSize = 15.sp) }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) {
                    groups.forEach { (cat, list) ->
                        item(key = "h$cat") {
                            val allOn = list.all { (states[it.id] ?: 0.0) > 0 }
                            Row(Modifier.fillMaxWidth().clickable { list.forEach { states[it.id] = if (allOn) 0.0 else 1.0 } }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("$cat（${list.count { (states[it.id] ?: 0.0) > 0 }}/${list.size}）", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                                Text(if (allOn) "整组取消" else "整组勾选", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        items(list.size, key = { list[it].id }) { i ->
                            val r = list[i]
                            val f = states[r.id] ?: 0.0
                            Row(Modifier.fillMaxWidth().clickable { states[r.id] = if (f > 0) 0.0 else 1.0 }.padding(start = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = f > 0, onCheckedChange = { states[r.id] = if (it) 1.0 else 0.0 })
                                Text(r.name, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1, color = if (f > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = .45f))
                                if (f > 0) FilterChip(selected = f < 1, onClick = { states[r.id] = if (f < 1) 1.0 else 0.5 }, label = { Text("半天") })
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 52.dp)) { Text("取消", fontSize = 17.sp) }
                    Button(onClick = { vm.saveAttendance(states.toMap()); onDismiss() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("确定（到 $here 个）", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun EntryRows(d: Day, kind: String, expanded: Boolean, onToggle: () -> Unit, open: (Entry?) -> Unit) {
    val list = d.entries.filter { it.kind == kind }
    val sub = if (list.isEmpty()) null else if (kind == "fuel") "${list.size} 笔 · ${money(list.sumOf { it.qty ?: 0.0 })} 升" else "${list.size} 笔"
    CategoryRow(KIND_NAME[kind]!!, sub, if (list.isNotEmpty()) yuan(list.sumOf { it.amount }) else null, expanded, onToggle) { open(null) }
    if (expanded) list.forEach { e ->
        val name = if (kind == "other" || kind == "hired") e.note.ifBlank { KIND_NAME[kind]!! } else e.resourceName.ifBlank { e.note.ifBlank { KIND_NAME[kind]!! } }
        val detail = if (kind == "fuel") "${money(e.qty ?: 0.0)} 升 × ${money(e.price ?: 0.0)} 元" else if (kind != "other" && kind != "hired" && e.resourceName.isNotBlank()) e.note else ""
        Item(name, detail, yuan(e.amount)) { open(e) }
    }
}

@Composable
private fun HaulRows(d: Day, expanded: Boolean, onToggle: () -> Unit, open: (Haul?) -> Unit) {
    val sub = if (d.hauls.isEmpty()) null else "${d.hauls.sumOf { it.trips }} 车"
    CategoryRow("吨数", sub, if (d.hauls.isNotEmpty()) "${money(d.hauls.sumOf { it.tons })} 吨" else null, expanded, onToggle) { open(null) }
    if (expanded) d.hauls.forEach { h ->
        val loads = h.note.split(",").map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.size == h.trips && it.size > 1 }?.joinToString(" + ", "（", "）") ?: ""
        Item(h.resourceName, "${h.trips} 车$loads" + if (h.driverName.isNotBlank()) " · 司机 ${h.driverName}" else "", "${money(h.tons)} 吨") { open(h) }
    }
}

@Composable
private fun EntryDialog(vm: Vm, kind: String, existing: Entry?, onDismiss: () -> Unit, onSaved: (again: Boolean) -> Unit) {
    val pool = if (kind == "overtime") vm.res.filter { it.active } else vm.res.filter { it.active && it.isVehicle }.ifEmpty { vm.res.filter { it.active } }
    var rid by remember { mutableStateOf(existing?.resourceId) }
    var qty by remember { mutableStateOf(existing?.qty?.let(::fmtNum) ?: "") }
    var price by remember { mutableStateOf((existing?.price ?: if (kind == "fuel") vm.hints.fuelPrice else null)?.let(::fmtNum) ?: "") }
    var amount by remember { mutableStateOf(existing?.amount?.let(::fmtNum) ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: if (kind == "hired") "小钩机" else "") }
    var manual by remember { mutableStateOf(existing != null && kind == "fuel" && round((existing.qty ?: 0.0) * (existing.price ?: 0.0) * 100) / 100 != existing.amount) }
    fun recalc() {
        if (kind != "fuel" || manual) return
        val q = qty.toDoubleOrNull(); val p = price.toDoubleOrNull()
        amount = if (q != null && p != null) fmtNum(round(q * p * 100) / 100) else ""
    }
    fun save(again: Boolean) {
        val a = amount.toDoubleOrNull()
        when {
            (kind == "fuel" || kind == "overtime") && rid == null -> vm.message = if (kind == "fuel") "请选哪辆车" else "请选给谁"
            kind == "other" && note.isBlank() -> vm.message = "请写是什么费用"
            kind == "hired" && note.isBlank() -> vm.message = "请写是什么车"
            a == null -> vm.message = "请填金额"
            else -> vm.saveEntry(existing, kind, rid, if (kind == "fuel") qty.toDoubleOrNull() else null, if (kind == "fuel") price.toDoubleOrNull() else null, a, note.trim()) { onSaved(again) }
        }
    }
    FormDialog(
        title = (if (existing == null) "记" else "修改") + KIND_NAME[kind], onDismiss = onDismiss, onSave = { save(false) },
        extra = if (existing == null && kind == "fuel") ({ FilledTonalButton(onClick = { save(true) }, modifier = Modifier.heightIn(min = 46.dp)) { Text("再记一辆", fontSize = 16.sp) } }) else null,
        onDelete = existing?.let { e -> { vm.deleteEntry(e) { onSaved(false) } } },
    ) {
        if (kind != "other" && kind != "hired") {
            Muted(when (kind) { "overtime" -> "给谁"; "repair" -> "哪辆车（可不选）"; else -> "哪辆车" })
            Chips(pool.map { it.id as Int? to it.name }, rid, { vm.reorder(it.filterNotNull()) }) { rid = if (kind == "repair" && rid == it) null else it }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
        }
        if (kind == "fuel") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("加了多少升", qty, { qty = it; recalc() }, Modifier.weight(1f))
            NumField("单价(元/升)", price, { price = it; recalc() }, Modifier.weight(1f))
        } else {
            TextField2(if (kind == "repair") "维修内容" else if (kind == "other") "什么费用" else if (kind == "hired") "什么车" else "备注", note, { note = it })
            val tips = (if (kind == "hired") (listOf("小钩机") + vm.hints.notes[kind].orEmpty()).distinct() else vm.hints.notes[kind].orEmpty()).take(6)
            if (tips.isNotEmpty()) Chips(tips.map { it to it }, null) { note = it }
        }
        NumField(if (kind == "fuel") "金额(自动算，可改)" else "金额(元)", amount, { amount = it; manual = true }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun HaulDialog(vm: Vm, existing: Haul?, onDismiss: () -> Unit) {
    val vehicles = vm.res.filter { it.active && it.isVehicle }
    val drivers = vm.res.filter { it.active && !it.isVehicle && it.otFree != null }   // drivers paid extra per trip over a limit
    var rid by remember { mutableStateOf(existing?.resourceId) }
    var driver by remember { mutableStateOf(existing?.driverId) }
    var trips by remember { mutableStateOf(existing?.trips?.toString() ?: "") }
    // One box per load. The weights are kept in the record's note ("20.5,18.3") so an edit shows them again; old records only know the total.
    val saved = remember { existing?.note?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty() }
    val weights = remember { mutableStateListOf<String>().also { l -> if (existing != null && saved.size == existing.trips) l.addAll(saved) } }
    var legacyTons by remember { mutableStateOf(if (existing != null && saved.size != existing.trips) fmtNum(existing.tons) else "") }
    val n = (trips.toIntOrNull() ?: 0).coerceIn(0, 40)
    LaunchedEffect(n) { while (weights.size < n) weights.add(""); while (weights.size > n) weights.removeAt(weights.size - 1) }
    val filled = weights.take(n).mapNotNull { it.toDoubleOrNull() }
    val total = if (n == 0 || (filled.isEmpty() && legacyTons.isNotBlank())) legacyTons.toDoubleOrNull() ?: 0.0 else filled.sum()
    FormDialog(
        title = if (existing == null) "记吨数" else "修改吨数", onDismiss = onDismiss,
        onSave = {
            val r = rid
            if (r == null) vm.message = "请选哪辆车" else vm.saveHaul(existing, r, driver, Math.round(total * 100) / 100.0, n, if (n > 0 && filled.isNotEmpty()) weights.take(n).joinToString(",") { it.trim() } else "") { onDismiss() }
        },
        onDelete = existing?.let { h -> { vm.deleteHaul(h) { onDismiss() } } },
    ) {
        Muted("哪辆车")
        if (vehicles.isEmpty()) Muted("还没有车辆，请先在「人员车辆」里添加车牌") else Chips(vehicles.map { it.id as Int? to it.name }, rid, { vm.reorder(it.filterNotNull()) }) { rid = it }
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
        NumField("几车", trips, { trips = it }, Modifier.fillMaxWidth(), decimal = false)
        if (n == 0) NumField("吨数（合计）", legacyTons, { legacyTons = it }, Modifier.fillMaxWidth())
        else {
            if (legacyTons.isNotBlank() && filled.isEmpty()) Muted("这条原来只记了合计 ${legacyTons} 吨，下面填每车的吨数；不填就保持原样。")
            weights.take(n).forEachIndexed { i, w -> NumField("第 ${i + 1} 车（吨）", w, { weights[i] = it }, Modifier.fillMaxWidth()) }
            Text("合计 ${money(total)} 吨", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        if (drivers.isNotEmpty()) {
            Muted("谁开的（按车次算加班费的司机，可不选）")
            Chips(drivers.map { it.id as Int? to it.name }, driver, { vm.reorder(it.filterNotNull()) }) { driver = if (driver == it) null else it }
            val d = vm.res.firstOrNull { it.id == driver }
            if (d?.otFree != null && (d.otRate ?: 0.0) > 0 && n > d.otFree) Muted("${d.name} 超过 ${d.otFree} 车，加班费 ${yuan((n - d.otFree) * d.otRate!!)}")
        }
    }
}
