package vn.hethong.app

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi

/**
 * Đếm nhịp vẽ lúc màn hình đang chuyển động. Chỉ kết luận máy chậm khi suốt 2 giây chuyển động gần nhất,
 * phần lớn thời gian vẽ dưới 38 hình mỗi giây vì chip đồ họa làm không kịp.
 */
class SlowMeter {
    private class Frame(val gap: Long, val slow: Boolean)

    private val recent = ArrayDeque<Frame>()
    private var lastStart = 0L
    private var lastEnd = 0L

    /** Thêm một hình vừa vẽ, tính bằng nano giây: lúc bắt đầu, tổng thời gian, phần của chip đồ họa. Trả về true khi máy chậm hẳn. */
    fun add(start: Long, total: Long, drawing: Long): Boolean {
        val gap = start - lastStart
        val busy = lastStart != 0L && start < lastEnd
        lastStart = start
        lastEnd = start + total
        if (gap <= 0) return false
        // Hình đứng yên hoặc lâu lâu mới vẽ lại thì không nói lên điều gì.
        if (!busy && gap > SMOOTH) return false
        recent.addLast(Frame(gap, busy && gap > SMOOTH && drawing > HEAVY))
        while (recent.size > ENOUGH && recent.sumOf { it.gap } - recent.first().gap >= WINDOW) recent.removeFirst()
        val all = recent.sumOf { it.gap }
        val slow = recent.filter { it.slow }
        return all >= WINDOW && slow.size >= ENOUGH && slow.sumOf { it.gap } >= all * 7 / 10
    }

    private companion object {
        const val MS = 1_000_000L
        const val SMOOTH = 26 * MS
        const val HEAVY = 20 * MS
        const val WINDOW = 2_000 * MS
        const val ENOUGH = 5
    }
}

/** Nghe Android báo thời gian vẽ từng hình của [activity], gọi [onSlow] một lần nếu máy vẽ không kịp. */
@RequiresApi(Build.VERSION_CODES.S)
class Pace(private val activity: Activity, private val onSlow: () -> Unit) : Window.OnFrameMetricsAvailableListener {
    private val meter = SlowMeter()
    private var listening = false

    fun listen(on: Boolean) {
        if (listening == on) return
        listening = on
        if (on) activity.window.addOnFrameMetricsAvailableListener(this, Handler(Looper.getMainLooper())) else activity.window.removeOnFrameMetricsAvailableListener(this)
    }

    override fun onFrameMetricsAvailable(window: Window, m: FrameMetrics, dropCountSinceLastInvocation: Int) {
        // Hình đầu tiên còn phải nạp chương trình tô thép, không tính.
        if (!listening || m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return
        val sending = m.getMetric(FrameMetrics.SYNC_DURATION) + m.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION) + m.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION)
        val drawing = maxOf(m.getMetric(FrameMetrics.GPU_DURATION), sending)
        if (meter.add(m.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), m.getMetric(FrameMetrics.TOTAL_DURATION), drawing)) {
            listen(false)
            onSlow()
        }
    }
}
