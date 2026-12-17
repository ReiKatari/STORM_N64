package com.stormn64.emulator.data

data class RaUserProfile(
    val connected: Boolean = false,
    val username: String = "",
    val points: Int = 0,
    val softcorePoints: Int = 0,
    val rank: Int = 0,
    val motto: String = "",
    val avatarUrl: String = "",
    val unreadMessages: Int = 0,
    val error: String = "",
)

data class RaLoginResult(
    val success: Boolean,
    val profile: RaUserProfile = RaUserProfile(),
    val token: String = "",
    val error: String = "",
)

data class RaConnectionDiagnostics(
    val serverReachable: Boolean,
    val latencyMs: Long,
    val authenticated: Boolean,
    val username: String,
    val message: String,
)

data class RaAchievementBadge(
    val id: Int,
    val title: String,
    val description: String,
    val points: Int,
    val badgeName: String = "",
    val memAddr: String = "",
    val flags: Int = 3,
    val type: String = "",
    val isUnofficial: Boolean = flags != 3,
    val unlockedCasual: Boolean = false,
    val unlocked: Boolean = unlockedCasual,
    val unlockedHardcore: Boolean = false,
) {
    val badgeUrl: String
        get() = if (badgeName.isNotBlank()) {
            val suffix = if (unlocked || unlockedCasual || unlockedHardcore) "" else "_lock"
            "https://media.retroachievements.org/Badge/${badgeName}${suffix}.png"
        } else ""
}

typealias RaAchievement = RaAchievementBadge

data class RaLeaderboardEntry(
    val rank: Int,
    val user: String,
    val scoreFormatted: String,
)

data class RaLeaderboard(
    val id: Int,
    val title: String,
    val description: String,
    val mem: String = "",
    val format: String = "",
    val lowerIsBetter: Boolean = false,
    val hidden: Boolean = false,
    val entries: List<RaLeaderboardEntry> = emptyList(),
)

data class RaGameSession(
    val gameId: Int,
    val gameTitle: String,
    val gameIconUrl: String,
    val boxArtUrl: String = "",
    val richPresencePatch: String = "",
    val gameHash: String = "",
    val achievements: List<RaAchievementBadge> = emptyList(),
    val leaderboards: List<RaLeaderboard> = emptyList(),
) {
    val totalCount: Int get() = achievements.size
    val unlockedCount: Int get() = achievements.count { it.unlocked || it.unlockedCasual || it.unlockedHardcore }
    val hardcoreUnlockedCount: Int get() = achievements.count { it.unlockedHardcore }
    val casualOnlyCount: Int get() = achievements.count { (it.unlocked || it.unlockedCasual) && !it.unlockedHardcore }
    val softcoreOnlyCount: Int get() = casualOnlyCount
    val missableCount: Int get() = achievements.count { it.type.equals("missable", ignoreCase = true) }
    val totalPoints: Int get() = achievements.sumOf { it.points }
    val earnedPoints: Int get() = achievements.filter { it.unlocked || it.unlockedCasual || it.unlockedHardcore }.sumOf { it.points }
    val hardcoreEarnedPoints: Int get() = achievements.filter { it.unlockedHardcore }.sumOf { it.points }
    val completionPercent: Int get() = if (totalCount == 0) 0 else ((unlockedCount * 100) / totalCount)
    val hardcorePercent: Int get() = if (totalCount == 0) 0 else ((hardcoreUnlockedCount * 100) / totalCount)
    val webUrl: String get() = "https://retroachievements.org/game/$gameId"
}

