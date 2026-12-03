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
        MatchUi(1, true, 520, 465, false, "امروز", 5),
        MatchUi(2, false, 480, 510, true, "امروز", 6),
        MatchUi(3, true, 1035, 820, false, "دیروز", 9),
        MatchUi(4, true, 505, 490, true, "دیروز", 5),
        MatchUi(5, false, 410, 530, false, "شنبه", 6)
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