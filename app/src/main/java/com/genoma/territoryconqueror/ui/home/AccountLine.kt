package com.genoma.territoryconqueror.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.ui.components.LocalClickSound
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * Who is signed in, in the profile's "Manage account" card: an initial, the name and email, and
 * "Sign out". Signed out, a small "Sign in with Google" pill instead.
 */
@Composable
fun AccountLine(account: Account?, onSignIn: () -> Unit, onSignOut: () -> Unit, modifier: Modifier = Modifier) {
    val click = LocalClickSound.current
    if (account == null) {
        val shape = RoundedCornerShape(50)
        Row(
            modifier
                .heightIn(min = 44.dp)
                .clip(shape)
                .border(1.dp, TcColors.StrokeStrong, shape)
                .clickable(role = Role.Button) { click(); onSignIn() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Sign in with Google", style = TcType.BodyStrong, color = TcColors.TextPrimary)
        }
        return
    }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f, fill = false)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Signed in as ${account.name}" + (account.email?.let { ", $it" } ?: "")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(TcColors.Human.copy(alpha = 0.16f))
                    .border(1.dp, TcColors.Human.copy(alpha = 0.5f), CircleShape)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Text(account.name.take(1).uppercase(), style = TcType.BodyStrong, color = TcColors.playerInk(0))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.clearAndSetSemantics { }) {
                Text(account.name, style = TcType.BodyStrong, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                account.email?.let {
                    Text(it, style = TcType.Small, color = TcColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { click(); onSignOut() }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Sign out", style = TcType.BodyStrong, color = TcColors.TextSecondary)
        }
    }
}
