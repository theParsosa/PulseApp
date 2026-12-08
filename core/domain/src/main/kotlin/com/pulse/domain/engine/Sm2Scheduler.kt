package com.pulse.domain.engine

import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

object Sm2Scheduler {
    fun review(
        card: ErrorCard,
        rating: ReviewRating,
        today: LocalDate,
        nowMillis: Long,
    ): ErrorCard {
        val q = when (rating) {
            ReviewRating.AGAIN -> 1
            ReviewRating.HARD -> 3
            ReviewRating.GOOD -> 4
            ReviewRating.EASY -> 5
        }

        val newEase = max(
            1.3,
            card.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)),
        )

        val newReps: Int
        val newInterval: Int
        if (q < 3) {
            newReps = 0
            newInterval = 1
        } else {
            newReps = card.reps + 1
            newInterval = when (newReps) {
                1 -> 1
                2 -> 6
                else -> max(1, (card.intervalDays * newEase).roundToInt())
            }
        }

        return card.copy(
            easeFactor = newEase,
            intervalDays = newInterval,
            reps = newReps,
            dueDate = today.plusDays(newInterval.toLong()).toString(),
            updatedAt = nowMillis,
        )
    }
}
