package app.tailride.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.WalletState
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadElevation
import app.tailride.ui.theme.TrailheadInvariant
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadSpacing
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.dashedRoundBorder
import app.tailride.ui.theme.hardOffsetShadow
import app.tailride.ui.theme.minTouchTarget
import com.example.R

/** Small uppercase ink label. */
@Composable
fun TrailheadLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = TailColors.tokens.ink2,
) {
  Text(
    text = text.uppercase(),
    modifier = modifier,
    style = TrailheadType.label,
    color = color,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}

/** Wallet pill used by the app header and page header. */
@Composable
fun TrailheadWalletChip(
  walletState: WalletState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val label =
    when (walletState) {
      is WalletState.Connected -> walletState.shortAddress
      WalletState.Connecting -> "Connecting"
      WalletState.Disconnected -> "Connect"
    }
  val connected = walletState is WalletState.Connected
  Row(
    modifier =
      modifier
        .minTouchTarget()
        .clip(RoundedCornerShape(TrailheadRadii.pill))
        .background(TailColors.tokens.surf)
        .border(1.5.dp, TailColors.tokens.lineStrong, RoundedCornerShape(TrailheadRadii.pill))
        .clickable(
          enabled = walletState !is WalletState.Connecting,
          role = Role.Button,
          onClickLabel = "Wallet",
          onClick = onClick,
        )
        .padding(horizontal = 9.dp, vertical = 6.dp)
        .semantics { contentDescription = "Wallet: $label" },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(if (connected) TailColors.tokens.moss else TailColors.tokens.ink2),
    )
    Text(label, style = TrailheadType.walletChip, color = TailColors.tokens.ink, maxLines = 1)
  }
}

/** Brand row: circular mark, wordmark and tagline, optional wallet chip. */
@Composable
fun TrailheadAppHeader(
  brand: String,
  tagline: String,
  modifier: Modifier = Modifier,
  markTone: Color = TailColors.tokens.sun,
  walletState: WalletState? = null,
  onWalletClick: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(markTone)
            .border(2.dp, TailColors.tokens.lineStrong, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Terrain,
          contentDescription = null,
          tint = TailColors.tokens.lineStrong,
          modifier = Modifier.size(16.dp),
        )
      }
      Column {
        Text(brand, style = TrailheadType.brand, color = TailColors.tokens.ink, maxLines = 1)
        Text(
          tagline.uppercase(),
          style = TrailheadType.brandSub,
          color = TailColors.tokens.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (walletState != null && onWalletClick != null) {
      TrailheadWalletChip(walletState = walletState, onClick = onWalletClick)
    }
  }
}

/** Round back control shared by Garage, Ride and Report. */
@Composable
fun TrailBackButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String = "Back",
  testTag: String = "trail_back_button",
) {
  Box(
    modifier =
      modifier
        .size(44.dp)
        .minTouchTarget()
        .hardOffsetShadow(
          color = TailColors.tokens.shadow,
          cornerRadius = 999.dp,
          offsetX = TrailheadElevation.cardX,
          offsetY = TrailheadElevation.cardY,
        )
        .clip(CircleShape)
        .background(TailColors.tokens.surf)
        .border(2.dp, TailColors.tokens.lineStrong, CircleShape)
        .clickable(
          role = Role.Button,
          onClickLabel = contentDescription,
          onClick = onClick,
        )
        .semantics { this.contentDescription = contentDescription }
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
      contentDescription = null,
      tint = TailColors.tokens.ink,
      modifier = Modifier.size(20.dp),
    )
  }
}

/** Back button, title, subtitle and optional wallet chip. */
@Composable
fun TrailheadPageHeader(
  title: String,
  sub: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  walletState: WalletState? = null,
  onWalletClick: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    TrailBackButton(onClick = onBack)
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = TrailheadType.pageTitle, color = TailColors.tokens.ink, maxLines = 1)
      Text(
        sub.uppercase(),
        style = TrailheadType.pageSub,
        color = TailColors.tokens.ink2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (walletState != null && onWalletClick != null) {
      TrailheadWalletChip(walletState = walletState, onClick = onWalletClick)
    }
  }
}

enum class TrailheadButtonVariant { PRIMARY, FOREST, CLAY, GHOST }

/**
 * Trailhead's hard-shadow button. Uses a real button role and keeps a 44dp target.
 * Existing callers can keep using [TailrideButton], which delegates here.
 */
@Composable
fun TrailheadButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  variant: TrailheadButtonVariant = TrailheadButtonVariant.PRIMARY,
  leadingIcon: ImageVector? = null,
  testTag: String = "trailhead_button",
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val reduceMotion = LocalReduceMotion.current
  val pressOffset by
    animateDpAsState(
      targetValue = if (pressed && enabled && !reduceMotion) 3.dp else 0.dp,
      label = "trail_button_press",
    )
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.button)
  val (background, foreground, shadow) =
    when (variant) {
      TrailheadButtonVariant.PRIMARY ->
        Triple(tokens.sun, TrailheadInvariant.sunButtonInk, tokens.lineStrong)
      TrailheadButtonVariant.FOREST ->
        Triple(
          tokens.btnDarkBg,
          tokens.btnDarkInk,
          if (TailColors.isDark) TrailheadInvariant.duskForestButtonShadow else tokens.forest,
        )
      TrailheadButtonVariant.CLAY ->
        Triple(tokens.clay, tokens.btnClayInk, TrailheadInvariant.clayButtonShadow)
      TrailheadButtonVariant.GHOST -> Triple(Color.Transparent, tokens.ink, Color.Transparent)
    }
  val shadowModifier =
    if (variant == TrailheadButtonVariant.GHOST) {
      Modifier
    } else {
      Modifier.hardOffsetShadow(
        color = shadow,
        cornerRadius = TrailheadRadii.button,
        offsetX = 0.dp,
        offsetY = TrailheadElevation.button - pressOffset,
      )
    }

  Box(modifier = modifier.fillMaxWidth().then(shadowModifier)) {
    Row(
      modifier =
        Modifier
          .offset(y = pressOffset)
          .fillMaxWidth()
          .clip(shape)
          .background(background)
          .then(
            if (variant == TrailheadButtonVariant.GHOST) {
              Modifier.dashedRoundBorder(
                color = tokens.lineStrong,
                width = 2.dp,
                cornerRadius = TrailheadRadii.button,
              )
            } else {
              Modifier.border(2.dp, tokens.lineStrong, shape)
            },
          )
          .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClickLabel = text,
            onClick = onClick,
          )
          .alpha(if (enabled) 1f else 0.7f)
          .padding(horizontal = 16.dp, vertical = TrailheadSpacing.buttonPadding)
          .testTag(testTag),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = foreground,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
      }
      Text(
        text = text,
        style = TrailheadType.button,
        color = foreground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/** Rotated ink sticker. */
@Composable
fun TrailheadSticker(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = TailColors.tokens.clay,
) {
  Box(
    modifier =
      modifier
        .rotate(-2f)
        .clip(RoundedCornerShape(TrailheadRadii.stamp))
        .background(TailColors.tokens.surf)
        .border(1.5.dp, color, RoundedCornerShape(TrailheadRadii.stamp))
        .padding(horizontal = 8.dp, vertical = 5.dp),
  ) {
    Text(text.uppercase(), style = TrailheadType.verdictStamp, color = color)
  }
}

/** Verdict stamp used on the report badge row. */
@Composable
fun TrailheadVerdictStamp(text: String, modifier: Modifier = Modifier) {
  Box(
    modifier =
      modifier
        .rotate(-2f)
        .border(2.dp, TailColors.tokens.clay, RoundedCornerShape(TrailheadRadii.stamp))
        .padding(horizontal = 8.dp, vertical = 5.dp),
  ) {
    Text(text.uppercase(), style = TrailheadType.verdictStamp, color = TailColors.tokens.clay)
  }
}

/** `Sealed` sticker that scales in only after the proxy confirms. */
@Composable
fun TrailheadSealSticker(visible: Boolean, modifier: Modifier = Modifier) {
  val scale by animateFloatAsState(targetValue = if (visible) 1f else 0f, label = "seal_sticker")
  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .rotate(-9f)
        .background(TailColors.tokens.surf, RoundedCornerShape(TrailheadRadii.stamp))
        .border(2.dp, TailColors.tokens.clay, RoundedCornerShape(TrailheadRadii.stamp))
        .padding(horizontal = 7.dp, vertical = 4.dp),
  ) {
    Text("SEALED", style = TrailheadType.verdictStamp, color = TailColors.tokens.clay)
  }
}

/** `Revealed` stamp for the torn ticket. */
@Composable
fun TrailheadRevealStamp(
  visible: Boolean,
  modifier: Modifier = Modifier,
  text: String = "Revealed",
) {
  val scale by animateFloatAsState(targetValue = if (visible) 1f else 0f, label = "reveal_stamp")
  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .rotate(8f)
        .border(2.dp, TailColors.tokens.clay, RoundedCornerShape(TrailheadRadii.stamp))
        .padding(horizontal = 7.dp, vertical = 4.dp),
  ) {
    Text(text.uppercase(), style = TrailheadType.revealStamp, color = TailColors.tokens.clay)
  }
}

/** 40x23 switch drawn from tokens but exposed as a real switch role. */
@Composable
fun TrailheadToggle(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  label: String? = null,
) {
  val tokens = TailColors.tokens
  Box(
    modifier =
      modifier
        .minTouchTarget()
        .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
        .semantics { if (label != null) contentDescription = "$label, ${if (checked) "on" else "off"}" },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .width(40.dp)
          .height(23.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(if (checked) tokens.sun else tokens.line)
          .border(2.dp, tokens.lineStrong, RoundedCornerShape(20.dp)),
    ) {
      Box(
        modifier =
          Modifier
            .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
            .padding(horizontal = 2.dp)
            .size(15.dp)
            .clip(CircleShape)
            .background(if (checked) tokens.forest else tokens.ink2),
      )
    }
  }
}

/** Single-select route chips with radio semantics and an optional lock. */
@Composable
fun TrailheadRouteChips(
  values: List<String>,
  selected: String,
  onSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  lockLabel: String? = null,
) {
  val tokens = TailColors.tokens
  Column(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth().selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      values.forEach { value ->
        val isSelected = value == selected
        Box(
          modifier =
            Modifier
              .weight(1f)
              .minTouchTarget()
              .clip(RoundedCornerShape(TrailheadRadii.control))
              .background(if (isSelected) tokens.chipOnBg else tokens.surf)
              .border(1.5.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.control))
              .selectable(
                selected = isSelected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = { onSelected(value) },
              )
              .padding(vertical = 8.dp)
              .semantics { contentDescription = if (isSelected) "$value, selected" else value },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            value,
            style = TrailheadType.routeChip,
            color = if (isSelected) tokens.chipOnInk else tokens.ink,
            maxLines = 1,
          )
        }
      }
    }
    if (lockLabel != null) {
      Text(
        lockLabel,
        style = TrailheadType.toggleSub,
        color = tokens.ink2,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
  }
}

/** Pastel sticky-note stat tile. */
@Composable
fun TrailheadFieldNote(
  key: String,
  value: String,
  modifier: Modifier = Modifier,
  sub: String? = null,
  background: Color = TailColors.tokens.sticky1,
  rotation: Float = 0f,
  valueColor: Color = TailColors.tokens.ink,
) {
  Column(
    modifier =
      modifier
        .rotate(rotation)
        .clip(RoundedCornerShape(10.dp))
        .background(background)
        .border(1.5.dp, TailColors.tokens.lineStrong, RoundedCornerShape(10.dp))
        .padding(horizontal = 7.dp, vertical = 6.dp),
  ) {
    Text(key.uppercase(), style = TrailheadType.stickyKey, color = TailColors.tokens.ink2, maxLines = 1)
    Text(value, style = TrailheadType.stickyValue, color = valueColor, maxLines = 1)
    if (sub != null) {
      Text(sub, style = TrailheadType.stickySub, color = TailColors.tokens.ink2, maxLines = 1)
    }
  }
}

/**
 * Five-slot trail dock. GO is raised above the dock and Wallet opens the existing wallet UI.
 * The three route items keep the original `nav_*` test tags.
 */
@Composable
fun TrailheadDock(
  active: String,
  onHome: () -> Unit,
  onJournal: () -> Unit,
  onGo: () -> Unit,
  onWallet: () -> Unit,
  onGuide: () -> Unit,
  modifier: Modifier = Modifier,
  goEnabled: Boolean = true,
  goDescription: String = "Go",
) {
  val tokens = TailColors.tokens
  Box(modifier = modifier.fillMaxWidth()) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .drawBehind {
            drawRoundRect(
              color = tokens.dock,
              cornerRadius = CornerRadius(TrailheadRadii.dockTop.toPx()),
            )
            drawLine(
              color = tokens.lineStrong,
              start = Offset(0f, 1.5.dp.toPx()),
              end = Offset(size.width, 1.5.dp.toPx()),
              strokeWidth = 3.dp.toPx(),
            )
          }
          .padding(top = TrailheadSpacing.dockTop, bottom = TrailheadSpacing.dockBottom),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TrailheadSpacing.dockX),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrailheadDockItem(
          label = "Trailhead",
          iconRes = R.drawable.ic_trailhead_home,
          selected = active == "Trailhead",
          onClick = onHome,
          testTag = "nav_home",
        )
        TrailheadDockItem(
          label = "Journal",
          iconRes = R.drawable.ic_trailhead_journal,
          selected = active == "Journal",
          onClick = onJournal,
          testTag = "nav_my_rides",
        )
        Spacer(modifier = Modifier.width(64.dp))
        TrailheadDockItem(
          label = "Wallet",
          iconRes = R.drawable.ic_trailhead_wallet,
          selected = false,
          onClick = onWallet,
          testTag = "nav_wallet",
        )
        TrailheadDockItem(
          label = "Guide",
          iconRes = R.drawable.ic_trailhead_guide,
          selected = active == "Guide",
          onClick = onGuide,
          testTag = "nav_about",
        )
      }
    }
    Box(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .offset(y = (-26).dp)
          .minTouchTarget()
          .clip(CircleShape)
          .background(if (goEnabled) tokens.sun else tokens.line)
          .border(2.dp, TrailheadInvariant.nearBlack, CircleShape)
          .clickable(
            enabled = goEnabled,
            role = Role.Button,
            onClickLabel = goDescription,
            onClick = onGo,
          )
          .size(52.dp)
          .testTag("nav_go")
          .semantics { contentDescription = goDescription },
      contentAlignment = Alignment.Center,
    ) {
      Text("GO", style = TrailheadType.button, color = TrailheadInvariant.sunButtonInk)
    }
  }
}

@Composable
private fun TrailheadDockItem(
  label: String,
  iconRes: Int,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val color = if (selected) TailColors.tokens.dockOn else TailColors.tokens.dockInk
  Column(
    modifier =
      Modifier
        .width(64.dp)
        .minTouchTarget()
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .padding(vertical = 4.dp)
        .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(24.dp)
          .border(1.5.dp, color, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(16.dp),
      )
    }
    Text(
      label,
      style = TrailheadType.dockLabel,
      color = color,
      maxLines = 1,
      textAlign = TextAlign.Center,
    )
  }
}
