package app.tailride.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.LeaderboardEntry
import app.tailride.data.RemoteState
import app.tailride.ui.theme.TailColors.success
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.tabular

@Composable
fun LeaderboardPanel(
  state: RemoteState<List<LeaderboardEntry>>,
  userAddress: String?,
  hasGoldenRiderUnlocked: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "Course leaderboard",
      style = MaterialTheme.typography.titleLarge,
      color = TailColors.textPrimary,
    )
    when (state) {
      RemoteState.Loading -> Text("Loading the top 50 rides…", color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
      RemoteState.Empty -> Text("No sealed rides are ranked for this course yet.", color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
      RemoteState.Offline -> Text("Leaderboard unavailable while offline.", color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
      RemoteState.RateLimited -> Text("Leaderboard is busy. Try again shortly.", color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
      RemoteState.ServerError -> Text("Leaderboard could not be loaded.", color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
      is RemoteState.Success -> {
        state.data.take(50).forEach { entry ->
          val isUser = !userAddress.isNullOrBlank() && entry.address.equals(userAddress, ignoreCase = true)
          val isGolden = entry.isGoldenRider || (isUser && hasGoldenRiderUnlocked)
          Surface(
            shape = RoundedCornerShape(13.dp),
            color = if (isUser) TailColors.success.copy(alpha = 0.14f) else TailColors.surface,
            border = BorderStroke(1.dp, if (isUser) TailColors.success.copy(alpha = 0.60f) else TailColors.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "#${entry.rank}",
                style = MaterialTheme.typography.labelLarge.tabular,
                color = if (entry.rank <= 3) Lambo else TailColors.textSecondary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = shortWalletAddress(entry.address),
                  style = MaterialTheme.typography.labelLarge,
                  color = if (isUser) TailColors.success else TailColors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${entry.survivalPct}% survival",
                  style = MaterialTheme.typography.bodySmall.tabular,
                  color = TailColors.textSecondary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${entry.points} pts",
                  style = MaterialTheme.typography.labelLarge.tabular,
                  color = TailColors.textPrimary,
                )
                if (isGolden) {
                  Surface(
                    shape = CircleShape,
                    color = Lambo.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Lambo),
                  ) {
                    Text(
                      text = "Golden rider",
                      style = MaterialTheme.typography.labelSmall,
                      color = Lambo,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                } else if (isUser) {
                  Text("You", style = MaterialTheme.typography.labelSmall, color = TailColors.success)
                }
              }
            }
          }
        }
        if (userAddress != null && state.data.none { it.address.equals(userAddress, ignoreCase = true) }) {
          Text(
            text = "Your ride is not in this course’s top 50 yet.",
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
          )
        }
      }
    }
  }
}

fun shortWalletAddress(address: String): String =
  if (address.length > 12) "${address.take(5)}…${address.takeLast(5)}" else address
