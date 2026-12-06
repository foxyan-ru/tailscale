package app.tailride.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.tailride.core.LeaderboardEntry
import app.tailride.data.RemoteState
import app.tailride.ui.components.shortWalletAddress
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.tabular

@Composable
fun DailyLeaderboardPreview(
  state: RemoteState<List<LeaderboardEntry>>,
  modifier: Modifier = Modifier,
) {
  when (state) {
    RemoteState.Loading -> Unit
    RemoteState.Empty,
    RemoteState.Offline,
    RemoteState.RateLimited,
    RemoteState.ServerError -> Unit
    is RemoteState.Success -> {
      val topThree = state.data.take(3)
      if (topThree.isEmpty()) return
      val context = LocalContext.current
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = StarDust9,
        modifier = modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Top riders today", style = MaterialTheme.typography.titleSmall, color = MoonLight)
            TextButton(
              onClick = {
                val message = buildString {
                  appendLine("Today's top riders")
                  topThree.forEach { row ->
                    appendLine("#${row.rank} ${shortWalletAddress(row.address)} - ${row.survivalPct}% complete, ${row.points} points${if (row.isGoldenRider) " - Golden rider" else ""}")
                  }
                }
                val send = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, message)
                }
                context.startActivity(Intent.createChooser(send, "Share daily leaderboard"))
              },
            ) { Text("Share", color = Lambo) }
          }
          topThree.forEach { entry ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "#${entry.rank}  ${shortWalletAddress(entry.address)}",
                style = MaterialTheme.typography.bodySmall,
                color = MoonLight,
              )
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${entry.survivalPct}% complete",
                  style = MaterialTheme.typography.bodySmall.tabular,
                  color = MoonLight,
                )
                Text(
                  text = "${entry.points} points",
                  style = MaterialTheme.typography.labelSmall,
                  color = StarDust3,
                )
                if (entry.isGoldenRider) {
                  Text(
                    text = "Golden rider",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lambo,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
