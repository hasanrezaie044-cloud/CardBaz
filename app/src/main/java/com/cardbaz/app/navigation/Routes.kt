package com.cardbaz.app.navigation

import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.GharatRules

object Routes {
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val SETUP = "gharat_setup"
    const val GHARAT_GAME = "gharat_game/{players}/{team}/{target}/{difficulty}/{resume}"
    const val ONLINE = "online_soon"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val LEADERBOARD = "leaderboard"
    const val SETTINGS = "settings"
    const val TUTORIAL = "tutorial"

    fun gharatGame(
        rules: GharatRules,
        difficulty: AiDifficulty,
        resume: Boolean
    ): String = "gharat_game/${rules.playerCount}/${rules.teamMode}/${rules.targetScore}/${difficulty.ordinal}/$resume"

    val debugDestinations = listOf(
        LOGIN to "۰۱ ورود",
        DASHBOARD to "۰۲ داشبورد",
        SETUP to "۰۳ شروع غارت",
        HISTORY to "۰۴ تاریخچه",
        PROFILE to "۰۵ پروفایل",
        LEADERBOARD to "۰۶ رتبه‌بندی",
        SETTINGS to "۰۷ تنظیمات",
        TUTORIAL to "۰۸ آموزش",
        ONLINE to "۰۹ آنلاین (به‌زودی)"
    )
}