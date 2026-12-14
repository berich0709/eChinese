package com.echinese.shell

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.learn.LearnCourseContent
import com.echinese.core.model.Langs
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-6：后端课程包转换出来的每一步都要能被 shell 的 StepPlugin 注册表识别。
 *
 * core:data 的转换是 internal，按模块规则 core:data 也不能依赖 shell；所以这里用 LearnCourseContent
 * 的公开入口把一份最小的后端课程文档（组件 payload 形状取自 resources/learn-v5 的真实样例）跑完整管道：
 * 选课 → 拉 entry → 组件适配 → Item.toStep() → StepResolver。课程包 contentVersion 故意设成 1.0.0
 * （learnVersionInt = 1_000_000，正是真机上误写进 Item.version 的值）：如果版本再退回课程包版本，
 * 每一步都会变成 Resolution.Unsupported（「需要更新 App」），这个测试会立刻失败。
 */
class LearnStepRegistryTest {

    private val courseId = "cr_registry"
    private val packId = "pack-registry"
    private val contentVersion = "1.0.0"

    @Test
    fun 后端课程转换后的步骤都能被插件注册表识别() = runTest {
        val content = LearnCourseContent(
            remote = FakeLearnContentApi(),
            fallback = MockContentApi(),
            db = null,
            localSlots = mapOf("1/exam" to courseId),
            uiLang = { Langs.ZH },
        )
        val lesson = content.lesson("ls_registry") ?: error("lesson not converted")
        // ② 课程包版本只给 CourseLesson；1.0.0 → 1_000_000。
        assertEquals(1_000_000, lesson.version)

        val items = lesson.sections.flatMap { it.items }
        // ① 每一步的 version 是组件 payload 版本（1），不是课程包版本。
        assertTrue(
            items.all { it.version == 1 },
            "item versions: " + items.joinToString { "${it.id}=${it.version}" },
        )
        assertEquals(
            setOf(
                "explain_card",
                "word_card",
                "single_choice",
                "multi_choice",
                "true_false",
                "match",
                "reorder",
                "fill_blank",
            ),
            items.map { it.type }.toSet(),
            "每类后端组件都要产出对应的现有题型步骤",
        )

        val catalog = StepCatalog(Plugins.steps, Plugins.stems, Plugins.options)
        val resolutions = items.map { StepResolver.resolve(it.toStep(), catalog, StepMode.Learn) }
        val unsupported = resolutions.filterIsInstance<Resolution.Unsupported>()
        assertTrue(
            unsupported.isEmpty(),
            unsupported.joinToString("; ") { "${it.step.type}@${it.step.version}: ${it.reason}" },
        )
        assertEquals(items.size, resolutions.filterIsInstance<Resolution.Playable>().size)
    }

    /** 课程文档的组件 payload 形状取自 resources/learn-v5 的真实两门课，覆盖 9 种已适配组件。 */
    private inner class FakeLearnContentApi : LearnContentApi {
        private val course = LearnCatalogCourse(
            courseId = courseId,
            packId = packId,
            subject = "zh",
            title = "注册表回归",
            contentVersion = contentVersion,
            contentHash = "sha256:0",
        )

        override suspend fun catalog(subject: String): List<LearnCatalogCourse> = listOf(course)

        override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? =
            course.takeIf { it.courseId == courseId }

        override suspend fun manifest(packId: String, contentVersion: String): JsonObject = manifestDocument()

        override suspend fun entry(packId: String, contentVersion: String): JsonObject = entryDocument()

        override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? = buildJsonObject {
            put("schemaVersion", JsonPrimitive(2))
            put(
                "entries",
                buildJsonObject {
                    put(
                        "ke_ni",
                        buildJsonObject {
                            put("category", JsonPrimitive("term"))
                            put(
                                "payload",
                                buildJsonObject {
                                    put("text", JsonPrimitive("你"))
                                    put(
                                        "readings",
                                        buildJsonArray {
                                            add(
                                                buildJsonObject {
                                                    put("pinyin", JsonPrimitive("nǐ"))
                                                    put(
                                                        "senses",
                                                        buildJsonArray {
                                                            add(
                                                                buildJsonObject {
                                                                    put("id", JsonPrimitive("kp_ni"))
                                                                    put("gloss", JsonPrimitive("对方"))
                                                                    put("pos", JsonPrimitive("pronoun"))
                                                                },
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
            put("media", buildJsonArray {})
        }

        override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
            "https://cdn.test/v1/delivery/packs/$packId/versions/$contentVersion/media/$assetId"
    }

    /** 与真实课程包同形的清单：结构版本必须是当前客户端支持的 5 / 2（v5 制品清单 + documentId）。 */
    private fun manifestDocument(): JsonObject = buildJsonObject {
        put("schemaVersion", JsonPrimitive(5))
        put("kind", JsonPrimitive("course"))
        put("visibility", JsonPrimitive("public"))
        put("packId", JsonPrimitive(packId))
        put("documentId", JsonPrimitive(courseId))
        put("contentVersion", JsonPrimitive(contentVersion))
        put("contentSchemaVersion", JsonPrimitive(2))
        put("subject", JsonPrimitive("zh"))
        put("components", buildJsonArray {})
        put(
            "artifacts",
            buildJsonArray {
                add(artifact("entry", "entry.json"))
                add(artifact("knowledge", "knowledge.json"))
            },
        )
        put("media", buildJsonArray {})
        put("hashAlgorithm", JsonPrimitive("sha256"))
        put("hash", JsonPrimitive("sha256:" + "0".repeat(64)))
    }

    private fun artifact(role: String, path: String): JsonObject = buildJsonObject {
        put("role", JsonPrimitive(role))
        put("path", JsonPrimitive(path))
        put("hash", JsonPrimitive("sha256:" + "0".repeat(64)))
        put("bytes", JsonPrimitive(1))
    }

    private fun entryDocument(): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(courseId))
        put("kind", JsonPrimitive("course"))
        put("subject", JsonPrimitive("zh"))
        put("contentVersion", JsonPrimitive(contentVersion))
        put("contentSchemaVersion", JsonPrimitive(2))
        put(
            "outline",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("id", JsonPrimitive("ls_registry"))
                        put("title", localized("注册表回归"))
                        put("entries", buildJsonArray { add(entryRef()) })
                        put(
                            "sections",
                            buildJsonArray {
                                add(section("se_card", cardItem()))
                                add(section("se_choice", questionItem("q_single", choice("single"))))
                                add(section("se_multi", questionItem("q_multi", choice("multiple"))))
                                add(section("se_binary", questionItem("q_binary", choice("binary"))))
                                add(section("se_match", questionItem("q_match", matchComponent())))
                                add(section("se_order", questionItem("q_order", orderComponent())))
                                add(section("se_cloze", questionItem("q_cloze", clozeComponent())))
                                add(section("se_input", questionItem("q_input", inputComponent())))
                            },
                        )
                    },
                )
            },
        )
    }

    private fun section(id: String, item: JsonObject): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("title", localized(id))
        put("items", buildJsonArray { add(item) })
    }

    private fun cardItem(): JsonObject = buildJsonObject {
        put("kind", JsonPrimitive("card"))
        put("id", JsonPrimitive("cd_card"))
        put(
            "components",
            buildJsonArray {
                add(component("ci_text", "text", buildJsonObject { put("body", localized("第一段讲解")) }))
                add(
                    component(
                        "ci_image",
                        "image",
                        buildJsonObject {
                            put("media", media("media_img"))
                            put("alt", localized("图片"))
                        },
                    ),
                )
                add(
                    component(
                        "ci_audio",
                        "audio",
                        buildJsonObject {
                            put("media", media("media_aud"))
                            put("transcript", localized("听录音"))
                        },
                    ),
                )
                add(
                    component(
                        "ci_entry",
                        "entry-card",
                        buildJsonObject {
                            put(
                                "entry",
                                buildJsonObject {
                                    put("entryId", JsonPrimitive("ke_ni"))
                                    put("partId", JsonPrimitive("kp_ni"))
                                },
                            )
                        },
                    ),
                )
            },
        )
    }

    private fun questionItem(id: String, answer: JsonObject): JsonObject = buildJsonObject {
        put("kind", JsonPrimitive("question"))
        put("id", JsonPrimitive(id))
        put("answer", answer)
    }

    private fun choice(mode: String): JsonObject {
        val first = if (mode == "binary") "正确" else "甲"
        val second = if (mode == "binary") "错误" else "乙"
        return component(
            "ci_$mode",
            "choice",
            buildJsonObject {
                put("mode", JsonPrimitive(mode))
                put("optionsLanguage", JsonPrimitive("source"))
                put(
                    "options",
                    buildJsonArray {
                        add(option("a", first))
                        add(option("b", second))
                    },
                )
                put(
                    "correctOptionIds",
                    buildJsonArray {
                        add(JsonPrimitive("a"))
                        if (mode == "multiple") add(JsonPrimitive("b"))
                    },
                )
                if (mode == "multiple") put("partialCredit", JsonPrimitive("proportional"))
            },
        )
    }

    private fun matchComponent(): JsonObject = component(
        "ci_match",
        "match",
        buildJsonObject {
            put("optionsLanguage", JsonPrimitive("source"))
            put(
                "left",
                buildJsonArray {
                    add(node("l1", "你"))
                    add(node("l2", "好"))
                },
            )
            put(
                "right",
                buildJsonArray {
                    add(node("r1", "ni"))
                    add(node("r2", "hao"))
                },
            )
            put(
                "pairs",
                buildJsonArray {
                    add(pair("p1", "l1", "r1"))
                    add(pair("p2", "l2", "r2"))
                },
            )
        },
    )

    private fun orderComponent(): JsonObject = component(
        "ci_order",
        "order",
        buildJsonObject {
            put("optionsLanguage", JsonPrimitive("source"))
            put(
                "tokens",
                buildJsonArray {
                    add(node("t1", "你"))
                    add(node("t2", "好"))
                },
            )
            put(
                "correctOrder",
                buildJsonArray {
                    add(JsonPrimitive("t1"))
                    add(JsonPrimitive("t2"))
                },
            )
        },
    )

    private fun clozeComponent(): JsonObject = component(
        "ci_cloze",
        "cloze",
        buildJsonObject {
            put("stem", JsonPrimitive("我{{bl_1}}学生。"))
            put(
                "blanks",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", JsonPrimitive("bl_1"))
                            put("mode", JsonPrimitive("input"))
                            put("acceptedAnswers", buildJsonArray { add(JsonPrimitive("是")) })
                            put("normalization", JsonPrimitive("trim"))
                        },
                    )
                },
            )
        },
    )

    private fun inputComponent(): JsonObject = component(
        "ci_input",
        "input",
        buildJsonObject {
            put("acceptedAnswers", buildJsonArray { add(JsonPrimitive("ni")) })
            put("normalization", JsonPrimitive("trim-lower"))
            put("inputMode", JsonPrimitive("text"))
        },
    )

    private fun component(id: String, type: String, payload: JsonObject): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("type", JsonPrimitive(type))
        put("version", JsonPrimitive(1))
        put("payload", payload)
    }

    private fun localized(text: String): JsonObject = buildJsonObject { put("zh", JsonPrimitive(text)) }

    private fun media(id: String): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("kind", JsonPrimitive("media"))
    }

    private fun option(id: String, text: String): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("text", JsonPrimitive(text))
    }

    private fun node(id: String, text: String): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("text", JsonPrimitive(text))
    }

    private fun pair(id: String, leftId: String, rightId: String): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("leftId", JsonPrimitive(leftId))
        put("rightId", JsonPrimitive(rightId))
    }

    private fun entryRef(): JsonObject = buildJsonObject {
        put("entryId", JsonPrimitive("ke_ni"))
        put("partId", JsonPrimitive("kp_ni"))
    }
}
