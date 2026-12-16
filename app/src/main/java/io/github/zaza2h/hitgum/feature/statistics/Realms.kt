package io.github.zaza2h.hitgum.feature.statistics

internal data class Realm(val level: Int, val title: String, val requiredXp: Int)
internal data class RealmGroup(val name: String, val ranks: List<Realm>)

internal val realmGroups = buildList {
    val numbers = "一二三四五六七八九"
    var level = 0
    var threshold = 0
    fun group(name: String, costPerRank: Int, titles: List<String>) {
        add(RealmGroup(name, titles.map {
            threshold += costPerRank
            Realm(level++, it, threshold)
        }))
    }
    group("凡人", 0, listOf("凡人"))
    group("撸之气", 30, numbers.map { "${it}段撸之气" })
    for ((i, name) in listOf("撸者", "撸师", "大撸师", "撸灵", "撸王", "撸皇", "撸宗", "撸尊").withIndex()) {
        group(name, 40 + i * 10, numbers.map { "${it}星$name" })
    }
    group("巅峰撸尊", 120, numbers.map { "${it}转撸尊" })
    group("半圣", 130, listOf("低级半圣", "中级半圣", "高级半圣"))
    group("撸圣", 140, numbers.flatMap { star ->
        listOf("初期", "中期", "后期").map { stage -> "${star}星撸圣$stage" }
    })
    group("撸帝", 300, listOf("撸帝"))
}

private val ranks = realmGroups.flatMap { it.ranks }

internal class RealmProgression(recordDays: Int, elapsedDays: Long) {
    val recordXp = recordDays * 10L
    val naturalXp = elapsedDays * 2L
    val total = recordXp + naturalXp
    val rank = ranks.last { it.requiredXp <= total }
    val goal = ranks.getOrNull(rank.level + 1)?.let { it.requiredXp - rank.requiredXp }
    val earned = total - rank.requiredXp
    val fraction = goal?.let { earned.toFloat() / it } ?: 1f
}
