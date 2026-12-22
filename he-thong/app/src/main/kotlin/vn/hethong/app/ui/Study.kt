package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Field
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Stepper
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.SwitchLine
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.core.AnswerFormat
import vn.hethong.core.CodeChapter
import vn.hethong.core.Exercise
import vn.hethong.core.Mark
import vn.hethong.core.MathChapter
import vn.hethong.core.MathMarkup
import vn.hethong.core.MissionId
import vn.hethong.core.Rules
import vn.hethong.core.SessionKind
import vn.hethong.core.StudyLog
import vn.hethong.core.StudyRequest
import vn.hethong.core.Subject
import vn.hethong.core.answer
import vn.hethong.core.answerQuick
import vn.hethong.core.cancelSession
import vn.hethong.core.carriedTo
import vn.hethong.core.checkEnglish
import vn.hethong.core.clockText
import vn.hethong.core.dayMonth
import vn.hethong.core.finishStudy
import vn.hethong.core.mainSubject
import vn.hethong.core.needsPhoto
import vn.hethong.core.recordOrPreview
import vn.hethong.core.startStudy
import vn.hethong.core.studySession
import vn.hethong.core.title

/** Môn học chính có thể đổi sang khi có bài sắp đến hạn. */
private val DEADLINE_SUBJECTS = listOf(Subject.TRIET, Subject.TOAN, Subject.VE, Subject.LAP_TRINH, Subject.DO_HOA, Subject.TIENG_ANH, Subject.KHAC)

@Composable
fun StartStudySheet(model: AppModel, ask: Sheet.StartStudy) {
    val s = model.game
    val today = model.today
    val rec = s.recordOrPreview(today)
    val owed = s.carriedTo(today).firstOrNull { it.mission == ask.mission }
    val planned = s.plan.day(today).subject
    var deadline by remember { mutableStateOf(ask.kind == SessionKind.HOC && rec.deadline != null) }
    var subject by remember {
        mutableStateOf(
            when (ask.kind) {
                SessionKind.HOC -> s.mainSubject(today)
                SessionKind.MON_PHU -> Subject.LAP_TRINH
                SessionKind.MEDIA -> Subject.MEDIA
                SessionKind.HOAN -> owed?.subject ?: if (ask.mission == MissionId.MON_PHU) Subject.LAP_TRINH else planned
                else -> planned
            },
        )
    }
    val side = ask.kind == SessionKind.MON_PHU || (ask.kind == SessionKind.HOAN && ask.mission == MissionId.MON_PHU)
    val graded = subject.graded && !deadline && ask.kind != SessionKind.VUNG_PHAT
    var own by remember { mutableStateOf(false) }
    var math by remember { mutableStateOf(MathChapter.GIOI_HAN) }
    var code by remember { mutableStateOf(CodeChapter.CO_BAN) }
    var count by remember { mutableIntStateOf(if (side) 3 else 4) }
    var ownCount by remember { mutableIntStateOf(4) }
    var topic by remember { mutableStateOf("") }

    val title = when (ask.kind) {
        SessionKind.HOC -> "Học chính"
        SessionKind.MON_PHU -> "Môn phụ"
        SessionKind.MEDIA -> "Media"
        SessionKind.HOAN -> "Việc hoãn từ ${owed?.let { java.time.LocalDate.parse(it.from).dayMonth() } ?: "hôm qua"}"
        else -> "Học bù 30 phút"
    }
    SheetFrame(model, title, "Đủ ${Rules.MIN_STUDY_MINUTES} phút mới nhận \"xong\". Giờ tính từ lúc bấm bắt đầu.") {
        when {
            ask.kind == SessionKind.HOC -> {
                CutText(if (deadline) "Bài ${subject.label} sắp đến hạn" else "Hôm nay: ${planned.label}", Type.Head, Ink.Bright)
                SwitchLine("Có bài hoặc dự án sắp đến hạn", deadline, note = "Đổi sang môn khác, không giao bài, nộp ảnh tiến độ.") {
                    deadline = it
                    if (!it) subject = planned
                }
                if (deadline) Choices(DEADLINE_SUBJECTS, subject, { it.label }, { subject = it })
            }
            side && owed?.subject == null -> Choices(listOf(Subject.LAP_TRINH, Subject.DO_HOA), subject, { it.label }, { subject = it })
            ask.kind == SessionKind.VUNG_PHAT -> Choices(DEADLINE_SUBJECTS, subject, { it.label }, { subject = it })
            else -> CutText(subject.label, Type.Head, Ink.Bright)
        }
        if (graded) {
            Choices(listOf(false, true), own, { if (it) "Bài của lớp" else "Hệ thống giao bài" }, { own = it })
            if (own) {
                Txt("Làm bài của lớp hoặc sách, tự chấm từng bài rồi nộp ảnh bài giải.", Type.Body, Ink.Soft)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt("Số bài sẽ làm", Type.Body, Ink.Text, Modifier.weight(1f))
                    Stepper(ownCount, { ownCount = it }, 1..20, describe = "1 bài")
                }
            } else {
                CutText("Chương", Type.Label, Ink.Soft)
                if (subject == Subject.TOAN) Choices(MathChapter.entries, math, { it.label }, { math = it })
                else Choices(CodeChapter.entries, code, { it.label }, { code = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(if (subject == Subject.LAP_TRINH) "Số bài (${s.options.codeLanguage.label})" else "Số bài", Type.Body, Ink.Text, Modifier.weight(1f))
                    Stepper(count, { count = it }, if (side) 2..3 else 3..5, describe = "1 bài")
                }
            }
        }
        if (!graded || own) Field(topic, { topic = it.take(60) }, Modifier.fillMaxWidth(), "Chủ đề, không bắt buộc")
        Key(
            "Bắt đầu ${clockText(model.now.minute)}",
            {
                val reply = model.act {
                    startStudy(
                        StudyRequest(
                            kind = ask.kind, subject = subject, topic = topic, math = math, code = code, count = count,
                            ownCount = if (graded && own) ownCount else 0, deadline = deadline, mission = ask.mission,
                        ),
                    )
                }
                if (reply.accepted) {
                    model.clearPhotos(STUDY_PHOTO)
                    model.open(Page.Study)
                }
            },
            Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOOK,
        )
    }
}

const val STUDY_PHOTO = "hoc"

/** Màn hình luôn sáng khi đang làm bài, tập hoặc thử thách. */
@Composable
fun KeepAwake(model: AppModel) = DisposableEffect(Unit) {
    model.device.keepAwake(true)
    onDispose { model.device.keepAwake(false) }
}

@Composable
fun StudyPage(model: AppModel) {
    val s = model.game
    val session = s.studySession()
    if (session == null) {
        LaunchedEffect(Unit) { model.close(Page.Study) }
        return
    }
    KeepAwake(model)
    var active by remember { mutableIntStateOf(-1) }
    val ready = session.minutesAt(model.tick) >= session.minMinutes
    val blank = session.exercises.count { !it.answered }
    val photo = s.needsPhoto(session)
    val missingPhoto = photo && model.photosOf(STUDY_PHOTO).isEmpty()
    PageFrame(
        session.title, { model.back() }, note = session.topic.ifEmpty { null },
        bottom = {
            ConfirmKey(
                if (ready) "Xong, nộp bài" else "Nộp được từ ${clockText(session.readyAt(model.tick).minute)}",
                if (blank in 1 until session.exercises.size) "Còn $blank bài chưa trả lời. Nộp luôn thì các bài đó tính sai." else null,
                {
                    val reply = model.act { finishStudy(model.prints(STUDY_PHOTO)) }
                    if (reply.accepted) {
                        model.clearPhotos(STUDY_PHOTO)
                        model.close(Page.Study)
                        if (session.exercises.isNotEmpty() || model.quickQuestions().isNotEmpty()) model.open(Page.LessonResult)
                    }
                },
                Modifier.fillMaxWidth(), Finish.BRASS, if (ready) Icon.CHECK else Icon.LOCK, enabled = ready && !missingPhoto,
            )
            if (ready && missingPhoto) Txt("Còn thiếu 1 ảnh của buổi này.", Type.Small, Ink.Brass)
        },
    ) {
        Plate { SessionClock(session, model.tick) }
        if (session.exercises.isEmpty()) {
            Plate(title = "Đang học ${session.subject.label}") {
                Txt(
                    if (session.deadline) "Làm bài hoặc dự án sắp đến hạn. Xong thì chụp tiến độ."
                    else "Học xong viết ghi chép hoặc bài vẽ ra giấy, chụp lại để nộp. Sau buổi có 1 câu hỏi nhanh, đúng thì +5 XP.",
                )
            }
        }
        session.exercises.forEachIndexed { i, e ->
            Plate(title = "Bài ${i + 1}", trailing = { LevelTag(e) }) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (session.ownProblems) {
                        Txt("Làm xong đối chiếu đáp án của lớp hoặc sách rồi tự chấm.", Type.Body, Ink.Soft)
                        Choices(listOf(Exercise.DONE, "sai"), e.given, { if (it == Exercise.DONE) "Làm đúng" else "Làm sai" }, { v -> model.change { answer(session.kind, i, v) } })
                    } else {
                        Question(e)
                        AnswerBox(e, active == i, { active = if (it) i else -1 }) { v -> model.change { answer(session.kind, i, v) } }
                        HintArea(model, i, e, graded = false)
                    }
                }
            }
        }
        if (photo) Plate { PhotoRow(model, STUDY_PHOTO, if (session.deadline) "Ảnh tiến độ bài làm" else if (session.ownProblems) "Ảnh bài giải" else "Ảnh ghi chép hoặc bài vẽ của buổi này") }
        ConfirmKey(
            "Hủy buổi học", "Hủy thì mất số phút đã học. Chưa tính lỗi, còn học lại được trước khi tổng kết.",
            { model.act { cancelSession(session) }; model.close(Page.Study) }, Modifier.fillMaxWidth(), Finish.RUST, compact = true,
        )
    }
}

@Composable
private fun LevelTag(e: Exercise) {
    if (e.format != AnswerFormat.PHOTO) Tag(if (e.level <= 1) "dễ" else if (e.level == 2) "vừa" else "khó", if (e.level <= 1) Ink.Soft else if (e.level == 2) Ink.Text else Ink.Brass)
}

/** Câu hỏi nhanh chưa trả lời của hôm nay. */
fun AppModel.quickQuestions(): List<Pair<MissionId, StudyLog>> {
    val rec = game.record(today) ?: return emptyList()
    if (rec.closed) return emptyList()
    return listOfNotNull(rec.study?.let { MissionId.HOC to it }, rec.side?.let { MissionId.MON_PHU to it }).filter { it.second.quickAsk != null }
}

/** Kết quả buổi học: đúng sai từng bài, không lộ đáp án. */
@Composable
fun LessonResultPage(model: AppModel) {
    val s = model.game
    val lesson = s.lastLesson?.takeIf { it.date == model.today.toString() }
    val quick = model.quickQuestions()
    val right = lesson?.exercises?.count { it.isRight() } ?: 0
    PageFrame(
        lesson?.let { "Đúng $right/${it.exercises.size} bài" } ?: "Câu hỏi nhanh", { model.back() }, note = lesson?.subject?.label,
        bottom = { Key("Về màn chính", { model.show(Tab.TODAY) }, Modifier.fillMaxWidth()) },
    ) {
        quick.forEach { (mission, log) ->
            val ask = log.quickAsk!!
            Plate(title = "Câu hỏi nhanh ${log.subject.label}", note = "Không bắt buộc. Đúng thì +${Rules.XP_QUICK} XP và Trí tuệ +1, sai không mất gì.") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Question(ask)
                    if (log.quick == null) {
                        ask.choices.forEach { c -> Key(c, { model.act { answerQuick(mission, c) } }, Modifier.fillMaxWidth(), compact = true) }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Stud(if (log.quick == true) Mark.DONE else Mark.MISSED)
                            Spacer(Modifier.width(12.dp))
                            Txt("${ask.given}", Type.Strong, Ink.Text)
                        }
                        Txt(if (log.quick == true) "Đúng." else "Chưa đúng. Xem lại phần này trong giáo trình.", Type.Body, if (log.quick == true) Ink.Ok else Ink.Soft)
                    }
                }
            }
        }
        if (lesson != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CutText("Chuỗi đúng ${s.rightStreak}", Type.Head, Ink.Brass, Modifier.weight(1f))
                Txt("đúng liên tiếp càng dài, Trí tuệ càng tăng", Type.Small, Ink.Soft)
            }
            lesson.exercises.forEachIndexed { i, e ->
                Plate(title = "Bài ${i + 1}", trailing = { Stud(if (e.isRight()) Mark.DONE else Mark.MISSED) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Question(e)
                        if (e.format != AnswerFormat.PHOTO) {
                            Pocket(Modifier.fillMaxWidth()) {
                                Txt("Bạn trả lời", Type.Small, Ink.Soft)
                                Txt(e.given?.let { MathMarkup.plain(it) } ?: "bỏ trống", Type.Strong, if (e.given == null) Ink.Faint else Ink.Bright)
                            }
                        }
                        if (!e.isRight()) HintArea(model, i, e, graded = true)
                    }
                }
            }
            if (right < lesson.exercises.size) Txt("Hệ thống chỉ báo đúng sai, không đưa đáp án. Muốn biết hướng sửa thì dùng Thẻ gợi ý bài.", Type.Small, Ink.Soft)
        }
    }
}

const val ENGLISH_PHOTO = "tieng-anh"

@Composable
fun EnglishSheet(model: AppModel) {
    val s = model.game
    val day = s.plan.day(model.today)
    val lesson = day.englishClass
    var online by remember { mutableStateOf(lesson != null && model.now.minute >= lesson.start) }
    val owed = s.carriedTo(model.today).any { it.mission == MissionId.TIENG_ANH && !it.done }
    SheetFrame(model, "Tiếng Anh", if (owed) "Việc hoãn từ hôm qua được tính trước." else "${day.englishMinutes.coerceAtLeast(15)} phút trên app học, hoặc giờ lớp trực tuyến.") {
        if (lesson != null) Choices(listOf(false, true), online, { if (it) "Lớp trực tuyến" else "Học trên app" }, { online = it })
        PhotoRow(model, ENGLISH_PHOTO, if (online) "Ảnh màn hình lớp trực tuyến hôm nay" else "Ảnh màn hình app học hôm nay, có số phút hoặc chuỗi ngày")
        Spacer(Modifier.height(2.dp))
        val need = s.options.requirePhoto && model.photosOf(ENGLISH_PHOTO).isEmpty()
        Key("Check Tiếng Anh", {
            val reply = model.act { checkEnglish(model.prints(ENGLISH_PHOTO), online) }
            if (reply.accepted) {
                model.clearPhotos(ENGLISH_PHOTO)
                model.sheet = null
            }
        }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.ENGLISH, enabled = !need)
    }
}
