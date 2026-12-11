package com.echinese.core.designsystem.i18n

/** 设计系统自带组件用到的通用文案（按钮、面板等）。 */
object DesignStrings : StringTable {
    override val prefix = "ds."
    override val id = mapOf(
        "ds.check" to "Periksa", "ds.continue" to "Lanjut", "ds.got_it" to "Mengerti", "ds.cancel" to "Batal",
        "ds.close" to "Tutup", "ds.or" to "atau", "ds.search" to "Cari",
        "ds.loading.preparing" to "Menyiapkan kursus…", "ds.loading.slow" to "Jaringan lambat, mohon tunggu",
        "ds.ai.helpful" to "Membantu", "ds.ai.not_helpful" to "Tidak membantu",
        "ds.date" to "{0} {1} {2}", "ds.today" to "Hari ini", "ds.days_left" to "{0} hari lagi", "ds.days_ago" to "{0} hari lalu",
        "ds.date_short" to "{0}, {1} {2}", "ds.countdown_dh" to "{0} hari {1} jam", "ds.countdown_hm" to "{0} jam {1} menit", "ds.countdown_m" to "{0} menit",
        "ds.weekday.1" to "Sen", "ds.weekday.2" to "Sel", "ds.weekday.3" to "Rab", "ds.weekday.4" to "Kam", "ds.weekday.5" to "Jum", "ds.weekday.6" to "Sab", "ds.weekday.7" to "Min",
        "ds.month.1" to "Jan", "ds.month.2" to "Feb", "ds.month.3" to "Mar", "ds.month.4" to "Apr", "ds.month.5" to "Mei", "ds.month.6" to "Jun", "ds.month.7" to "Jul", "ds.month.8" to "Agu", "ds.month.9" to "Sep", "ds.month.10" to "Okt", "ds.month.11" to "Nov", "ds.month.12" to "Des",
        "ds.video.play" to "Putar", "ds.video.pause" to "Jeda", "ds.video.replay" to "Putar ulang",
        "ds.video.retry" to "Coba lagi", "ds.video.failed" to "Video gagal dimuat", "ds.video.loading" to "Memuat video",
        "ds.video.fullscreen" to "Layar penuh", "ds.video.exit_fullscreen" to "Keluar dari layar penuh",
        "ds.video.captions" to "Subtitle", "ds.video.caption.off" to "Mati", "ds.video.caption.zh" to "Mandarin",
        "ds.video.caption.pinyin" to "Pinyin", "ds.video.caption.ui" to "Bahasa aplikasi", "ds.video.speed" to "Kecepatan",
        "ds.video.progress" to "Progres video", "ds.video.seek_back" to "Mundur 10 detik", "ds.video.seek_forward" to "Maju 10 detik",
    )
    override val en = mapOf(
        "ds.check" to "Check", "ds.continue" to "Continue", "ds.got_it" to "Got it", "ds.cancel" to "Cancel",
        "ds.close" to "Close", "ds.or" to "or", "ds.search" to "Search",
        "ds.loading.preparing" to "Preparing your course…", "ds.loading.slow" to "Slow network, please wait",
        "ds.ai.helpful" to "Helpful", "ds.ai.not_helpful" to "Not helpful",
        "ds.date" to "{1} {0}, {2}", "ds.today" to "Today", "ds.days_left" to "{0} days left", "ds.days_ago" to "{0} days ago",
        "ds.date_short" to "{0}, {2} {1}", "ds.countdown_dh" to "{0} d {1} h", "ds.countdown_hm" to "{0} h {1} min", "ds.countdown_m" to "{0} min",
        "ds.weekday.1" to "Mon", "ds.weekday.2" to "Tue", "ds.weekday.3" to "Wed", "ds.weekday.4" to "Thu", "ds.weekday.5" to "Fri", "ds.weekday.6" to "Sat", "ds.weekday.7" to "Sun",
        "ds.month.1" to "Jan", "ds.month.2" to "Feb", "ds.month.3" to "Mar", "ds.month.4" to "Apr", "ds.month.5" to "May", "ds.month.6" to "Jun", "ds.month.7" to "Jul", "ds.month.8" to "Aug", "ds.month.9" to "Sep", "ds.month.10" to "Oct", "ds.month.11" to "Nov", "ds.month.12" to "Dec",
        "ds.video.play" to "Play", "ds.video.pause" to "Pause", "ds.video.replay" to "Replay",
        "ds.video.retry" to "Retry", "ds.video.failed" to "Video failed to load", "ds.video.loading" to "Loading video",
        "ds.video.fullscreen" to "Full screen", "ds.video.exit_fullscreen" to "Exit full screen",
        "ds.video.captions" to "Subtitles", "ds.video.caption.off" to "Off", "ds.video.caption.zh" to "Chinese",
        "ds.video.caption.pinyin" to "Pinyin", "ds.video.caption.ui" to "App language", "ds.video.speed" to "Speed",
        "ds.video.progress" to "Video progress", "ds.video.seek_back" to "Back 10 seconds", "ds.video.seek_forward" to "Forward 10 seconds",
    )
    override val zh = mapOf(
        "ds.check" to "检查", "ds.continue" to "继续", "ds.got_it" to "知道了", "ds.cancel" to "取消",
        "ds.close" to "关闭", "ds.or" to "或", "ds.search" to "搜索",
        "ds.loading.preparing" to "正在准备课程…", "ds.loading.slow" to "网络较慢，请稍候",
        "ds.ai.helpful" to "有帮助", "ds.ai.not_helpful" to "没帮助",
        "ds.date" to "{2}年{1}月{0}日", "ds.today" to "今天", "ds.days_left" to "还有 {0} 天", "ds.days_ago" to "{0} 天前",
        "ds.date_short" to "{2}月{1}日 {0}", "ds.countdown_dh" to "{0} 天 {1} 小时", "ds.countdown_hm" to "{0} 小时 {1} 分钟", "ds.countdown_m" to "{0} 分钟",
        "ds.weekday.1" to "周一", "ds.weekday.2" to "周二", "ds.weekday.3" to "周三", "ds.weekday.4" to "周四", "ds.weekday.5" to "周五", "ds.weekday.6" to "周六", "ds.weekday.7" to "周日",
        "ds.month.1" to "1", "ds.month.2" to "2", "ds.month.3" to "3", "ds.month.4" to "4", "ds.month.5" to "5", "ds.month.6" to "6", "ds.month.7" to "7", "ds.month.8" to "8", "ds.month.9" to "9", "ds.month.10" to "10", "ds.month.11" to "11", "ds.month.12" to "12",
        "ds.video.play" to "播放", "ds.video.pause" to "暂停", "ds.video.replay" to "重新播放",
        "ds.video.retry" to "重试", "ds.video.failed" to "视频加载失败", "ds.video.loading" to "视频加载中",
        "ds.video.fullscreen" to "全屏", "ds.video.exit_fullscreen" to "退出全屏",
        "ds.video.captions" to "字幕", "ds.video.caption.off" to "关闭", "ds.video.caption.zh" to "中文",
        "ds.video.caption.pinyin" to "拼音", "ds.video.caption.ui" to "界面语言", "ds.video.speed" to "倍速",
        "ds.video.progress" to "视频进度", "ds.video.seek_back" to "后退 10 秒", "ds.video.seek_forward" to "前进 10 秒",
    )
}
