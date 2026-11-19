package com.echinese.core.data.mock

import com.echinese.core.data.api.LocalProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 内存版本机进度（截图测试、没有数据库时）；有数据库时由 core:data progress 包的实现替换。 */
class MockLocalProgress(private val courses: MockCourseRepository) : LocalProgress {
    private val _has = MutableStateFlow(false)
    override val hasProgress: StateFlow<Boolean> = _has

    override suspend fun clear() {
        courses.resetProgress()
        _has.value = false
    }

    override suspend fun startFrom(courseId: String, nodeId: String) {
        courses.startFrom(nodeId)
        _has.value = true
    }
}
