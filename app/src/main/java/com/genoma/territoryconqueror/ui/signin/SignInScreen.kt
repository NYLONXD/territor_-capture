package com.genoma.territoryconqueror.ui.signin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.ui.components.LocalClickSound
import com.genoma.territoryconqueror.ui.components.LiveBackdrop
import com.genoma.territoryconqueror.ui.components.LogoMark
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.Wordmark
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * "Continue with Google", offered on first launch (and from Home later). Same layout as Home:
 * the brand on the left, the choice on the right. Solo play never needs an account, so there is
 * always a way past this page.
 */
@Composable
fun SignInScreen(viewModel: SignInViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    // Signed in (here or already): nothing left to do on this page.
    LaunchedEffect(account) {
        if (account != null) onFinished()
    }

    fun playOffline() {
        viewModel.dismissPrompt()
        onFinished()
    }
    BackHandler(onBack = ::playOffline)

    Box(Modifier.fillMaxSize()) {
        LiveBackdrop(Modifier.fillMaxSize())
        val calm = TcColors.Background // keeps the text readable over the game
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to calm.copy(alpha = 0.9f), 0.35f to calm.copy(alpha = 0.6f), 0.55f to calm.copy(alpha = 0.1f))))
        Row(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 48.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            Column(Modifier.weight(1f)) {
                LogoMark(size = 84.dp)
                Spacer(Modifier.height(26.dp))
                Wordmark()
                Spacer(Modifier.height(12.dp))
                Text(
                    "Draw a trail. Close the loop. Own the page.",
                    style = TcType.Body,
                    color = TcColors.TextSecondary,
                )
            }

            Panel(
                Modifier
                    .weight(1f)
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                SectionLabel("Account")
                Spacer(Modifier.height(8.dp))
                Text("Sign in to play with friends", style = TcType.Title, color = TcColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Use your Google account for online rooms, so friends know it's you. " +
                        "Solo games work without signing in.",
                    style = TcType.Body,
                    color = TcColors.TextSecondary,
                )
                Spacer(Modifier.height(24.dp))
                GoogleSignInButton(
                    onClick = { activity?.let(viewModel::signIn) },
                    modifier = Modifier.fillMaxWidth(),
                    busy = state.busy,
                    enabled = viewModel.isAvailable,
                )
                state.error?.let { error ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        error,
                        style = TcType.Small,
                        color = TcColors.Warning,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (!viewModel.isAvailable) {
                    Spacer(Modifier.height(12.dp))
                    Text("Sign-in isn't set up in this version of the app.", style = TcType.Small, color = TcColors.TextMuted)
                }
                Spacer(Modifier.height(12.dp))
                SecondaryButton("Play offline", ::playOffline, Modifier.fillMaxWidth())
                Spacer(Modifier.height(18.dp))
                Text(
                    "We use only your Google name and email, to show who you are in game rooms.",
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                )
            }
        }
    }
}

/**
 * Google's "Continue with Google" button, in the two styles Google's sign-in branding guidelines
 * allow: dark (#131314 fill, #8E918F outline, #E3E3E3 text) on dark themes and light (#FFFFFF
 * fill, #747775 outline, #1F1F1F text) on light ones, with the standard G mark and Roboto Medium.
 * Rounded to match the game's other buttons, which the guidelines allow.
 */
@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    enabled: Boolean = true,
    text: String = "Continue with Google",
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "googleButtonPress")
    val click = LocalClickSound.current
    val shape = RoundedCornerShape(16.dp)
    val light = LocalGameTheme.current.isLight
    val fill = if (light) GoogleLightFill else GoogleFill
    val outline = if (light) GoogleLightOutline else GoogleOutline
    val textColor = if (light) GoogleLightText else GoogleText
    // A focus outline that stands out from the page: dark ink on light themes.
    val focusColor = if (light) TcColors.TextPrimary else TcColors.Human
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(fill)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) focusColor else outline,
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled && !busy) {
                click()
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = textColor, strokeWidth = 2.dp)
        } else {
            Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(if (busy) "Signing in…" else text, style = GoogleLabel, color = textColor)
    }
}

private val GoogleFill = Color(0xFF131314)
private val GoogleOutline = Color(0xFF8E918F)
private val GoogleText = Color(0xFFE3E3E3)
private val GoogleLightFill = Color(0xFFFFFFFF)
private val GoogleLightOutline = Color(0xFF747775)
private val GoogleLightText = Color(0xFF1F1F1F)

/** The platform font is Roboto on Android, as the branding guidelines ask. */
private val GoogleLabel = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.25.sp)
