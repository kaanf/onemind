package com.onemind.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.onemind.core.designsystem.icons.OneMindIcons
import com.onemind.core.designsystem.theme.OneMindTheme

/**
 * The venue button of [RootTopBar] (*● Main bar ▾*): a white pill, 44 high, `borderStrong`. The status dot
 * is green while the venue is [open], grey when closed, and not drawn while [open] is unknown (`null`: no
 * open status from the API yet, so no invented state, rule 2). Without [onClick] (one venue) it has no
 * click; [showChevron] draws the chevron anyway. [contentDescription] is what a screen reader says.
 */
@Composable
fun VenueButton(
    name: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    open: Boolean? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null,
) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.tileGap),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .heightIn(min = spacing.minTouchTarget)
                .clip(CircleShape)
                .background(colors.surface, CircleShape)
                .border(spacing.borderWidth, colors.borderStrong, CircleShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .semantics(mergeDescendants = true) {
                    this.contentDescription = contentDescription
                    if (onClick != null) role = Role.Button
                }.padding(horizontal = spacing.pillPadding),
    ) {
        open?.let { VenueStatusDot(it, spacing.statusDot) }
        Text(
            text = name,
            style = OneMindTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showChevron) {
            Icon(
                imageVector = OneMindIcons.ChevronDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(spacing.chevronSize),
            )
        }
    }
}

/**
 * The account button: the user's initials (*KF*, 14/600) in a dark 44 circle, or a person glyph when the
 * user has no name. Without [onClick] (no account
 * screen yet) it is a label, not a button.
 */
@Composable
fun AccountButton(
    initials: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(OneMindTheme.spacing.minTouchTarget)
                .clip(CircleShape)
                .background(OneMindTheme.colors.textPrimary, CircleShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    if (onClick != null) role = Role.Button
                },
    ) {
        if (initials != null) {
            Text(
                text = initials,
                style = OneMindTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = OneMindTheme.colors.onAccent,
                maxLines = 1,
            )
        } else {
            // No name given (`GET /me` displayName null): a person glyph, never invented initials.
            Icon(
                imageVector = OneMindIcons.Account,
                contentDescription = null,
                tint = OneMindTheme.colors.onAccent,
                modifier = Modifier.size(OneMindTheme.spacing.iconBoxIconSize),
            )
        }
    }
}
