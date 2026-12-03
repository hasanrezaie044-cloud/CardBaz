package com.cardbaz.app.navigation

object Routes {
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val MODE = "mode"
    const val AI_LEVEL = "ai_level"
    const val CREATE_ROOM = "create_room"
    const val INVITE_CODE = "invite_code"
    const val MATCHMAKING = "matchmaking"
    const val GAME_TABLE = "game_table"
    const val OFFLINE_GAME = "offline_game/{level}"

    fun offlineGame(level: Int): String = "offline_game/$level"
    const val HAND = "hand"
    const val BIDDING = "bidding"
    const val TRUMP = "trump"
    const val KITTY = "kitty"
    const val SCORES = "scores"
    const val RESULT = "result"
    const val HISTORY = "history"
    const val PROFILE = "profile"
    const val LEADERBOARD = "leaderboard"
    const val SETTINGS = "settings"
    const val TUTORIAL = "tutorial"
    const val RECONNECT = "reconnect"

    val debugDestinations = listOf(
        LOGIN to "۰۱ ورود",
        DASHBOARD to "۰۲ داشبورد",
        MODE to "۰۳ حالت بازی",
        AI_LEVEL to "۰۴ هوش مصنوعی",
        CREATE_ROOM to "۰۵ ساخت اتاق",
        INVITE_CODE to "۰۶ کد دعوت",
        MATCHMAKING to "۰۷ جستجوی حریف",
        GAME_TABLE to "۰۸ میز بازی",
        HAND to "۰۹ دست بازیکن",
        BIDDING to "۱۰ مزایده",
        TRUMP to "۱۱ انتخاب حکم",
        KITTY to "۱۲ کیتی",
        SCORES to "۱۳ امتیازات",
        RESULT to "۱۴ نتیجه",
        HISTORY to "۱۵ تاریخچه",
        PROFILE to "۱۶ پروفایل",
        LEADERBOARD to "۱۷ رتبه‌بندی",
        SETTINGS to "۱۸ تنظیمات",
        TUTORIAL to "۱۹ آموزش",
        RECONNECT to "۲۰ اتصال مجدد"
    )
}