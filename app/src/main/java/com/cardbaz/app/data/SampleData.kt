package com.cardbaz.app.data

import com.cardbaz.core.designsystem.CardRank
import com.cardbaz.core.designsystem.CardSuit
import com.cardbaz.core.designsystem.CardUi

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
    val hand = listOf(
        CardUi(CardRank.ACE, CardSuit.SPADES),
        CardUi(CardRank.KING, CardSuit.SPADES),
        CardUi(CardRank.TEN, CardSuit.HEARTS),
        CardUi(CardRank.ACE, CardSuit.HEARTS),
        CardUi(CardRank.QUEEN, CardSuit.DIAMONDS),
        CardUi(CardRank.NINE, CardSuit.DIAMONDS),
        CardUi(CardRank.JACK, CardSuit.CLUBS),
        CardUi(CardRank.SEVEN, CardSuit.CLUBS),
        CardUi(CardRank.FIVE, CardSuit.DIAMONDS)
    )

    val kitty = listOf(
        CardUi(CardRank.KING, CardSuit.HEARTS, "kitty-1"),
        CardUi(CardRank.TEN, CardSuit.DIAMONDS, "kitty-2"),
        CardUi(CardRank.EIGHT, CardSuit.CLUBS, "kitty-3"),
        CardUi(CardRank.SIX, CardSuit.SPADES, "kitty-4")
    )

    val trick = listOf(
        CardUi(CardRank.SEVEN, CardSuit.HEARTS, "trick-1"),
        CardUi(CardRank.JACK, CardSuit.HEARTS, "trick-2"),
        CardUi(CardRank.NINE, CardSuit.HEARTS, "trick-3"),
        CardUi(CardRank.KING, CardSuit.HEARTS, "trick-4")
    )

    val history = listOf(
        MatchUi(1, true, 200, 165, false, "امروز", 12),
        MatchUi(2, false, 185, 200, true, "امروز", 14),
        MatchUi(3, true, 200, 120, false, "دیروز", 10),
        MatchUi(4, true, 205, 180, true, "دیروز", 13),
        MatchUi(5, false, 140, 200, false, "شنبه", 11)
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