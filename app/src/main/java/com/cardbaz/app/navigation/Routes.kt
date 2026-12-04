package com.cardbaz.app.navigation

import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.Seat

object Routes {
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val SETUP = "gharat_setup"
    const val GHARAT_GAME = "gharat_game/{players}/{team}/{target}/{difficulty}/{resume}/{humans}"
    const val ONLINE = "online_soon"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val LEADERBOARD = "leaderboard"
    const val SETTINGS = "settings"
    const val TUTORIAL = "tutorial"

    fun gharatGame(
        rules: GharatRules,
        difficulty: AiDifficulty,
        resume: Boolean,
        humanSeats: Set<Seat>
    ): String {
        val mask = humanSeats.sumOf { seat -> 1 shl seat.ordinal }
        return "gharat_game/${rules.playerCount}/${rules.teamMode}/${rules.targetScore}/${difficulty.ordinal}/$resume/$mask"
    }

    fun humanSeatsFrom(mask: Int): Set<Seat> =
        Seat.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()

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