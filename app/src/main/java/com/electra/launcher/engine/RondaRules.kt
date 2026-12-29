package com.electra.launcher.engine

import kotlin.random.Random

enum class Suit(val arabicName: String, val mark: String) {
    OROS("الدنانير", "◉"),
    COPAS("الكؤوس", "♜"),
    ESPADAS("السيوف", "⚔"),
    BASTOS("العصي", "♣")
}

data class Card(val rank: Int, val suit: Suit) {
    init {
        require(rank in VALID_RANKS)
    }

    val label: String get() = rank.toString()

    companion object {
        val VALID_RANKS = listOf(1, 2, 3, 4, 5, 6, 7, 10, 11, 12)
    }
}

enum class Side { PLAYER, OPPONENT }
enum class GameMode { CASUAL, TACTICAL, LOCAL }

data class GameState(
    val deck: List<Card>,
    val table: List<Card>,
    val playerHand: List<Card>,
    val opponentHand: List<Card>,
    val playerCaptured: List<Card>,
    val opponentCaptured: List<Card>,
    val playerScore: Int,
    val opponentScore: Int,
    val sideToPlay: Side,
    val lastCapture: Side?,
    val round: Int,
    val targetScore: Int,
    val mode: GameMode,
    val announcement: String? = null,
    val history: List<String> = emptyList(),
    val isFinished: Boolean = false
) {
    val cardsRemaining: Int get() = deck.size
    val activeHand: List<Card> get() = if (sideToPlay == Side.PLAYER) playerHand else opponentHand
}

data class TurnResult(val state: GameState, val announcements: List<String>)

object RondaRules {
    fun newGame(
        seed: Int = 41,
        targetScore: Int = 41,
        mode: GameMode = GameMode.CASUAL
    ): GameState {
        require(targetScore in listOf(41, 61))
        val deck = newDeck(seed)
        val table = deck.take(4)
        val player = deck.drop(4).take(3)
        val opponent = deck.drop(7).take(3)
        val rest = deck.drop(10)
        val initial = GameState(
            deck = rest,
            table = table,
            playerHand = player,
            opponentHand = opponent,
            playerCaptured = emptyList(),
            opponentCaptured = emptyList(),
            playerScore = 0,
            opponentScore = 0,
            sideToPlay = Side.PLAYER,
            lastCapture = null,
            round = 1,
            targetScore = targetScore,
            mode = mode
        )
        return announceDeal(initial, player, opponent, listOf("بسم الله، بدات الروندة"))
    }

    fun play(state: GameState, handIndex: Int): TurnResult {
        require(!state.isFinished) { "The game is over." }
        require(handIndex in state.activeHand.indices) { "The selected card is not in the active hand." }
        val side = state.sideToPlay
        val hand = state.activeHand
        val played = hand[handIndex]
        val remainingHand = hand.filterIndexed { index, _ -> index != handIndex }
        val sameRankOnTable = state.table.any { it.rank == played.rank }
        val captured = captureRun(state.table, played.rank)
        val nextTable = if (captured.isEmpty()) state.table + played else state.table - captured.toSet()
        val events = mutableListOf<String>()
        if (sameRankOnTable) events += "مينتا!"
        var tableAfterPlay = nextTable
        var playerCaptured = state.playerCaptured
        var opponentCaptured = state.opponentCaptured
        var playerScore = state.playerScore
        var opponentScore = state.opponentScore
        var lastCapture = state.lastCapture

        if (captured.isNotEmpty()) {
            events += "لقطة ${captured.size}"
            lastCapture = side
            if (side == Side.PLAYER) {
                playerCaptured += captured + played
                playerScore += captured.size + 1 + if (sameRankOnTable) 1 else 0
            } else {
                opponentCaptured += captured + played
                opponentScore += captured.size + 1 + if (sameRankOnTable) 1 else 0
            }
            if (tableAfterPlay.isEmpty()) {
                events += "ميسا!"
                if (side == Side.PLAYER) playerScore += 5 else opponentScore += 5
            }
        } else {
            tableAfterPlay = state.table + played
        }

        var updated = if (side == Side.PLAYER) {
            state.copy(
                table = tableAfterPlay,
                playerHand = remainingHand,
                playerCaptured = playerCaptured,
                opponentCaptured = opponentCaptured,
                playerScore = playerScore,
                opponentScore = opponentScore,
                lastCapture = lastCapture
            )
        } else {
            state.copy(
                table = tableAfterPlay,
                opponentHand = remainingHand,
                playerCaptured = playerCaptured,
                opponentCaptured = opponentCaptured,
                playerScore = playerScore,
                opponentScore = opponentScore,
                lastCapture = lastCapture
            )
        }

        updated = advance(updated, events)
        return TurnResult(updated, events)
    }

    fun bestMove(state: GameState): Int {
        require(state.activeHand.isNotEmpty())
        return state.activeHand.indices.maxWithOrNull(
            compareBy<Int> { index ->
                val card = state.activeHand[index]
                val captured = captureRun(state.table, card.rank)
                val handAfter = state.activeHand.filterIndexed { i, _ -> i != index }
                val announcement = handAnnouncement(handAfter)
                val minta = if (state.table.any { it.rank == card.rank }) 2 else 0
                val missa = if (captured.isNotEmpty() && state.table.size == captured.size) 5 else 0
                val tacticalValue = if (state.mode == GameMode.TACTICAL) {
                    (captured.count { it.suit == Suit.OROS } * 2) +
                        (if (handAfter.any { it.rank == card.rank }) 2 else 0)
                } else {
                    0
                }
                captured.size * 4 + minta + missa + announcement.second * 2 +
                    (if (captured.any { it.suit == Suit.OROS }) 1 else 0) + tacticalValue
            }.thenBy { state.activeHand[it].rank }
                .thenBy { state.activeHand[it].suit.ordinal }
        ) ?: 0
    }

    fun playAiTurn(state: GameState): TurnResult {
        require(state.sideToPlay == Side.OPPONENT)
        return play(state, bestMove(state))
    }

    private fun advance(state: GameState, events: List<String>): GameState {
        val nextSide = if (state.sideToPlay == Side.PLAYER) Side.OPPONENT else Side.PLAYER
        var updated = state.copy(
            sideToPlay = nextSide,
            announcement = events.lastOrNull(),
            history = (events.map { "${sideLabel(state.sideToPlay)} · $it" } + state.history).take(40)
        )

        if (updated.playerHand.isEmpty() && updated.opponentHand.isEmpty()) {
            if (updated.deck.isNotEmpty()) {
                val playerCards = updated.deck.take(3)
                val opponentCards = updated.deck.drop(3).take(3)
                val rest = updated.deck.drop(6)
                updated = updated.copy(deck = rest, playerHand = playerCards, opponentHand = opponentCards)
                updated = announceDeal(updated, playerCards, opponentCards, emptyList())
            } else {
                updated = finishRound(updated)
            }
        }
        return updated
    }

    private fun finishRound(state: GameState): GameState {
        var playerScore = state.playerScore
        var opponentScore = state.opponentScore
        var playerCaptured = state.playerCaptured
        var opponentCaptured = state.opponentCaptured
        val messages = mutableListOf<String>()
        if (state.lastCapture != null) {
            if (state.lastCapture == Side.PLAYER) {
                playerCaptured += state.table
                playerScore += state.table.size + 1
                messages += "آخر لقطة +١"
            } else {
                opponentCaptured += state.table
                opponentScore += state.table.size + 1
                messages += "آخر لقطة +١"
            }
        } else if (state.table.isNotEmpty()) {
            if (playerCaptured.size >= opponentCaptured.size) {
                playerCaptured += state.table
                playerScore += state.table.size
            } else {
                opponentCaptured += state.table
                opponentScore += state.table.size
            }
        }
        val winnerReachedTarget = maxOf(playerScore, opponentScore) >= state.targetScore
        val roundEnd = state.copy(
            table = emptyList(),
            playerCaptured = playerCaptured,
            opponentCaptured = opponentCaptured,
            playerScore = playerScore,
            opponentScore = opponentScore,
            announcement = messages.lastOrNull(),
            history = (messages.map { "نهاية الجولة · $it" } + state.history).take(40),
            isFinished = winnerReachedTarget
        )
        if (winnerReachedTarget) return roundEnd

        val nextRound = state.round + 1
        val deck = newDeck(seed = nextRound * 73 + playerScore * 17 + opponentScore * 31)
        val table = deck.take(4)
        val player = deck.drop(4).take(3)
        val opponent = deck.drop(7).take(3)
        val next = roundEnd.copy(
            deck = deck.drop(10),
            table = table,
            playerHand = player,
            opponentHand = opponent,
            round = nextRound,
            sideToPlay = Side.PLAYER,
            lastCapture = null,
            announcement = "جولة $nextRound",
            isFinished = false
        )
        return announceDeal(next, player, opponent, listOf("بداية الجولة $nextRound"))
    }

    private fun announceDeal(
        state: GameState,
        player: List<Card>,
        opponent: List<Card>,
        initialMessages: List<String>
    ): GameState {
        val playerCall = handAnnouncement(player)
        val opponentCall = handAnnouncement(opponent)
        var playerScore = state.playerScore
        var opponentScore = state.opponentScore
        val messages = initialMessages.toMutableList()
        if (playerCall.first != null) {
            playerScore += playerCall.second
            messages += "روندا · ${playerCall.first}"
        }
        if (opponentCall.first != null) {
            opponentScore += opponentCall.second
            messages += "الخصم · ${opponentCall.first}"
        }
        return state.copy(
            playerScore = playerScore,
            opponentScore = opponentScore,
            announcement = messages.lastOrNull() ?: state.announcement,
            history = (messages + state.history).take(40),
            isFinished = maxOf(playerScore, opponentScore) >= state.targetScore
        )
    }

    private fun handAnnouncement(hand: List<Card>): Pair<String?, Int> {
        val highestCount = hand.groupingBy { it.rank }.eachCount().values.maxOrNull() ?: 0
        return when (highestCount) {
            3 -> "ترينغا" to 5
            2 -> "روندا" to 1
            else -> null to 0
        }
    }

    private fun captureRun(table: List<Card>, rank: Int): List<Card> {
        if (table.none { it.rank == rank }) return emptyList()
        val ranksToCapture = mutableSetOf(rank)
        var next = rank + 1
        while (next <= 7 && table.any { it.rank == next }) {
            ranksToCapture += next
            next++
        }
        return table.filter { it.rank in ranksToCapture }
    }

    private fun newDeck(seed: Int): List<Card> =
        Suit.entries.flatMap { suit -> Card.VALID_RANKS.map { Card(it, suit) } }
            .shuffled(Random(seed))

    private fun sideLabel(side: Side) = if (side == Side.PLAYER) "أنت" else "الخصم"
}
