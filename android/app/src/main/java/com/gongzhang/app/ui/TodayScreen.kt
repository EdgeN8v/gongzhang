package com.gongzhang.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.Color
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
    val onTop = MaterialTheme.colorScheme.onPrimary

    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.date = LocalDate.parse(vm.date).minusDays(1).toString() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.KeyboardArrowLeft, "前一天", tint = onTop, modifier = Modifier.size(32.dp)) }
                    Column(Modifier.weight(1f).clickable { pickDate(context, vm.date) { vm.date = it } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${cnDate(vm.date)} ${weekOf(vm.date)}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = onTop)
                        val rel = when (vm.date) { today -> "今天"; LocalDate.parse(today).minusDays(1).toString() -> "昨天"; else -> "${vm.date.take(4)}年" }
                        Text("$rel ▾", fontSize = 13.sp, color = onTop.copy(alpha = .75f))
                    }
                    IconButton(onClick = { vm.date = LocalDate.parse(vm.date).plusDays(1).toString() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.KeyboardArrowRight, "后一天", tint = onTop, modifier = Modifier.size(32.dp)) }
                }
                Text(yuan(d.total), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = onTop, modifier = Modifier.padding(top = 8.dp))
                Text("当天合计" + if (vm.syncText.isNotBlank()) " · ${vm.syncText}" else "", fontSize = 13.sp, color = onTop.copy(alpha = .75f))
                if (vm.date != today) TextButton(onClick = { vm.date = today }) { Text("回到今天", color = onTop, fontSize = 15.sp) }
            }
        }
        if (vm.syncing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 32.dp).height(2.dp))
        PullRefresh(vm, Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                if (!vm.hasData) {
                    SectionCard(null, "还没有数据") { Muted("第一次需要联网。连上网络后，在这个页面往下拉刷新。"); Spacer(Modifier.height(8.dp)); BigButton("刷新", false) { vm.refresh() } }
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        AttendanceRow(d) { dlg = Dlg.AttD }
                        Line(); EntryRows(d, "fuel") { dlg = Dlg.EntryD("fuel", it) }
                        Line(); HaulRows(d) { dlg = Dlg.HaulD(it) }
                        for (kind in listOf("repair", "hired", "other", "overtime")) { Line(); EntryRows(d, kind) { dlg = Dlg.EntryD(kind, it) } }
                    }
                }
            }
        }
        if (vm.hasData) Button(onClick = { sharing = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(54.dp)) {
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
private fun Line() = HorizontalDivider(Modifier.padding(start = 70.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

/** One category of the day: a coloured badge, the name, what is recorded, and one thing to tap on the right. */
@Composable
private fun CategoryRow(badge: String, tint: Color, title: String, sub: String?, value: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(tint.copy(alpha = .14f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) { Text(badge, color = tint, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Muted(sub)
        }
        if (value != null) Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 10.dp))
        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, "记$title", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

/** A recorded line under its category; tap to change it. */
@Composable
private fun Item(name: String, sub: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 70.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(name, fontSize = 17.sp); if (sub.isNotBlank()) Muted(sub) }
        Text(value, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
    }
}

@Composable
private fun AttendanceRow(d: Day, openList: () -> Unit) {
    val att = d.att
    val half = att.count { it.factor > 0 && it.factor < 1 }
    val sub = if (att.isEmpty()) null else "到 ${att.count { it.factor > 0 }} 人" + (if (half > 0) " · 半天 $half" else "")
    Row(Modifier.fillMaxWidth().clickable(onClick = openList).heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(Brand.copy(alpha = .14f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) { Text("勤", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("出勤", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Muted(sub)
        }
        if (att.isNotEmpty()) Text(yuan(d.labor), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 10.dp))
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
            Text(if (att.isEmpty()) "记出勤" else "修改", color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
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
private fun EntryRows(d: Day, kind: String, open: (Entry?) -> Unit) {
    val list = d.entries.filter { it.kind == kind }
    val (badge, tint) = when (kind) {
        "fuel" -> "油" to Color(0xFFD9822B); "repair" -> "修" to Color(0xFFC4554D); "hired" -> "雇" to Color(0xFF7A62B3)
        "other" -> "杂" to Color(0xFF6B7785); else -> "班" to Color(0xFF3A8F6A)
    }
    CategoryRow(badge, tint, KIND_NAME[kind]!!, null, if (list.isNotEmpty()) yuan(list.sumOf { it.amount }) else null) { open(null) }
    list.forEach { e ->
        val name = if (kind == "other" || kind == "hired") e.note.ifBlank { KIND_NAME[kind]!! } else e.resourceName.ifBlank { e.note.ifBlank { KIND_NAME[kind]!! } }
        val sub = if (kind == "fuel") "${money(e.qty ?: 0.0)} 升 × ${money(e.price ?: 0.0)} 元" else if (kind != "other" && kind != "hired" && e.resourceName.isNotBlank()) e.note else ""
        Item(name, sub, yuan(e.amount)) { open(e) }
    }
}

@Composable
private fun HaulRows(d: Day, open: (Haul?) -> Unit) {
    CategoryRow("吨", Color(0xFF2E8A9E), "吨数", null, if (d.hauls.isNotEmpty()) "${money(d.hauls.sumOf { it.tons })} 吨" else null) { open(null) }
    d.hauls.forEach { h ->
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
            Chips(pool.map { it.id as Int? to it.name }, rid) { rid = if (kind == "repair" && rid == it) null else it }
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
        if (vehicles.isEmpty()) Muted("还没有车辆，请先在「人员车辆」里添加车牌") else Chips(vehicles.map { it.id as Int? to it.name }, rid) { rid = it }
        NumField("几车", trips, { trips = it }, Modifier.fillMaxWidth(), decimal = false)
        if (n == 0) NumField("吨数（合计）", legacyTons, { legacyTons = it }, Modifier.fillMaxWidth())
        else {
            if (legacyTons.isNotBlank() && filled.isEmpty()) Muted("这条原来只记了合计 ${legacyTons} 吨，下面填每车的吨数；不填就保持原样。")
            weights.take(n).forEachIndexed { i, w -> NumField("第 ${i + 1} 车（吨）", w, { weights[i] = it }, Modifier.fillMaxWidth()) }
            Text("合计 ${money(total)} 吨", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        if (drivers.isNotEmpty()) {
            Muted("谁开的（按车次算加班费的司机，可不选）")
            Chips(drivers.map { it.id as Int? to it.name }, driver) { driver = if (driver == it) null else it }
            val d = vm.res.firstOrNull { it.id == driver }
            if (d?.otFree != null && (d.otRate ?: 0.0) > 0 && n > d.otFree) Muted("${d.name} 超过 ${d.otFree} 车，加班费 ${yuan((n - d.otFree) * d.otRate!!)}")
        }
    }
}
