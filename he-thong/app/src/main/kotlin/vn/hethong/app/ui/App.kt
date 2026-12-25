package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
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
import vn.hethong.app.ui.craft.LocalTall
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
    val profile = remember(model) { { model.open(Page.Profile(menu = true)) } }
    CompositionLocalProvider(
        LocalTap provides { model.buzz(Buzz.TICK) }, LocalTight provides tight, LocalWide provides maxWidth.value, LocalTall provides maxHeight.value,
        LocalProfile provides if (model.state != null) profile else null,
    ) {
        Box(Modifier.fillMaxSize().planks())
        Box(Modifier.fillMaxSize()) {
            if (model.state == null) {
                SetupScreen(model)
            } else {
                BackPress(model.canGoBack) { model.back() }
                val camera = model.camera
                Below(model.framed || camera != null, hidden = camera != null) {
                    when (model.tab) {
                        Tab.BOARD -> BoardScreen(model)
                        Tab.QUESTS -> QuestScreen(model)
                        Tab.HOME -> HomeScreen(model)
                        Tab.FRIENDS -> FriendsScreen(model)
                        Tab.BAG -> BagScreen(model)
                    }
                    NavBar(model, Modifier.align(Alignment.BottomCenter))
                }
                Below(model.sheet != null || camera != null, hidden = camera != null) { PageHost(model) }
                FrameHost(model.sheet, model::closeSheet) { SheetOf(model, it) }
                if (camera != null) key(camera) { CamScreen(model, camera) }
            }
            // Đang mở màn lên cấp thì tin đợi, đóng lại rồi mới hiện.
            val risen = model.levelUp
            if (risen != null) LevelUpShow(model, risen) else NewsHost(model)
        }
    }
}

/**
 * Lớp nằm dưới một khung đang mở: máy đọc màn hình bỏ qua, chỉ đọc nội dung khung.
 * [hidden] = bị màn camera che kín: khỏi vẽ, để dành sức máy cho camera.
 */
@Composable
private fun Below(covered: Boolean, hidden: Boolean = false, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.fillMaxSize().then(if (covered) Modifier.clearAndSetSemantics {} else Modifier).then(if (hidden) Modifier.drawWithContent {} else Modifier), content = content)

@Composable
private fun PageOf(model: AppModel, page: Page) = when (page) {
    Page.Study -> StudyPage(model)
    Page.LessonResult -> LessonResultPage(model)
    Page.Workout -> WorkoutPage(model)
    is Page.PenaltyWork -> PenaltyPage(model, page.id)
    is Page.CamGuide -> CamGuidePage(model, page)
    Page.Punish -> PunishPage(model)
    Page.Night -> NightPage(model)
    is Page.Report -> ReportPage(model, page.report, page.fresh)
    Page.ChallengePlay -> ChallengePage(model)
    is Page.Profile -> ProfilePage(model, page)
    Page.EditProfile -> EditProfilePage(model)
    is Page.Crop -> CropPage(model, page.photo)
    Page.Calendar -> CalendarPage(model)
    Page.Settings -> SettingsPage(model)
    Page.WeekPlan -> WeekPlanPage(model)
    Page.RulesBook -> RulesPage(model)
    Page.Journal -> JournalPage(model)
    Page.DataPage -> DataPage(model)
}

@Composable
private fun SheetOf(model: AppModel, sheet: Sheet) = when (sheet) {
    is Sheet.Eat -> EatSheet(model, sheet)
    is Sheet.FoodMenu -> FoodMenuSheet(model, sheet)
    Sheet.Extra -> ExtraSheet(model)
    is Sheet.StartStudy -> StartStudySheet(model, sheet)
    Sheet.English -> EnglishSheet(model)
    is Sheet.Move -> MoveSheet(model, sheet)
    Sheet.Weigh -> WeighSheet(model)
    is Sheet.Defer -> DeferSheet(model, sheet)
    Sheet.Sick -> SickSheet(model)
    is Sheet.UseItem -> UseItemSheet(model, sheet.item)
    is Sheet.WearGear -> GearSheet(model, sheet.gear)
    Sheet.Effects -> EffectSheet(model)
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

/** Khung cho các màn trên thanh dưới, trừ màn chính: tiêu đề, nút hồ sơ ở góc phải, phần cuộn chừa chỗ cho thanh dưới. */
@Composable
fun TabFrame(title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().edgeShade(scroll, top = safe.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.aboveKeyboard().widthIn(max = WIDE).fillMaxWidth().fillMaxHeight().verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = safe.calculateTopPadding() + 12.dp, bottom = safe.calculateBottomPadding() + 108.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TopRow(title, note, Type.Large)
            content()
        }
    }
}

/** Nút hồ sơ ở góc phải trên của mọi màn. */
@Composable
internal fun ProfileKey() {
    LocalProfile.current?.let { IconKey(Icon.USER, "Hồ sơ", it) }
}

@Composable
internal fun TopRow(title: String, note: String?, style: androidx.compose.ui.text.TextStyle, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (onBack != null) IconKey(Icon.BACK, "Quay lại", onBack)
        Column(Modifier.weight(1f)) {
            Heading(title, style, maxLines = 2)
            if (note != null) Txt(note, Type.Small, Ink.Soft)
        }
        if (trailing != null) trailing() else ProfileKey()
    }
}

/** Một trang: tiêu đề, phần cuộn và hàng phím cố định ở đáy. Nằm trong khung giữa màn; lúc thiết lập lần đầu thì chiếm cả màn hình. */
@Composable
fun PageFrame(
    title: String, onBack: (() -> Unit)?, note: String? = null, trailing: (@Composable () -> Unit)? = null,
    bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalFrame.current != null) return FrameBody(title, note, null, trailing, bottom, content)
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

// ---------------------------------------------------------------------------
// Khung giữa màn hình
// ---------------------------------------------------------------------------

/** Cách đóng khung đang chứa nội dung. [onBack] có khi phía dưới còn một trang khác. */
private class FrameSpot(val onClose: () -> Unit, val onBack: (() -> Unit)?)

private val LocalFrame = staticCompositionLocalOf<FrameSpot?> { null }

/** Nội dung của một mục con: tiêu đề, ghi chú, phím đóng, phần cuộn. [lead] là hình đứng ngang hàng với tiêu đề. */
@Composable
fun SheetFrame(title: String, note: String? = null, lead: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    FrameBody(title, note, lead, null, null, content)

/** Hàng tiêu đề và hàng phím [bottom] đứng yên, phần giữa cuộn khi dài quá khung. */
@Composable
private fun FrameBody(
    title: String, note: String?, lead: (@Composable () -> Unit)?, trailing: (@Composable () -> Unit)?, bottom: (@Composable ColumnScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spot = LocalFrame.current ?: return
    val scroll = rememberScrollState()
    Column(Modifier.padding(9.dp)) {
        Row(Modifier.padding(start = 10.dp, end = 8.dp, top = 9.dp, bottom = 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            spot.onBack?.let { IconKey(Icon.BACK, "Quay lại", it, size = 44.dp) }
            lead?.invoke()
            Column(Modifier.weight(1f)) {
                Heading(title, Type.Title, maxLines = if (lead != null) 3 else 2)
                if (note != null) Txt(note, Type.Small, Ink.Soft)
            }
            trailing?.invoke()
            // Có hình cao đứng đầu hàng thì phím đóng vẫn ở đúng góc trên.
            IconKey(Icon.CLOSE, "Đóng", spot.onClose, if (lead != null) Modifier.align(Alignment.Top) else Modifier, size = 44.dp)
        }
        Column(
            Modifier.weight(1f, fill = false).edgeShade(scroll, bottom = 0.dp).verticalScroll(scroll).padding(start = 9.dp, end = 9.dp, top = 5.dp, bottom = 15.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content,
        )
        if (bottom != null) {
            Column(Modifier.fillMaxWidth().seam().padding(start = 9.dp, end = 9.dp, top = 13.dp, bottom = 9.dp), Arrangement.spacedBy(10.dp), content = bottom)
        }
    }
}

/** Các trang mở chồng nhau dùng chung một khung. Quay lại trang trước thì vẫn đúng chỗ đang cuộn. */
@Composable
private fun PageHost(model: AppModel) {
    val holder = rememberSaveableStateHolder()
    val kept = remember { HashSet<Int>() }
    val open = model.pages.map { it.hashCode() }
    LaunchedEffect(open) {
        (kept - open.toSet()).forEach(holder::removeState)
        kept.clear()
        kept += open
    }
    FrameHost(model.pages.lastOrNull(), model::closePages, if (model.pages.size > 1) model::back else null) { page ->
        holder.SaveableStateProvider(page.hashCode()) { PageOf(model, page) }
    }
}

/** Đang làm hoặc đang nhập dở: lỡ chạm ra ngoài khung thì không đóng, phải bấm X hoặc nút quay lại của máy. */
private fun busy(item: Any): Boolean = when (item) {
    Page.Study, Page.Workout, is Page.PenaltyWork, Page.Night, Page.ChallengePlay, is Page.Crop, is Sheet.Eat, is Sheet.FoodMenu, Sheet.Extra -> true
    is Page.Report -> item.fresh
    else -> false
}

/**
 * Khung da nổi giữa màn hình, phía sau tối lại. Khung phóng nhẹ rồi đứng yên tại chỗ, không trượt từ mép nào lên.
 * Đổi nội dung bên trong thì chỉ khung nảy lại, nền tối giữ nguyên. [item] = null là đang đóng.
 */
@Composable
private fun <T : Any> FrameHost(item: T?, onClose: () -> Unit, onBack: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    var shown by remember { mutableStateOf(item) }
    val dim = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val tall = remember { IntArray(1) }
    val focus = LocalFocusManager.current
    LaunchedEffect(item) {
        // Đang gõ ở màn dưới mà mở khung thì bàn phím phải cất đi, không thì nó ép khung còn một nửa.
        focus.clearFocus()
        if (item != null) {
            pop.snapTo(0f)
            shown = item
            launch { dim.animateTo(1f, tween(170)) }
            pop.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 560f))
        } else if (shown != null) {
            launch { pop.animateTo(0f, tween(120)) }
            dim.animateTo(0f, tween(140))
            shown = null
        }
    }
    val inside = shown ?: return
    // Khung đang đóng thì không nhận chạm nữa: màn bên dưới dùng được ngay, bấm đúp cũng không ghi hai lần.
    val open = item != null
    val scope = rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF0E0703).copy(alpha = 0.74f * dim.value)) }.then(
            when {
                !open -> Modifier
                // Khung nảy nhẹ một cái để biết là không đóng bằng cách này.
                busy(inside) -> Modifier.pointerInput(Unit) { detectTapGestures { scope.launch { pop.snapTo(0.7f); pop.animateTo(1f, spring(0.5f, 700f)) } } }
                else -> Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClose).semantics { contentDescription = "Đóng khung đang mở" }
            },
        ),
    )
    val safe = safeArea()
    Box(
        Modifier.fillMaxSize().aboveKeyboard().padding(top = safe.calculateTopPadding(), bottom = safe.calculateBottomPadding()).graphicsLayer {
            val grow = 0.9f + 0.1f * pop.value
            scaleX = grow
            scaleY = grow
            alpha = (pop.value * 1.7f).coerceIn(0f, 1f)
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.frameSize(tall, hold = !open).leather().pointerInput(open) {
                if (open) detectTapGestures {}
                else awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
            },
        ) {
            CompositionLocalProvider(LocalFrame provides FrameSpot(onClose, onBack), LocalWide provides minOf(LocalWide.current, FRAME.value + 16f) - 20f) {
                key(inside) { content(inside) }
            }
        }
    }
}

private val FRAME = 560.dp

/**
 * Rộng gần hết màn điện thoại, cao vừa đủ nội dung. Màn cao thì chừa hai đầu cho thấy đây là khung nổi, màn thấp hoặc
 * đang mở bàn phím thì dùng gần hết. [hold] = giữ nguyên bề cao cũ trong lúc khung đang đóng.
 */
private fun Modifier.frameSize(tall: IntArray, hold: Boolean): Modifier = layout { item, limits ->
    val wide = minOf(limits.maxWidth - 16.dp.roundToPx(), FRAME.roundToPx()).coerceAtLeast(0)
    val edge = if (limits.maxHeight < 660.dp.roundToPx()) 6.dp else 26.dp
    val room = (limits.maxHeight - 2 * edge.roundToPx()).coerceAtLeast(0)
    val face = item.measure(if (hold) Constraints.fixed(wide, tall[0].coerceAtMost(room)) else Constraints(wide, wide, 0, room))
    if (!hold) tall[0] = face.height
    layout(face.width, face.height) { face.place(0, 0) }
}

/** Đường chỉ khâu ngang, ngăn phần cuộn với hàng phím. */
private fun Modifier.seam(): Modifier = drawBehind {
    val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
    val y = 1.5.dp.toPx()
    val from = 6.dp.toPx()
    drawLine(Color(0xFF0C0502).copy(alpha = 0.75f), Offset(from, y + 1.dp.toPx()), Offset(size.width - from, y + 1.dp.toPx()), 2.4.dp.toPx(), StrokeCap.Round, dash)
    drawLine(Color(0xFFDDBB82), Offset(from, y), Offset(size.width - from, y), 1.8.dp.toPx(), StrokeCap.Round, dash)
}

// ---------------------------------------------------------------------------
// Thanh dưới
// ---------------------------------------------------------------------------

@Composable
private fun NavBar(model: AppModel, modifier: Modifier) {
    val safe = safeArea()
    Box(modifier.fillMaxWidth().height(96.dp + safe.calculateBottomPadding()), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth().height(70.dp + safe.calculateBottomPadding()).beam().padding(bottom = safe.calculateBottomPadding()),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            val item = Modifier.weight(1f, fill = false).widthIn(max = 124.dp).fillMaxWidth()
            NavItem(model, Tab.BOARD, Icon.BOARD, "Xếp hạng", item)
            NavItem(model, Tab.QUESTS, Icon.QUEST, "Nhiệm vụ", item, dot = model.game.waitingPenalties.isNotEmpty() || model.game.zone != null)
            Spacer(Modifier.width(86.dp))
            NavItem(model, Tab.FRIENDS, Icon.FRIENDS, "Kết bạn", item)
            NavItem(model, Tab.BAG, Icon.BAG, "Túi", item, dot = model.game.rewardsWaiting > 0)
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
 * Tin mới nổi ngay trên thanh dưới. Lúc thiết lập hoặc đang mở khung, phím chính nằm ở đáy
 * nên tin hạ từ trên xuống, không che phím.
 */
@Composable
private fun BoxScope.NewsHost(model: AppModel) {
    val item = model.news.firstOrNull() ?: return
    val safe = safeArea()
    key(item.id) {
        val above = remember { model.state == null || model.framed }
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
