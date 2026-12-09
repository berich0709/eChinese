package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.Langs
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** LearnCourseContent 的后端课程索引（CT-3 ②）：课时 → cr_ 课程 + semver。 */
class LearnCourseIndexTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun 选课表里的后端课被识别_转换过的课时能换回课程和版本() = runTest {
        withDatabase { db ->
            val content = content(db, mapOf("1/exam" to LearnSamples.HSK1))
            assertTrue(content.isBackendCourse(LearnSamples.HSK1))
            assertFalse(content.isBackendCourse("course-hsk3"))
            assertNull(content.lessonRef("L-3-04"))

            content.lesson("ls_h1l100000000")

            assertEquals(
                LearnLessonRef(LearnSamples.HSK1, "ls_h1l100000000", LearnSamples.VERSION),
                content.lessonRef("ls_h1l100000000"),
            )
        }
    }

    @Test
    fun 不在选课表里的课不算后端课() = runTest {
        withDatabase { db ->
            val content = content(db, mapOf("1/exam" to LearnSamples.HSK1))
            assertFalse(content.isBackendCourse(LearnSamples.HSK2))
            assertNull(content.lessonRef("ls_h2l300000000"))
        }
    }

    private fun content(
        db: com.echinese.core.data.db.EchineseDb,
        slots: Map<String, String>,
    ): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, LearnSampleServer().engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = slots,
        uiLang = { Langs.ZH },
    )
}
