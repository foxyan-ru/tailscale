package app.tailride.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.LeaderboardEntry
import app.tailride.data.RemoteState
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.tabular

@Composable
fun LeaderboardPanel(
  state: RemoteState<List<LeaderboardEntry>>,
  userAddress: String?,
  hasGoldenRiderUnlocked: Boolean,
  modifier: Modifier = Modifier,
) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(tokens.surf, shape)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(horizontal = 11.dp, vertical = 5.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("OTHER TRAVELLERS", style = TrailheadType.label, color = tokens.ink2)
      Text("this trail", style = TrailheadType.handNote, color = tokens.ink2)
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(tokens.line))

    when (state) {
      RemoteState.Loading -> LeaderboardMessage("Loading the top 50 rides…")
      RemoteState.Empty -> LeaderboardMessage("No sealed rides are ranked for this course yet.")
      RemoteState.Offline -> LeaderboardMessage("Leaderboard unavailable while offline.")
      RemoteState.RateLimited -> LeaderboardMessage("Leaderboard is busy. Try again shortly.")
      RemoteState.ServerError -> LeaderboardMessage("Leaderboard could not be loaded.")
      is RemoteState.Success -> {
        state.data.take(50).forEach { entry ->
          val isUser =
            !userAddress.isNullOrBlank() && entry.address.equals(userAddress, ignoreCase = true)
          val isGolden = entry.isGoldenRider || (isUser && hasGoldenRiderUnlocked)
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(
                  if (isUser) tokens.surf2 else tokens.surf,
                  RoundedCornerShape(6.dp),
                )
                .padding(horizontal = if (isUser) 5.dp else 0.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "#${entry.rank}",
              style = TrailheadType.leaderboardRank.tabular,
              color = if (entry.rank <= 3) tokens.sun else tokens.clay,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                shortWalletAddress(entry.address),
                style = TrailheadType.leaderboardAddress,
                color = if (isUser) tokens.moss else tokens.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${entry.survivalPct}% survival",
                style = TrailheadType.tokenMeta.tabular,
                color = tokens.ink2,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                "${entry.points} pts",
                style = TrailheadType.leaderboardPoints.tabular,
                color = tokens.ink,
              )
              if (isGolden) {
                Box(
                  modifier =
                    Modifier
                      .background(tokens.sun.copy(alpha = 0.24f), CircleShape)
                      .border(1.dp, tokens.sun, CircleShape)
                      .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                  Text("Golden rider", style = TrailheadType.sealedBadge, color = tokens.ink)
                }
              } else if (isUser) {
                Text("You", style = TrailheadType.sealedBadge, color = tokens.moss)
              }
            }
          }
        }
        if (userAddress != null && state.data.none { it.address.equals(userAddress, ignoreCase = true) }) {
          LeaderboardMessage("Your ride is not in this course's top 50 yet.")
        }
      }
    }
  }
}

@Composable
private fun LeaderboardMessage(text: String) {
  Text(
    text,
    style = TrailheadType.guideRowSub,
    color = TailColors.tokens.ink2,
    modifier = Modifier.padding(vertical = 7.dp),
  )
}

fun shortWalletAddress(address: String): String =
  if (address.length > 12) "${address.take(5)}…${address.takeLast(5)}" else address
