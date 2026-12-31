package com.listen.lab.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.AppShapes
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.interfaceSettings
import com.listen.lab.ui.theme.tabular
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Ways to back the project: a star on GitHub, or money over UPI. */
object Support {
    const val REPO = "https://github.com/hrittikghosh304-crypto/Listen-Lab"
    val TELEGRAM: String get() = com.listen.lab.data.config.RemoteConfig.current.extra["telegram"] ?: "https://t.me/"
    const val UPI_ID = "hrittikghosh304-2@oksbi"
    private const val PAYEE = "Listen Lab"
    private const val NOTE = "Support Listen Lab"
    /** Suggested amounts, in rupees. */
    val AMOUNTS = listOf(10, 50, 100, 200)

    /**
     * A UPI payment link for [rupees], which any UPI app opens with the
     * payee and amount filled in. Built by hand: UPI apps want the "@" in
     * the address as it is, not percent-encoded.
     */
    fun upiLink(rupees: Double): String =
        "upi://pay?pa=$UPI_ID&pn=$PAYEE&am=${String.format(Locale.ROOT, "%.2f", rupees)}&cu=INR&tn=${NOTE.replace(" ", "%20")}"

    /** Asks which UPI app to pay with, the amount already in. */
    fun pay(context: Context, rupees: Double) {
        val view = Intent(Intent.ACTION_VIEW, upiLink(rupees).toUri())
        try {
            context.startActivity(Intent.createChooser(view, "Send with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: android.content.ActivityNotFoundException) {
            com.listen.lab.data.Pills.error(com.listen.lab.i18n.Tr.f("No UPI app on this phone. You can send it to {0} from another one.", UPI_ID), context)
        }
    }

    val DISCORD: String get() = com.listen.lab.data.config.RemoteConfig.current.discord

    /**
     * The two monthly invitations: a GitHub star after five days of use, and the
     * Discord after ten. Each comes at most once every 30 days, and never within
     * two weeks of the other, so they take turns rather than arriving together.
     */
    enum class Invite(internal val daysBefore: Int, internal val askedKey: String, internal val doneKey: String) {
        STAR(5, "askedAt", "done"),
        DISCORD(10, "discordAskedAt", "discordDone"),
    }
    private val MIN_GAP_MS = TimeUnit.DAYS.toMillis(30)
    private val APART_MS = TimeUnit.DAYS.toMillis(14)
    private fun prefs(context: Context) = context.getSharedPreferences("support", Context.MODE_PRIVATE)

    fun usedToday(context: Context, now: Long = System.currentTimeMillis()) {
        val p = prefs(context)
        val day = TimeUnit.MILLISECONDS.toDays(now)
        if (p.getLong("lastDay", -1) == day) return
        p.edit { putLong("lastDay", day); putInt("days", p.getInt("days", 0) + 1) }
    }

    /** The invitation that's due now, if any; the star first when both are. */
    fun due(context: Context, now: Long = System.currentTimeMillis()): Invite? {
        if (!com.listen.lab.data.config.RemoteConfig.current.communityPrompts) return null
        val p = prefs(context)
        val other = Invite.entries.maxOf { p.getLong(it.askedKey, 0) }
        return Invite.entries.firstOrNull { invite ->
            val asked = p.getLong(invite.askedKey, 0)
            shouldAsk(p.getBoolean(invite.doneKey, false), p.getInt("days", 0), asked, now, invite.daysBefore) &&
                (other == asked || now - other >= APART_MS)
        }
    }

    internal fun shouldAsk(done: Boolean, days: Int, askedAt: Long, now: Long, daysBefore: Int = Invite.STAR.daysBefore): Boolean =
        !done && days >= daysBefore && now - askedAt >= MIN_GAP_MS

    /** Record an impression too, so closing the app cannot trigger another prompt. */
    fun answered(context: Context, invite: Invite, never: Boolean, now: Long = System.currentTimeMillis()) = prefs(context).edit {
        putLong(invite.askedKey, now)
        if (never) putBoolean(invite.doneKey, true)
    }

}

/**
 * Apple-design Support sheet: balanced equal-width amount pills, recessed custom
 * amount field, copyable UPI badge, and instant spring/haptic feedback.
 */
@Composable
fun SupportDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    var text by remember { mutableStateOf("50") }
    var copied by remember { mutableStateOf(false) }
    val rupees = text.toDoubleOrNull()?.takeIf { it >= 1 && it <= 100_000 }
    val valid = rupees != null

    val cardBg = if (dark) colors.surfaceContainerLow else Color.White.copy(alpha = 0.78f)
    val rimBrush = remember(dark, valid, colors.primary, colors.outlineVariant) {
        Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.94f),
                colors.outlineVariant.copy(alpha = if (dark) 0.45f else 0.55f),
            ),
        )
    }

    val sendLabel = rupees?.let {
        com.listen.lab.i18n.Tr.f(
            "Send ₹{0}",
            if (it % 1.0 == 0.0) it.toLong().toString() else String.format(Locale.ROOT, "%.2f", it),
        )
    } ?: com.listen.lab.i18n.Tr.t("Send")

    FloatingCard(
        onDismiss = onDismiss,
        title = "Support Listen Lab",
        icon = ImageVector.vectorResource(AppIcons.Favorite),
        subtitle = "No ads · Open source",
        contentPadding = PaddingValues(horizontal = 16.dp),
        actions = {
            SheetButton("Maybe later", onClick = onDismiss, modifier = Modifier.weight(1f), closes = true)
            SheetButton(
                sendLabel,
                onClick = {
                    rupees?.let {
                        haptics.pattern(Haptics.Pattern.DONE)
                        Support.pay(context, it)
                    }
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
                tone = SheetTone.Primary,
                enabled = valid,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "Listen Lab has no ads and nothing to sell. If it brings music to your day, a small thank-you directly supports development.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )

            // Equal-width amount pills + recessed custom input inside one unified surface.
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(BorderStroke(0.85.dp, rimBrush), RoundedCornerShape(20.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Support.AMOUNTS.forEach { amount ->
                        val active = text == amount.toString()
                        SupportAmountPill(
                            label = "₹$amount",
                            selected = active,
                            reduced = reduced,
                            onClick = {
                                haptics.tick()
                                text = amount.toString()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Recessed custom amount field (no boxy Material outline overlap).
                val inputShape = RoundedCornerShape(14.dp)
                val inputBorder by animateColorAsState(
                    targetValue = if (valid) colors.primary.copy(alpha = 0.45f) else colors.error.copy(alpha = 0.6f),
                    animationSpec = if (reduced) snap() else tween(180),
                    label = "supportInputBorder",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(inputShape)
                        .background(if (dark) colors.surfaceContainerHighest.copy(alpha = 0.6f) else colors.surfaceContainerLow)
                        .border(1.dp, inputBorder, inputShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Custom amount",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "₹",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    Box(Modifier.width(96.dp), contentAlignment = Alignment.CenterEnd) {
                        BasicTextField(
                            value = text,
                            onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' }.take(8) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.tabular.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Copyable UPI recipient badge pill.
            val upiInteraction = remember { MutableInteractionSource() }
            val upiPressed by upiInteraction.collectIsPressedAsState()
            val upiScale by animateFloatAsState(
                targetValue = if (upiPressed && !reduced) 0.975f else 1f,
                animationSpec = if (reduced) snap() else spring(dampingRatio = 0.8f, stiffness = 560f),
                label = "upiCopyScale",
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = upiScale
                        scaleY = upiScale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dark) colors.surfaceContainer else colors.surfaceContainerLowest)
                    .border(BorderStroke(0.8.dp, rimBrush), RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = upiInteraction,
                        indication = FocusRing(RoundedCornerShape(16.dp)),
                        onClickLabel = "Copy UPI ID",
                        onClick = {
                            haptics.tick()
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("UPI ID", Support.UPI_ID))
                            copied = true
                            com.listen.lab.data.Pills.done("Copied ${Support.UPI_ID}", context)
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    ImageVector.vectorResource(if (copied) AppIcons.CheckCircle else AppIcons.CheckCircleOutline),
                    null,
                    Modifier.size(18.dp),
                    tint = colors.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "UPI ID",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        Support.UPI_ID,
                        style = MaterialTheme.typography.bodyMedium.tabular.copy(letterSpacing = (-0.1).sp),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimatedContent(
                    targetState = copied,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "upiCopiedBadge",
                ) { isCopied ->
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(colors.primaryContainer.copy(alpha = if (dark) 0.55f else 0.75f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            ImageVector.vectorResource(if (isCopied) AppIcons.Check else AppIcons.ContentCopy),
                            null,
                            Modifier.size(13.dp),
                            tint = colors.onPrimaryContainer,
                        )
                        Text(
                            if (isCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }

            // Outside India, or without a UPI app: the donation page the dashboard set, if any.
            com.listen.lab.data.config.RemoteConfig.state.collectAsState().value
            com.listen.lab.data.config.RemoteConfig.current.donate?.let { page ->
                androidx.compose.material3.TextButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, page.toUri())) }; onDismiss() },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Give another way") }
            }
        }
    }
}

@Composable
private fun SupportAmountPill(
    label: String,
    selected: Boolean,
    reduced: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.94f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.8f, stiffness = 560f),
        label = "supportPillScale",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primary else if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLowest,
        animationSpec = if (reduced) snap() else tween(180),
        label = "supportPillBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outlineVariant.copy(alpha = if (dark) 0.48f else 0.72f),
        animationSpec = if (reduced) snap() else tween(180),
        label = "supportPillBorder",
    )
    val ink = if (selected) colors.onPrimary else colors.onSurface

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(bg)
            .border(0.85.dp, border, CircleShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(
                interactionSource = interaction,
                indication = FocusRing(CircleShape),
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.tabular,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
        )
    }
}

/** A dismissible monthly invitation: [Support.Invite.STAR] or [Support.Invite.DISCORD]. */
@Composable
fun InviteCard(invite: Support.Invite, onDismiss: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(invite) { Support.answered(context, invite, never = false) }
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
        onDismiss()
    }
    val discord = invite == Support.Invite.DISCORD
    FloatingDialog(
        onDismissRequest = onDismiss,
        icon = { if (discord) Icon(com.listen.lab.ui.settings.discordLogo, null) else Icon(ImageVector.vectorResource(AppIcons.Star), null) },
        title = { Text(if (discord) "Come say hi on Discord" else "Made for music. Built together.") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (discord) "Talk to other listeners, swap add-ons, report bugs and hear about new features first. It's where Listen Lab gets shaped."
                    else "Listen Lab is free and open source. A star on GitHub helps more listeners find the app, and takes a second."
                )
                androidx.compose.material3.FilledTonalButton(
                    onClick = { open(if (discord) Support.DISCORD else Support.REPO) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (discord) androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = com.listen.lab.ui.settings.DISCORD_BLURPLE, contentColor = androidx.compose.ui.graphics.Color.White,
                    ) else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(),
                ) {
                    Icon(if (discord) com.listen.lab.ui.settings.discordLogo else ImageVector.vectorResource(AppIcons.Star), null, Modifier.size(18.dp))
                    Text(if (discord) "Join the Discord" else "Star on GitHub", Modifier.padding(start = 8.dp))
                }
                androidx.compose.material3.TextButton(onClick = { Support.answered(context, invite, never = true); onDismiss() }) {
                    Text("Don't show again")
                }
            }
        },
        confirmButton = { SheetButton("Maybe later", onClick = onDismiss, closes = true) },
    )
}
