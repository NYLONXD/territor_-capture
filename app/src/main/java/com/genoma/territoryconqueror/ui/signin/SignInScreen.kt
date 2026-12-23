package com.genoma.territoryconqueror.ui.signin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.LiveBackdrop
import com.genoma.territoryconqueror.ui.components.LivingCharacterImage
import com.genoma.territoryconqueror.ui.components.LocalClickSound
import com.genoma.territoryconqueror.ui.components.LogoMark
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.Wordmark
import com.genoma.territoryconqueror.ui.home.HomeHill
import com.genoma.territoryconqueror.ui.home.hillDrop
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * The first launch: a crew of characters on the same hill as Home, and on it the choice between
 * "Continue with Google" and playing as a guest. Playing never needs an account.
 */
@Composable
fun SignInScreen(viewModel: SignInViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val you = LocalGameTheme.current.players[0]

    // Signed in (here or already): nothing left to do on this page.
    LaunchedEffect(account) {
        if (account != null) onFinished()
    }

    fun playAsGuest() {
        viewModel.dismissPrompt()
        onFinished()
    }
    BackHandler(onBack = ::playAsGuest)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomy = maxHeight >= 380.dp // phones in landscape are 320 to 430 dp high
        val rise = min(52.dp, maxHeight * 0.13f)
        val hillHeight = min(190.dp, maxHeight * 0.4f)

        LiveBackdrop(Modifier.fillMaxSize())
        val calm = TcColors.Background // keeps the title readable over the game
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to calm.copy(alpha = 0.92f), 0.35f to calm.copy(alpha = 0.6f), 0.7f to calm.copy(alpha = 0.2f))))

        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.displayCutoutPadding().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                LogoMark(size = 56.dp)
                Spacer(Modifier.width(16.dp))
                Wordmark(scale = 0.8f)
            }
            if (roomy) {
                Spacer(Modifier.height(6.dp))
                Text("Draw a trail. Close the loop. Own the page.", style = TcType.Body, color = TcColors.TextSecondary)
            }

            Crew(rise, Modifier.weight(1f).fillMaxWidth().zIndex(1f)) // in front of the hill

            HomeHill(rise, Modifier.fillMaxWidth().heightIn(min = hillHeight)) {
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .displayCutoutPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        GoogleSignInButton(onClick = { activity?.let(viewModel::signIn) }, busy = state.busy, modifier = Modifier.width(290.dp))
                        RaisedButton("Play as guest", Glyph.PLAY, ::playAsGuest, Color(you.base), Color(you.dark), Modifier.width(220.dp), height = 60.dp)
                    }
                    val error = state.error
                    if (error != null) {
                        Text(
                            error,
                            style = TcType.Small,
                            color = TcColors.Warning,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TcColors.SurfaceRaised)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    } else {
                        Text(
                            "Google keeps your progress safe on any phone. We only use your name and email.",
                            style = TcType.Small,
                            color = TcColors.contentOn(Color(you.land)),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** One of the characters on the hill: how far from the middle and how large, both as a share of the one in the middle. */
private class CrewMember(val character: String, val playerId: Int, val x: Float, val scale: Float)

private val CREW = listOf( // from the back to the front
    CrewMember("penguin", playerId = 3, x = -1.65f, scale = 0.56f),
    CrewMember("robot", playerId = 1, x = 1.65f, scale = 0.56f),
    CrewMember("cat", playerId = 1, x = -0.92f, scale = 0.74f),
    CrewMember("frog", playerId = 2, x = 0.92f, scale = 0.74f),
    CrewMember("dot", playerId = 0, x = 0f, scale = 1f),
)

/** The characters pop up one after the other, each standing on the hill that starts right below. */
@Composable
private fun Crew(rise: Dp, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clearAndSetSemantics { }, contentAlignment = Alignment.BottomCenter) {
        val largest = min(136.dp, maxHeight) // takes the room the title and the buttons leave
        CREW.forEachIndexed { i, member ->
            val size = largest * member.scale
            val x = largest * member.x
            val ground = rise * hillDrop(0.5f + x / maxWidth)
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(150L + 90L * i)
                pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            LivingCharacterImage(
                member.character,
                Modifier
                    .offset(x, ground + size * 0.1f) // the picture leaves a little air below the feet
                    .size(size)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    },
                playerId = member.playerId,
                phase = i * 0.23f,
            )
        }
    }
}

/**
 * Google's "Continue with Google" button, in the two styles Google's sign-in branding guidelines
 * allow: dark (#131314 fill, #8E918F outline, #E3E3E3 text) on dark themes and light (#FFFFFF
 * fill, #747775 outline, #1F1F1F text) on light ones, with the standard G mark and Roboto Medium.
 */
@Composable
private fun GoogleSignInButton(onClick: () -> Unit, busy: Boolean, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "googleButtonPress")
    val click = LocalClickSound.current
    val shape = RoundedCornerShape(50)
    val light = LocalGameTheme.current.isLight
    val fill = if (light) GoogleLightFill else GoogleFill
    val outline = if (light) GoogleLightOutline else GoogleOutline
    val textColor = if (light) GoogleLightText else GoogleText
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fill)
            .border(if (focused) 3.dp else 1.dp, if (focused) TcColors.TextPrimary else outline, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = !busy) {
                click()
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // While busy, the app-wide loading badge shows the wait (see BusyOverlay).
        Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(if (busy) "Signing in…" else "Continue with Google", style = GoogleLabel, color = textColor)
    }
}

private val GoogleFill = Color(0xFF131314)
private val GoogleOutline = Color(0xFF8E918F)
private val GoogleText = Color(0xFFE3E3E3)
private val GoogleLightFill = Color(0xFFFFFFFF)
private val GoogleLightOutline = Color(0xFF747775)
private val GoogleLightText = Color(0xFF1F1F1F)

/** The platform font is Roboto on Android, as the branding guidelines ask. */
private val GoogleLabel = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 0.25.sp)
