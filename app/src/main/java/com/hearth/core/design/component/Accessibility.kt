package com.hearth.core.design.component

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Enforces the platform's recommended minimum touch-target size. */
fun Modifier.minimumTouchTarget(): Modifier = this.sizeIn(minWidth = 48.dp, minHeight = 48.dp)

/** Applies a touch target and an explicit action role to a custom clickable. */
fun Modifier.accessibleAction(label: String? = null): Modifier = this
    .minimumTouchTarget()
    .semantics {
        role = Role.Button
        if (label != null) contentDescription = label
    }
