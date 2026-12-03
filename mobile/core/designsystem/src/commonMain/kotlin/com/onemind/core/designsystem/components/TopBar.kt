package com.onemind.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onemind.core.designsystem.icons.OneMindIcons
import com.onemind.core.designsystem.theme.OneMindTheme

/*
 * The app's one top bar, in three variants (canvas: TopBar component, App shell architecture):
 * - [RootTopBar]: the tab screens. Venue switcher, at most one action, account; large title below.
 * - [DetailTopBar]: pushed screens. Back, title, and a read-only "venue · subtitle" line.
 * - [ModalTopBar]: create and edit forms. Cancel, title, Save; no tab bar under a modal.
 * Screens never build their own header, back link or title block. The venue and the account are app
 * state, provided once by the app shell through [LocalTopBarShell], never passed by a screen.
 */

/** What every bar shows about the app rather than the screen: the selected venue and the account. */
@Immutable
data class TopBarShell(
    /** `null` while [venueLoading] (a pill-sized skeleton) or when the user has no venue (nothing). */
    val venue: TopBarVenue? = null,
    val venueLoading: Boolean = true,
    /** `null`: no account button (previews, tests). */
    val account: TopBarAccount? = null,
)

/** The selected scope: a venue's name or *All venues*. */
@Immutable
data class TopBarVenue(
    val name: String,
    /** What a screen reader says for the switcher (*Venue: Main bar*). */
    val switchDescription: String,
    /** `null`: the status isn't known, no dot. */
    val open: Boolean? = null,
    /** `null`: nothing to switch to (one venue). */
    val onSwitch: (() -> Unit)? = null,
)

@Immutable
data class TopBarAccount(
    /** `null`: the user has no name, a person glyph (no invented initials, rule 2). */
    val initials: String?,
    val contentDescription: String,
    /** `null` until the account screen exists. */
    val onClick: (() -> Unit)? = null,
)

/** Provided by the app shell around the tabs; the default shows the venue as loading and no account. */
val LocalTopBarShell = compositionLocalOf { TopBarShell() }

/**
 * The one action a bar may carry. [Kind.Text]: a bordered button with an optional icon (*📅 2 to 8 Nov*,
 * *Upload*). [Kind.Icon]: a 44 icon button in the accent colour, [label] becomes its content description.
 * A second action goes into the screen's content, not the bar.
 */
@Immutable
data class TopBarAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val kind: Kind = Kind.Text,
    val enabled: Boolean = true,
    /** What a screen reader says instead of [label] (*Choose a date*). */
    val contentDescription: String? = null,
) {
    enum class Kind { Text, Icon }
}

/**
 * Top bar of a tab screen (Today, Sales, Staff, Stock): venue switcher, the [action], the account button;
 * the title (28 Inter Tight) and an optional [subtitle] (13) below. [subtitleLoading] and [actionLoading]
 * shimmer in their places while their values load, so nothing moves when they arrive.
 */
@Composable
fun RootTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleLoading: Boolean = false,
    action: TopBarAction? = null,
    actionLoading: Boolean = false,
) {
    val shell = LocalTopBarShell.current
    val spacing = OneMindTheme.spacing
    val colors = OneMindTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(ROOT_TITLE_GAP),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = spacing.screenHorizontal, end = spacing.screenHorizontal, top = spacing.rowGap, bottom = spacing.listGap),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.tileGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val venue = shell.venue
            if (venue != null) {
                VenueButton(
                    name = venue.name,
                    contentDescription = venue.switchDescription,
                    open = venue.open,
                    onClick = venue.onSwitch,
                    // Weighted so a long name ellipsizes instead of pushing the account button out.
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else if (shell.venueLoading) {
                OneMindSkeleton(modifier = Modifier.size(VENUE_SKELETON_WIDTH, spacing.minTouchTarget), shape = CircleShape)
            }
            Spacer(Modifier.weight(1f))
            if (actionLoading) {
                OneMindSkeleton(
                    modifier = Modifier.size(ACTION_SKELETON_WIDTH, ACTION_HEIGHT),
                    shape = RoundedCornerShape(OneMindTheme.radius.chip),
                )
            } else {
                action?.let { TopBarActionButton(it) }
            }
            shell.account?.let { AccountButton(initials = it.initials, contentDescription = it.contentDescription, onClick = it.onClick) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.hairlineGap)) {
            Text(
                text = title,
                style = OneMindTheme.typography.title,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitleLoading) {
                OneMindSkeletonText(OneMindTheme.typography.bodySmall, width = ROOT_SUBTITLE_SKELETON)
            } else if (subtitle != null) {
                Text(text = subtitle, style = OneMindTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}

/**
 * Top bar of a pushed screen: 60 high, 44 × 44 back button, title 17/600 and the read-only line
 * *● Main bar · 2 to 8 Nov* (12): the venue can't change here. [backContentDescription] names the
 * destination (*Back to Sales*). [subtitleLoading] shimmers the subtitle while its value loads.
 */
@Composable
fun DetailTopBar(
    title: String,
    onBack: () -> Unit,
    backContentDescription: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleLoading: Boolean = false,
    action: TopBarAction? = null,
) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    val type = OneMindTheme.typography
    val venue = LocalTopBarShell.current.venue
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.listGap),
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = DETAIL_BAR_HEIGHT)
                .padding(start = spacing.tileGap, end = spacing.rowGap, top = spacing.listGap, bottom = spacing.listGap),
    ) {
        // A 44 circle with a ripple that fills it (an IconButton's state layer is 40).
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(spacing.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = backContentDescription },
        ) {
            Icon(OneMindIcons.Back, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(BACK_ICON_SIZE))
        }
        Column(verticalArrangement = Arrangement.spacedBy(DETAIL_LINE_GAP), modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = type.headline,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DETAIL_LINE_DOT_GAP)) {
                venue?.let {
                    it.open?.let { open -> VenueStatusDot(open, DETAIL_DOT_SIZE) }
                    Text(
                        text = it.name,
                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
                if (subtitleLoading) {
                    OneMindSkeletonText(type.caption, width = DETAIL_SUBTITLE_SKELETON)
                } else if (subtitle != null) {
                    Text(
                        text = if (venue != null) "$SEPARATOR$subtitle" else subtitle,
                        style = type.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        action?.let { TopBarActionButton(it) }
    }
}

/**
 * Top bar of a create or edit form: *Cancel*, the title (16/600) centred, *Save* (700), on a white strip
 * with a bottom border. [saveEnabled] stays `false` until the form is valid. No tab bar under it.
 */
@Composable
fun ModalTopBar(
    title: String,
    cancelLabel: String,
    onCancel: () -> Unit,
    saveLabel: String,
    onSave: () -> Unit,
    saveEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    val type = OneMindTheme.typography
    Column(modifier = modifier.fillMaxWidth().background(colors.surface)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.sectionGap, vertical = spacing.tileGap),
        ) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f)) {
                ModalTextButton(cancelLabel, type.body.copy(fontWeight = FontWeight.Medium), enabled = true, onCancel)
            }
            Text(
                text = title,
                style = type.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.weight(1f)) {
                ModalTextButton(saveLabel, type.body.copy(fontWeight = FontWeight.Bold), enabled = saveEnabled, onSave)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(spacing.borderWidth).background(colors.border))
    }
}

@Composable
private fun ModalTextButton(
    text: String,
    style: TextStyle,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .heightIn(min = spacing.minTouchTarget)
                .clip(RoundedCornerShape(OneMindTheme.radius.tag))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = spacing.listGap),
    ) {
        Text(text = text, style = style, color = if (enabled) colors.accent else colors.textSecondary, maxLines = 1)
    }
}

@Composable
private fun TopBarActionButton(action: TopBarAction) {
    val colors = OneMindTheme.colors
    val spacing = OneMindTheme.spacing
    val description = action.contentDescription ?: action.label
    when (action.kind) {
        TopBarAction.Kind.Text -> {
            val shape = RoundedCornerShape(OneMindTheme.radius.chip)
            Row(
                horizontalArrangement = Arrangement.spacedBy(TEXT_ACTION_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .heightIn(min = ACTION_HEIGHT)
                        .clip(shape)
                        .background(colors.surface, shape)
                        .border(spacing.borderWidth, colors.borderStrong, shape)
                        .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .semantics(mergeDescendants = true) { contentDescription = description }
                        .padding(horizontal = spacing.rowGap),
            ) {
                action.icon?.let {
                    Icon(it, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(ACTION_ICON_SIZE))
                }
                Text(
                    text = action.label,
                    style = OneMindTheme.typography.label.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
        }

        TopBarAction.Kind.Icon -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(spacing.minTouchTarget)
                        .clip(RoundedCornerShape(OneMindTheme.radius.control))
                        .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                        .semantics { contentDescription = description },
            ) {
                action.icon?.let { Icon(it, contentDescription = null, tint = colors.accent, modifier = Modifier.size(ACTION_ICON_SIZE)) }
            }
        }
    }
}

/** Green while the venue is open, grey when closed. */
@Composable
internal fun VenueStatusDot(
    open: Boolean,
    size: Dp,
) {
    val colors = OneMindTheme.colors
    Box(modifier = Modifier.size(size).background(if (open) colors.positive else colors.iconMuted, CircleShape))
}

private const val SEPARATOR = "· "

/** Venue row to title block in the root bar. */
private val ROOT_TITLE_GAP = 10.dp

/** A text action is 40 high (canvas), lower than the 44 pills beside it. */
private val ACTION_HEIGHT = 40.dp
private val ACTION_ICON_SIZE = 16.dp
private val TEXT_ACTION_ICON_GAP = 6.dp
private val BACK_ICON_SIZE = 22.dp
private val DETAIL_BAR_HEIGHT = 60.dp
private val DETAIL_LINE_GAP = 1.dp
private val DETAIL_LINE_DOT_GAP = 6.dp
private val DETAIL_DOT_SIZE = 6.dp

/** About a venue name's width (*Main bar*). */
private val VENUE_SKELETON_WIDTH = 128.dp

/** About a date range's width (*2 to 8 Nov*) with its icon. */
private val ACTION_SKELETON_WIDTH = 112.dp

/** About a date line's width (*Friday, 6 November · 21:40*). */
private val ROOT_SUBTITLE_SKELETON = 180.dp

/** About a date range's width (*2 to 8 Nov*). */
private val DETAIL_SUBTITLE_SKELETON = 72.dp
