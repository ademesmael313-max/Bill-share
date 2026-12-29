package com.hearth.feature.chores

import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.Household
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberAway

enum class ChoreTab { TODAY, THIS_WEEK, OVERDUE }

data class ChoresUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val household: Household? = null,
    val members: List<Member> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val completions: List<ChoreCompletion> = emptyList(),
    val awayPeriods: List<MemberAway> = emptyList(),
    val isSaving: Boolean = false,
    val notice: String? = null,
)
