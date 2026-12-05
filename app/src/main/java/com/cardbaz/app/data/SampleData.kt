package com.cardbaz.app.data

data class MatchUi(
    val id: Int,
    val won: Boolean,
    val ourScore: Int,
    val theirScore: Int,
    val online: Boolean,
    val day: String,
    val rounds: Int
)

data class LeaderUi(
    val rank: Int,
    val name: String,
    val score: Int
)

object SampleData {
    val history = listOf(
        MatchUi(1, true, 210, 185, false, "امروز", 5),
        MatchUi(2, false, 180, 205, true, "امروز", 6),
        MatchUi(3, true, 235, 160, false, "دیروز", 9),
        MatchUi(4, true, 200, 195, true, "دیروز", 5),
        MatchUi(5, false, 170, 215, false, "شنبه", 6)
    )

    val leaders = listOf(
        LeaderUi(1, "بازیکن ۱", 2840),
        LeaderUi(2, "بازیکن ۲", 2715),
        LeaderUi(3, "بازیکن ۳", 2590),
        LeaderUi(4, "بازیکن ۴", 2410),
        LeaderUi(5, "بازیکن ۵", 2295),
        LeaderUi(6, "بازیکن ۶", 2180),
        LeaderUi(7, "بازیکن ۷", 2075),
        LeaderUi(8, "بازیکن ۸", 1980)
    )
}