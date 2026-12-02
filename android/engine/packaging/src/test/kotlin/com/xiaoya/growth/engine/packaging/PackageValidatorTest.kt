package com.xiaoya.growth.engine.packaging

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageValidatorTest {

    private val sha = "a".repeat(64)
    private val validator = PackageValidator()

    private fun files() = listOf(
        ManifestFileDto("curriculum/curriculum.json", sha, 10),
        ManifestFileDto("activities/fruit-cards.json", sha, 10),
        ManifestFileDto("resources/images/apple.jpg", sha, 10),
        ManifestFileDto("resources/audio/apple.mp3", sha, 10),
    )

    private fun manifest() = ManifestDto(
        manifestVersion = "1.0", schemaVersion = 1,
        packageId = "english-basic", productId = "english",
        packageName = "英语启蒙基础包", productName = "英语启蒙", packageVersion = "1.0.0",
        icon = "resources/images/apple.jpg",
        curricula = listOf("curriculum/curriculum.json"),
        activities = listOf("activities/fruit-cards.json"),
        files = files(),
    )

    private fun curriculum() = CurriculumDto(
        schemaVersion = 1, curriculumId = "english-basic", curriculumName = "水果单元", version = "1.0.0",
        nodes = listOf(CurriculumNodeDto("l1", "LESSON", null, "认单词", sortOrder = 1, cover = "resources/images/apple.jpg")),
        tasks = listOf(
            TaskDto(
                taskCode = "t1", nodeCode = "l1", title = "认识水果", required = true, sortOrder = 1,
                completionRule = CompletionRuleDto("ALL_REQUIRED", 1),
                activities = listOf(ActivityBindingDto("fruit-cards", true, 1)),
            )
        ),
    )

    private fun activity() = ActivityDto(
        schemaVersion = 1, activityCode = "fruit-cards", activityType = "vocabulary_card", componentVersion = "1.0.0",
        capabilities = CapabilitiesDto(listOf("touch", "dpad"), pause = true, resume = true, checkpoint = true),
        completionRule = CompletionRuleDto("CARDS_ALL_SEEN", 1),
        config = buildJsonObject {
            put("items", buildJsonArray {
                add(buildJsonObject {
                    put("item_id", "apple"); put("word", "Apple")
                    put("image", "resources/images/apple.jpg"); put("audio", "resources/audio/apple.mp3")
                })
            })
        },
    )

    private fun paths() = files().map { it.path }.toSet()

    @Test
    fun validPackagePasses() {
        val errors = validator.validate(
            manifest(),
            mapOf("curriculum/curriculum.json" to curriculum()),
            mapOf("activities/fruit-cards.json" to activity()),
            paths(),
        )
        assertEquals(emptyList<String>(), errors)
    }

    @Test
    fun brokenNodeReferenceFails() {
        val bad = curriculum().copy(tasks = listOf(curriculum().tasks[0].copy(nodeCode = "missing")))
        val errors = validator.validate(
            manifest(), mapOf("curriculum/curriculum.json" to bad),
            mapOf("activities/fruit-cards.json" to activity()), paths(),
        )
        assertTrue(errors.any { it.contains("不存在节点") })
    }

    @Test
    fun missingResourceFails() {
        val errors = validator.validate(
            manifest(), mapOf("curriculum/curriculum.json" to curriculum()),
            mapOf("activities/fruit-cards.json" to activity()),
            paths() - "resources/audio/apple.mp3",
        )
        assertTrue(errors.any { it.contains("资源缺失") })
    }

    @Test
    fun manifestJsonParses() {
        val json = Json { ignoreUnknownKeys = true }
        val text = """
            {"manifest_version":"1.0","schema_version":1,"package_id":"english-basic","product_id":"english",
             "package_name":"包","product_name":"产品","package_version":"1.0.0",
             "curricula":["curriculum/curriculum.json"],"activities":["activities/fruit-cards.json"],
             "files":[{"path":"curriculum/curriculum.json","sha256":"$sha","size":10}]}
        """.trimIndent()
        val m = json.decodeFromString(ManifestDto.serializer(), text)
        assertEquals("english-basic", m.packageId)
        assertEquals(1, m.files.size)
    }

    @Test
    fun installStateMachine() {
        assertTrue(InstallStatus.canTransition(InstallStatus.VALIDATING, InstallStatus.INSTALLING))
        assertTrue(InstallStatus.canTransition(InstallStatus.INSTALLING, InstallStatus.INSTALLED))
        assertFalse(InstallStatus.canTransition(InstallStatus.INSTALLED, InstallStatus.IMPORTING))
        assertFalse(InstallStatus.canTransition(InstallStatus.UNINSTALLED, InstallStatus.INSTALLED))
    }
}