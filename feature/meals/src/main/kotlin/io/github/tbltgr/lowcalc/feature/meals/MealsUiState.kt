package io.github.tbltgr.lowcalc.feature.meals

/** A meal as its row shows it: totals rounded for display, null when no value is known. */
internal data class MealRow(
    val id: Long,
    val name: String,
    val energy: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
)

internal sealed interface MealList {
    /** The meals have not been read yet. */
    data object Loading : MealList

    data object Unreadable : MealList

    /** [query] is the search that gave [rows], which may be older than what is typed. */
    data class Loaded(
        val query: String,
        val rows: List<MealRow>,
    ) : MealList
}

/** The meal whose archiving can be undone. */
internal data class ArchivedMeal(
    val id: Long,
    val name: String,
)

internal data class MealsUiState(
    val query: String = "",
    val list: MealList = MealList.Loading,
    val archived: ArchivedMeal? = null,
    /** Failed writes since the last one that succeeded. */
    val failures: Int = 0,
)
