package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hethong.app.platform.BackPress
import vn.hethong.app.platform.aboveKeyboard
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.IconKey
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Light
import vn.hethong.app.ui.metal.LocalLight
import vn.hethong.app.ui.metal.LocalTap
import vn.hethong.app.ui.metal.LocalTight
import vn.hethong.app.ui.metal.LocalWorkshop
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.Workshop
import vn.hethong.app.ui.metal.disc
import vn.hethong.app.ui.metal.glyph
import vn.hethong.app.ui.metal.rememberPlace
import vn.hethong.app.ui.metal.roundShadow
import vn.hethong.app.ui.metal.steel
import vn.hethong.app.ui.metal.track
import vn.hethong.core.Reply
import vn.hethong.core.Tone

/** Bề ngang tối đa của nội dung, để máy tính bảng không bị kéo dài. */
val WIDE = 600.dp

@Composable
fun SystemApp(model: AppModel, shop: Workshop, light: Light) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val tight = maxWidth / LocalDensity.current.fontScale < 350.dp
    CompositionLocalProvider(LocalWorkshop provides shop, LocalLight provides light, LocalTap provides { model.buzz(Buzz.TICK) }, LocalTight provides tight) {
        // Mặt nền nằm ở lớp riêng: cuộn trang thì chip đồ họa dùng lại lớp này, đỡ gần nửa công vẽ.
        Box(Modifier.fillMaxSize().then(if (shop.plate != null) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier).steel(Cut.Body))
        Box(Modifier.fillMaxSize()) {
            if (model.state == null) {
                SetupScreen(model)
            } else {
                BackPress(model.canGoBack) { model.back() }
                Sweep(model, light)
                val page = model.pages.lastOrNull()
                if (page == null) {
                    when (model.tab) {
                        Tab.TODAY -> TodayScreen(model)
                        Tab.CALENDAR -> CalendarScreen(model)
                        Tab.BOARD -> BoardScreen(model)
                        Tab.BAG -> BagScreen(model)
                    }
                    NavBar(model, Modifier.align(Alignment.BottomCenter))
                } else {
                    key(page) { Rise { PageOf(model, page) } }
                }
                SheetHost(model) { SheetOf(model, it) }
            }
            // Đang mở màn lên cấp thì tin đợi, đóng lại rồi mới hiện.
            val risen = model.levelUp
            if (risen != null) LevelUpShow(model, risen) else NewsHost(model)
        }
    }
}

/** Mở màn mới thì một vệt sáng quét qua mặt thép. */
@Composable
private fun Sweep(model: AppModel, light: Light) {
    val spot = model.pages.lastOrNull() ?: model.tab
    LaunchedEffect(spot) {
        if (model.device.calm) return@LaunchedEffect
        val run = Animatable(-0.75f)
        run.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) { light.sweep = value }
        light.sweep = 0f
    }
}

@Composable
private fun Rise(content: @Composable () -> Unit) {
    val up = remember { Animatable(0f) }
    LaunchedEffect(Unit) { up.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 420f)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = (up.value * 1.6f).coerceIn(0f, 1f); translationY = (1f - up.value) * 26.dp.toPx() }) { content() }
}

@Composable
private fun PageOf(model: AppModel, page: Page) = when (page) {
    Page.Study -> StudyPage(model)
    Page.LessonResult -> LessonResultPage(model)
    Page.Workout -> WorkoutPage(model)
    is Page.PenaltyWork -> PenaltyPage(model, page.id)
    Page.Night -> NightPage(model)
    is Page.Report -> ReportPage(model, page.report, page.fresh)
    Page.ChallengePlay -> ChallengePage(model)
    Page.Settings -> SettingsPage(model)
    Page.WeekPlan -> WeekPlanPage(model)
    Page.RulesBook -> RulesPage(model)
    Page.Journal -> JournalPage(model)
    Page.DataPage -> DataPage(model)
}

@Composable
private fun SheetOf(model: AppModel, sheet: Sheet) = when (sheet) {
    is Sheet.Eat -> EatSheet(model, sheet)
    Sheet.Extra -> ExtraSheet(model)
    is Sheet.StartStudy -> StartStudySheet(model, sheet)
    Sheet.English -> EnglishSheet(model)
    is Sheet.Move -> MoveSheet(model, sheet)
    Sheet.Weigh -> WeighSheet(model)
    is Sheet.Defer -> DeferSheet(model, sheet)
    Sheet.Sick -> SickSheet(model)
    Sheet.Command -> CommandSheet(model)
    is Sheet.RivalInfo -> RivalSheet(model, sheet.id)
    is Sheet.UseItem -> UseItemSheet(model, sheet.item)
    Sheet.Reward -> RewardSheet(model)
    is Sheet.DayInfo -> DaySheet(model, sheet.date)
}

// ---------------------------------------------------------------------------
// Khung màn hình
// ---------------------------------------------------------------------------

/**
 * Phần đang cuộn qua mép thì chìm dần vào bóng tối: không bị cắt ngang, không chen vào đồng hồ và phím của máy.
 * [top], [bottom] là bề cao vùng của máy ở hai mép; [bottom] = null thì đáy không cần. Chưa cuộn thì không có gì.
 */
internal fun Modifier.edgeShade(scroll: ScrollState, top: Dp = 0.dp, bottom: Dp? = null, side: Dp = 0.dp): Modifier = drawWithContent {
    drawContent()
    val soft = 24.dp.toPx()
    fun shade(share: Float, bar: Dp, atTop: Boolean) {
        if (share <= 0f) return
        val solid = bar.toPx()
        val tall = solid + 11.dp.toPx()
        val stops = arrayOf(0f to Color.Black.copy(alpha = 0.88f * share), solid / tall to Color.Black.copy(alpha = 0.62f * share), 1f to Color.Transparent)
        val from = if (atTop) 0f else size.height
        drawRect(
            Brush.verticalGradient(*stops, startY = from, endY = if (atTop) tall else size.height - tall),
            Offset(side.toPx(), if (atTop) 0f else size.height - tall), Size(size.width - 2 * side.toPx(), tall),
        )
    }
    shade((scroll.value / soft).coerceIn(0f, 1f), top, true)
    if (bottom != null) shade(((scroll.maxValue - scroll.value) / soft).coerceIn(0f, 1f), bottom, false)
}

/** Khung cho 4 thẻ chính: cuộn được, chừa chỗ cho thanh phím dưới. */
@Composable
fun TabFrame(content: @Composable ColumnScope.() -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().edgeShade(scroll, top = safe.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = WIDE).fillMaxWidth().fillMaxHeight().verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = safe.calculateTopPadding() + 12.dp, bottom = safe.calculateBottomPadding() + 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), content = content,
        )
    }
}

/** Khung cho màn mở đè: phím quay lại, tiêu đề nổi, phần cuộn và hàng phím cố định ở đáy. */
@Composable
fun PageFrame(
    title: String, onBack: (() -> Unit)?, note: String? = null, trailing: (@Composable () -> Unit)? = null,
    bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    // Nền và hàng phím đáy trải hết bề ngang màn, chỉ nội dung là có hạn: xoay ngang hay máy tính bảng đều liền mặt.
    val inner = Modifier.widthIn(max = WIDE).fillMaxWidth()
    Column(Modifier.fillMaxSize().aboveKeyboard(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            inner.padding(start = 16.dp, end = 16.dp, top = safe.calculateTopPadding() + 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (onBack != null) IconKey(Icon.BACK, "Quay lại", onBack)
            Column(Modifier.weight(1f)) {
                MetalText(title, Type.Title, maxLines = 2, ambient = 0.52f)
                if (note != null) Txt(note, Type.Small, Ink.Soft)
            }
            trailing?.invoke()
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().edgeShade(scroll, bottom = if (bottom == null) safe.calculateBottomPadding() else null),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                inner.fillMaxHeight().verticalScroll(scroll)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (bottom == null) safe.calculateBottomPadding() + 28.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp), content = content,
            )
        }
        if (bottom != null) {
            Box(Modifier.fillMaxWidth().steel(Cut.Plate.copy(radius = 0.dp, gloss = 0.5f, depth = 7.dp)), contentAlignment = Alignment.TopCenter) {
                Column(
                    inner.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = safe.calculateBottomPadding() + 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom,
                )
            }
        }
    }
}

/** Nội dung của một tờ trượt: tiêu đề, ghi chú, phím đóng. */
@Composable
fun SheetFrame(model: AppModel, title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxWidth().edgeShade(scroll, bottom = safe.calculateBottomPadding(), side = 3.dp).verticalScroll(scroll)
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = safe.calculateBottomPadding() + 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                MetalText(title, Type.Title, maxLines = 2, ambient = 0.52f)
                if (note != null) Txt(note, Type.Small, Ink.Soft)
            }
            Spacer(Modifier.width(10.dp))
            IconKey(Icon.CLOSE, "Đóng", { model.sheet = null }, size = 42.dp)
        }
        content()
    }
}

@Composable
private fun SheetHost(model: AppModel, content: @Composable (Sheet) -> Unit) {
    var shown by remember { mutableStateOf<Sheet?>(null) }
    val lift = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(model.sheet) {
        val next = model.sheet
        if (next != null) {
            drag.snapTo(0f)
            shown = next
            lift.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = 360f))
        } else {
            lift.animateTo(0f, tween(190))
            shown = null
        }
    }
    val sheet = shown ?: return
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    // Tờ đang trượt xuống thì không nhận chạm nữa: màn bên dưới dùng được ngay, bấm đúp cũng không check hai lần.
    val open = model.sheet != null
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val top = safeArea().calculateTopPadding()
        val tall = maxHeight - top - 26.dp
        Box(
            Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = 0.68f * lift.value.coerceIn(0f, 1f))) }.then(
                if (open) Modifier.clickable(remember { MutableInteractionSource() }, null) { model.sheet = null }.semantics { contentDescription = "Đóng tờ đang mở" } else Modifier,
            ),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).widthIn(max = WIDE).fillMaxWidth().heightIn(max = tall)
                .graphicsLayer { translationY = (1f - lift.value).coerceAtLeast(0f) * size.height + drag.value }
                .track(place).drawBehind {
                    steel(shop, light, Cut.Plate.copy(radius = 24.dp, bevel = 2.8.dp, depth = 9.dp, gloss = 0.5f), place.root, place.screen, Offset.Zero, Size(size.width, size.height + 80.dp.toPx()))
                }
                .clickable(remember { MutableInteractionSource() }, null) {}
                .then(if (open) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } })
                .aboveKeyboard(),
        ) {
            // Tay nắm khía nhám, kéo xuống để đóng.
            Box(
                Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { scope.launch { if (drag.value > 90.dp.toPx()) model.sheet = null else drag.animateTo(0f, spring()) } },
                        onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                    ) { _, dy -> scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } }
                },
                contentAlignment = Alignment.Center,
            ) { Grip() }
            key(sheet) { content(sheet) }
        }
    }
}

@Composable
private fun Grip() = Canvas(Modifier.size(58.dp, 10.dp)) {
    val step = 5.dp.toPx()
    var x = 1.dp.toPx()
    while (x < size.width) {
        drawLine(Color.Black.copy(alpha = 0.8f), Offset(x, 0f), Offset(x, size.height), 1.6.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.22f), Offset(x + 1.6.dp.toPx(), 0f), Offset(x + 1.6.dp.toPx(), size.height), 1.dp.toPx())
        x += step
    }
}

// ---------------------------------------------------------------------------
// Thanh phím dưới
// ---------------------------------------------------------------------------

@Composable
private fun NavBar(model: AppModel, modifier: Modifier) {
    val safe = safeArea()
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val alerts = model.game.waitingPenalties.isNotEmpty() || model.game.rewardsWaiting > 0
    Box(modifier.fillMaxWidth().height(92.dp + safe.calculateBottomPadding()), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(68.dp + safe.calculateBottomPadding()).track(place).drawBehind {
                steel(shop, light, Cut.Plate.copy(radius = 0.dp, bevel = 2.2.dp, depth = 8.dp, gloss = 0.5f), place.root, place.screen, Offset(-6.dp.toPx(), 0f), Size(size.width + 12.dp.toPx(), size.height + 20.dp.toPx()))
            }.padding(bottom = safe.calculateBottomPadding()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(model, Tab.TODAY, Icon.TODAY, "Hôm nay", Modifier.weight(1f))
            NavItem(model, Tab.CALENDAR, Icon.CALENDAR, "Lịch", Modifier.weight(1f))
            Spacer(Modifier.width(84.dp))
            NavItem(model, Tab.BOARD, Icon.BOARD, "Xếp hạng", Modifier.weight(1f))
            NavItem(model, Tab.BAG, Icon.BAG, "Kho", Modifier.weight(1f), dot = alerts)
        }
        Knob(Modifier.align(Alignment.TopCenter)) { model.sheet = Sheet.Command }
    }
}

@Composable
private fun NavItem(model: AppModel, tab: Tab, icon: Icon, label: String, modifier: Modifier, dot: Boolean = false) {
    val on = model.tab == tab
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(220))
    val tap = LocalTap.current
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val ink = if (on) Ink.Brass else Ink.Soft
    Column(
        modifier.fillMaxHeight().track(place).drawBehind {
            // Đèn báo đồng thau trên mép thanh.
            val w = 30.dp.toPx() * lit
            if (w > 1f) steel(shop, light, Cut(Alloy.BRASS, 0f, 2.dp, ambient = 0.55f), place.root, place.screen, Offset((size.width - w) / 2, 5.dp.toPx()), Size(w, 2.6.dp.toPx()))
        }.clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { tap(); model.show(tab) }.semantics { selected = on },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Glyph(icon, ink, 24.dp)
            if (dot) Canvas(Modifier.size(9.dp).align(Alignment.TopEnd)) { drawCircle(Color.Black, 5.dp.toPx()); drawCircle(Ink.Rust, 3.6.dp.toPx()) }
        }
        Spacer(Modifier.height(2.dp))
        // Chữ dưới thanh chỉ phóng tới 1,15 lần để không tràn mép.
        val scale = LocalDensity.current.fontScale
        val cap = scale.coerceAtMost(1.15f) / scale
        CutText(label, Type.Tiny.copy(fontSize = Type.Tiny.fontSize * cap, lineHeight = Type.Tiny.lineHeight * cap), ink)
    }
}

/** Núm vặn giữa thanh, mở ô Lệnh. */
@Composable
private fun Knob(modifier: Modifier, onClick: () -> Unit) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 170))
    val tap = LocalTap.current
    Canvas(
        modifier.size(74.dp).track(place).clickable(source, null, role = Role.Button) { tap(); onClick() }.semantics { contentDescription = "Mở ô Lệnh" },
    ) {
        val r = size.minDimension / 2 - 3.dp.toPx()
        val c = center + Offset(0f, press * 1.5.dp.toPx())
        roundShadow(light, c, r, (7f - 4f * press).dp.toPx())
        disc(shop, light, Alloy.KEY, place.root, place.screen, c, r, r - 8.dp.toPx(), bevel = 1.4.dp.toPx(), teeth = 48)
        disc(shop, light, Alloy.STEEL, place.root, place.screen, c, r - 8.dp.toPx(), bevel = 2.4.dp.toPx(), gloss = 0.75f - 0.2f * press)
        val g = 27.dp.toPx()
        glyph(Icon.PROMPT, Color(0xFF0B0C0E), Offset(c.x - g / 2, c.y - g / 2 + 1.dp.toPx()), g, sunk = false)
    }
}

// ---------------------------------------------------------------------------
// Bảng tin Hệ thống
// ---------------------------------------------------------------------------

/**
 * Tin mới nổi ngay trên hàng phím đáy. Lúc thiết lập hoặc đang mở tờ trượt, phím chính nằm sát đáy màn
 * nên tin hạ từ trên xuống, không che phím.
 */
@Composable
private fun BoxScope.NewsHost(model: AppModel) {
    val item = model.news.firstOrNull() ?: return
    val safe = safeArea()
    key(item.id) {
        val above = remember { model.state == null || model.sheet != null }
        val show = remember { Animatable(0f) }
        var leaving by remember { mutableStateOf(false) }
        LaunchedEffect(leaving) {
            if (!leaving) {
                show.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f))
                delay(2600L + item.reply.lines.sumOf { it.length } * 38L)
                leaving = true
            } else {
                show.animateTo(0f, tween(170))
                model.news.remove(item)
            }
        }
        Box(
            Modifier.align(if (above) Alignment.TopCenter else Alignment.BottomCenter).aboveKeyboard().widthIn(max = WIDE).fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = safe.calculateTopPadding() + 10.dp, bottom = safe.calculateBottomPadding() + 88.dp)
                .graphicsLayer { translationY = (1f - show.value) * (if (above) -60 else 60).dp.toPx(); alpha = (show.value * 1.5f).coerceIn(0f, 1f) }
                .steel(Cut.Plate.copy(radius = 16.dp, depth = 9.dp, bevel = 2.6.dp, gloss = 0.75f))
                .clickable(remember { MutableInteractionSource() }, null) { leaving = true }
                .pointerInput(Unit) { detectDragGestures(onDragStart = { leaving = true }) { _, _ -> } }
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) { ReplyBody(item.reply, Modifier.padding(14.dp), animate = !model.device.calm) }
    }
}

/** Một câu trả lời của Hệ thống: đinh dập bên trái, chữ bên phải. */
@Composable
fun ReplyBody(reply: Reply, modifier: Modifier = Modifier, animate: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Seal(reply.tone, animate)
        Column(Modifier.weight(1f).padding(top = 2.dp)) {
            CutText(reply.title, Type.Head, Ink.Bright, maxLines = 4)
            reply.lines.forEach { Txt(it, Type.Body.copy(fontSize = 14.sp, lineHeight = 21.sp), Ink.Text) }
        }
    }
}

/** Con dấu thép dập xuống theo loại tin. */
@Composable
fun Seal(tone: Tone, animate: Boolean, size: androidx.compose.ui.unit.Dp = 44.dp) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    val drop = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f)) }
    Canvas(Modifier.size(size).track(place)) {
        val alloy = when (tone) {
            Tone.OK -> Alloy.PATINA
            Tone.INFO -> Alloy.STEEL
            Tone.WARN -> Alloy.BRASS
            Tone.BAD -> Alloy.RUST
            Tone.REWARD -> Alloy.GOLD
        }
        val icon = when (tone) {
            Tone.OK -> Icon.CHECK
            Tone.INFO -> Icon.PROMPT
            Tone.WARN -> Icon.WARN
            Tone.BAD -> Icon.CROSS
            Tone.REWARD -> Icon.STAR
        }
        val k = 1f + (1f - drop.value) * 0.9f
        val r = (this.size.minDimension / 2 - 2.dp.toPx()) * k
        roundShadow(light, center, r, 4.dp.toPx() * k)
        disc(shop, light, alloy, place.root, place.screen, center, r, bevel = 2.2.dp.toPx(), gloss = 0.85f)
        val g = r * 1.05f
        glyph(icon, if (tone == Tone.REWARD || tone == Tone.WARN) Color(0xFF241803) else Color.White, Offset(center.x - g / 2, center.y - g / 2), g, sunk = tone != Tone.REWARD && tone != Tone.WARN)
    }
}

/** Dòng trống có chữ, khi một danh sách chưa có gì. */
@Composable
fun Empty(text: String, modifier: Modifier = Modifier) = Txt(text, Type.Body, Ink.Soft, modifier.fillMaxWidth().padding(vertical = 6.dp), TextAlign.Start)
