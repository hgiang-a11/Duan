package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hethong.app.platform.BackPress
import vn.hethong.app.platform.aboveKeyboard
import vn.hethong.app.platform.picture
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.craft.Dye
import vn.hethong.app.ui.craft.Glyph
import vn.hethong.app.ui.craft.Heading
import vn.hethong.app.ui.craft.Icon
import vn.hethong.app.ui.craft.IconKey
import vn.hethong.app.ui.craft.Ink
import vn.hethong.app.ui.craft.Label
import vn.hethong.app.ui.craft.LocalInk
import vn.hethong.app.ui.craft.LocalTap
import vn.hethong.app.ui.craft.CapFont
import vn.hethong.app.ui.craft.LocalTight
import vn.hethong.app.ui.craft.LocalWide
import vn.hethong.app.ui.craft.PaperInks
import vn.hethong.app.ui.craft.Picture
import vn.hethong.app.ui.craft.Txt
import vn.hethong.app.ui.craft.Type
import vn.hethong.app.ui.craft.beam
import vn.hethong.app.ui.craft.glyph
import vn.hethong.app.ui.craft.leather
import vn.hethong.app.ui.craft.mark
import vn.hethong.app.ui.craft.parchment
import vn.hethong.app.ui.craft.planks
import vn.hethong.app.ui.craft.seal
import vn.hethong.core.Reply
import vn.hethong.core.Tone

/** Bề ngang tối đa của nội dung, để máy tính bảng không bị kéo dài. */
val WIDE = 600.dp

/** Mở hồ sơ từ góc phải trên của mọi màn. null khi chưa thiết lập xong. */
private val LocalProfile = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun SystemApp(model: AppModel) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val tight = maxWidth / LocalDensity.current.fontScale < 350.dp
    val profile = remember(model) { { model.open(Page.Profile) } }
    CompositionLocalProvider(LocalTap provides { model.buzz(Buzz.TICK) }, LocalTight provides tight, LocalWide provides maxWidth.value, LocalProfile provides if (model.state != null) profile else null) {
        Box(Modifier.fillMaxSize().planks())
        Box(Modifier.fillMaxSize()) {
            if (model.state == null) {
                SetupScreen(model)
            } else {
                BackPress(model.canGoBack) { model.back() }
                val page = model.pages.lastOrNull()
                if (page == null) {
                    when (model.tab) {
                        Tab.BOARD -> BoardScreen(model)
                        Tab.QUESTS -> QuestScreen(model)
                        Tab.HOME -> HomeScreen(model)
                        Tab.CALENDAR -> CalendarScreen(model)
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
    Page.Profile -> ProfilePage(model)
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
    is Sheet.RivalInfo -> RivalSheet(model, sheet.id)
    is Sheet.UseItem -> UseItemSheet(model, sheet.item)
    is Sheet.UsePenalty -> UsePenaltySheet(model, sheet.id)
    is Sheet.WearGear -> GearSheet(model, sheet.gear)
    is Sheet.FriendInfo -> FriendSheet(model, sheet.id)
    Sheet.AddFriend -> AddFriendSheet(model)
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
        val night = Color(0xFF120A04)
        val stops = arrayOf(0f to night.copy(alpha = 0.92f * share), solid / tall to night.copy(alpha = 0.66f * share), 1f to Color.Transparent)
        val from = if (atTop) 0f else size.height
        drawRect(
            Brush.verticalGradient(*stops, startY = from, endY = if (atTop) tall else size.height - tall),
            Offset(side.toPx(), if (atTop) 0f else size.height - tall), Size(size.width - 2 * side.toPx(), tall),
        )
    }
    shade((scroll.value / soft).coerceIn(0f, 1f), top, true)
    if (bottom != null) shade(((scroll.maxValue - scroll.value) / soft).coerceIn(0f, 1f), bottom, false)
}

/** Khung cho 5 màn trên thanh dưới: tiêu đề, nút hồ sơ ở góc phải, phần cuộn chừa chỗ cho thanh dưới. */
@Composable
fun TabFrame(title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().edgeShade(scroll, top = safe.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = WIDE).fillMaxWidth().fillMaxHeight().verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = safe.calculateTopPadding() + 12.dp, bottom = safe.calculateBottomPadding() + 108.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TopRow(title, note, Type.Large)
            content()
        }
    }
}

@Composable
private fun TopRow(title: String, note: String?, style: androidx.compose.ui.text.TextStyle, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val profile = LocalProfile.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (onBack != null) IconKey(Icon.BACK, "Quay lại", onBack)
        Column(Modifier.weight(1f)) {
            Heading(title, style, maxLines = 2)
            if (note != null) Txt(note, Type.Small, Ink.Soft)
        }
        if (trailing != null) trailing() else if (profile != null) IconKey(Icon.USER, "Hồ sơ", profile)
    }
}

/** Khung cho màn mở đè: phím quay lại, tiêu đề, phần cuộn và hàng phím cố định ở đáy. Góc phải là nút hồ sơ, trừ khi có [trailing]. */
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
        Box(inner.padding(start = 16.dp, end = 16.dp, top = safe.calculateTopPadding() + 12.dp, bottom = 12.dp)) { TopRow(title, note, Type.Title, onBack, trailing) }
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
            Box(Modifier.fillMaxWidth().beam(nails = false), contentAlignment = Alignment.TopCenter) {
                Column(
                    inner.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = safe.calculateBottomPadding() + 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom,
                )
            }
        }
    }
}

/** Nội dung của một tấm trượt: tiêu đề, ghi chú, phím đóng. */
@Composable
fun SheetFrame(model: AppModel, title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxWidth().edgeShade(scroll, bottom = safe.calculateBottomPadding(), side = 3.dp).verticalScroll(scroll)
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = safe.calculateBottomPadding() + 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading(title, Type.Title, maxLines = 2)
                if (note != null) Txt(note, Type.Small, Ink.Soft)
            }
            Spacer(Modifier.width(10.dp))
            IconKey(Icon.CLOSE, "Đóng", { model.sheet = null }, size = 44.dp)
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
    // Tấm đang trượt xuống thì không nhận chạm nữa: màn bên dưới dùng được ngay, bấm đúp cũng không check hai lần.
    val open = model.sheet != null
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val top = safeArea().calculateTopPadding()
        val tall = maxHeight - top - 26.dp
        Box(
            Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF0E0703).copy(alpha = 0.7f * lift.value.coerceIn(0f, 1f))) }.then(
                if (open) Modifier.clickable(remember { MutableInteractionSource() }, null) { model.sheet = null }.semantics { contentDescription = "Đóng tấm đang mở" } else Modifier,
            ),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).widthIn(max = WIDE).fillMaxWidth().heightIn(max = tall)
                .graphicsLayer { translationY = (1f - lift.value).coerceAtLeast(0f) * size.height + drag.value }
                .clickable(remember { MutableInteractionSource() }, null) {}
                .then(if (open) Modifier else Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }),
        ) {
            // Tấm da dài quá đáy màn để không thấy đường khâu cuối.
            Box(Modifier.matchParentSize().padding(horizontal = 4.dp).graphicsLayer { clip = false }) { Under() }
            Column(Modifier.aboveKeyboard()) {
                // Quai kéo: kéo xuống để đóng.
                Box(
                    Modifier.fillMaxWidth().height(30.dp).pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { scope.launch { if (drag.value > 90.dp.toPx()) model.sheet = null else drag.animateTo(0f, spring()) } },
                            onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                        ) { _, dy -> scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } }
                    },
                    contentAlignment = Alignment.BottomCenter,
                ) { Strap() }
                key(sheet) { content(sheet) }
            }
        }
    }
}

/** Mặt da cao hơn khung chứa 60 dp về phía dưới. */
@Composable
private fun Under() = androidx.compose.ui.layout.Layout({ Box(Modifier.leather()) }) { items, limits ->
    val more = 60.dp.roundToPx()
    val face = items[0].measure(androidx.compose.ui.unit.Constraints.fixed(limits.maxWidth, limits.maxHeight + more))
    layout(limits.maxWidth, limits.maxHeight) { face.place(0, 0) }
}

@Composable
private fun Strap() = Canvas(Modifier.size(54.dp, 9.dp)) {
    val round = CornerRadius(size.height / 2)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5.dp.toPx()), size, round)
    drawRoundRect(Brush.verticalGradient(0f to Color(0xFFD9A468), 1f to Color(0xFF7A4A24)), size = size, cornerRadius = round)
}

// ---------------------------------------------------------------------------
// Thanh dưới
// ---------------------------------------------------------------------------

@Composable
private fun NavBar(model: AppModel, modifier: Modifier) {
    val safe = safeArea()
    val alerts = model.game.waitingPenalties.isNotEmpty() || model.game.rewardsWaiting > 0
    Box(modifier.fillMaxWidth().height(96.dp + safe.calculateBottomPadding()), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(70.dp + safe.calculateBottomPadding()).beam().padding(bottom = safe.calculateBottomPadding()),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            val item = Modifier.weight(1f, fill = false).widthIn(max = 124.dp).fillMaxWidth()
            NavItem(model, Tab.BOARD, Icon.BOARD, "Xếp hạng", item)
            NavItem(model, Tab.QUESTS, Icon.QUEST, "Nhiệm vụ", item)
            Spacer(Modifier.width(86.dp))
            NavItem(model, Tab.CALENDAR, Icon.CALENDAR, "Lịch", item)
            NavItem(model, Tab.BAG, Icon.BAG, "Túi", item, dot = alerts)
        }
        HomeSeal(model.tab == Tab.HOME, Modifier.align(Alignment.TopCenter)) { model.show(Tab.HOME) }
    }
}

@Composable
private fun NavItem(model: AppModel, tab: Tab, icon: Icon, label: String, modifier: Modifier, dot: Boolean = false) {
    val on = model.tab == tab
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(220))
    val tap = LocalTap.current
    val ink = if (on) Ink.Gold else Ink.Text
    Column(
        modifier.fillMaxHeight().padding(horizontal = 2.dp, vertical = 7.dp).drawBehind {
            // Mục đang mở nằm trong ô lõm có viền vàng.
            if (lit > 0f) {
                val round = CornerRadius(9.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.42f * lit), size = size, cornerRadius = round)
                drawRoundRect(Color(0xFFE0B04E).copy(alpha = 0.55f * lit), size = size, cornerRadius = round, style = androidx.compose.ui.graphics.drawscope.Stroke(1.1.dp.toPx()))
            }
        }.clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { tap(); model.show(tab) }.semantics { selected = on },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Glyph(icon, ink, 25.dp)
            if (dot) Canvas(Modifier.size(10.dp).align(Alignment.TopEnd)) { drawCircle(Color(0xFF2A1407), 5.4.dp.toPx()); drawCircle(Dye.RED.fill, 4.dp.toPx()) }
        }
        // Chữ dưới thanh chỉ phóng tới 1,1 lần, máy hẹp thì co lại để không bị cắt.
        val narrow = (LocalWide.current / 410f).coerceIn(0.74f, 1f)
        CapFont(1.1f * narrow) { Label(label, Type.Tiny.copy(fontSize = Type.Tiny.fontSize * 0.95f), ink) }
    }
}

/** Dấu sáp giữa thanh dưới, mở màn chính. */
@Composable
private fun HomeSeal(on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val seals = picture(Picture.SEALS)
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 170))
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(220))
    val tap = LocalTap.current
    Canvas(modifier.size(78.dp).clickable(source, null, role = Role.Tab) { tap(); onClick() }.semantics { contentDescription = "Màn chính"; selected = on }) {
        val r = (size.minDimension / 2 - 3.dp.toPx()) * (1f - 0.05f * press)
        // Hai dấu khác viền nhau nên không vẽ chồng khi đã đổi màu xong.
        if (lit < 1f) seal(seals, Dye.RED, center, r)
        if (lit > 0f) seal(seals, Dye.GOLD, center, r, lit)
        val g = r * 0.92f
        glyph(Icon.HOME, if (lit > 0.5f) Dye.GOLD.mark else Dye.RED.mark, Offset(center.x - g / 2, center.y - g / 2 - 1.dp.toPx()), g)
    }
}

// ---------------------------------------------------------------------------
// Bảng tin Hệ thống
// ---------------------------------------------------------------------------

/**
 * Tin mới nổi ngay trên hàng phím đáy. Lúc thiết lập hoặc đang mở tấm trượt, phím chính nằm sát đáy màn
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
        CompositionLocalProvider(LocalInk provides PaperInks) {
            Box(
                Modifier.align(if (above) Alignment.TopCenter else Alignment.BottomCenter).aboveKeyboard().widthIn(max = WIDE).fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = safe.calculateTopPadding() + 12.dp, bottom = safe.calculateBottomPadding() + 94.dp)
                    .graphicsLayer { translationY = (1f - show.value) * (if (above) -60 else 60).dp.toPx(); alpha = (show.value * 1.5f).coerceIn(0f, 1f) }
                    .parchment()
                    .clickable(remember { MutableInteractionSource() }, null) { leaving = true }
                    .pointerInput(Unit) { detectDragGestures(onDragStart = { leaving = true }) { _, _ -> } }
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) { ReplyBody(item.reply, Modifier.padding(16.dp), animate = !model.device.calm) }
        }
    }
}

/** Một câu trả lời của Hệ thống: dấu sáp bên trái, chữ bên phải. */
@Composable
fun ReplyBody(reply: Reply, modifier: Modifier = Modifier, animate: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        ToneSeal(reply.tone, animate)
        Column(Modifier.weight(1f).padding(top = 2.dp)) {
            Heading(reply.title, Type.Head, maxLines = 4)
            reply.lines.forEach { Txt(it, Type.Body, Ink.Text) }
        }
    }
}

/** Dấu sáp đóng xuống theo loại tin. */
@Composable
fun ToneSeal(tone: Tone, animate: Boolean, size: Dp = 46.dp) {
    val seals = picture(Picture.SEALS)
    val drop = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f)) }
    val (dye, icon) = when (tone) {
        Tone.OK -> Dye.GREEN to Icon.CHECK
        Tone.INFO -> Dye.BLUE to Icon.QUEST
        Tone.WARN -> Dye.GOLD to Icon.WARN
        Tone.BAD -> Dye.RED to Icon.CROSS
        Tone.REWARD -> Dye.COIN to Icon.STAR
    }
    Canvas(Modifier.size(size)) {
        val r = (this.size.minDimension / 2 - 2.dp.toPx()) * (1f + (1f - drop.value) * 0.9f)
        seal(seals, dye, center, r)
        val g = r * 1.02f
        glyph(icon, dye.mark, Offset(center.x - g / 2, center.y - g / 2), g)
    }
}

/** Dòng trống có chữ, khi một danh sách chưa có gì. */
@Composable
fun Empty(text: String, modifier: Modifier = Modifier) = Txt(text, Type.Body, Ink.Soft, modifier.fillMaxWidth().padding(vertical = 6.dp))
