package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.HudSnapshot
import com.example.game.model.LevelFactory
import com.example.ui.theme.*

@Composable
fun TitleScreenOverlay(
    hud: HudSnapshot,
    onPlay: () -> Unit,
    onOpenWorlds: () -> Unit,
    onToggleSound: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x28000000), Color(0x00000000), Color(0x990C1524))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        IconButton(
            onClick = onToggleSound,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(HudGlass)
                .border(1.5.dp, HudBorder, CircleShape)
                .testTag("title_sound_button")
        ) {
            Icon(
                imageVector = if (hud.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = stringResource(if (hud.soundEnabled) R.string.cd_sound_on else R.string.cd_sound_off),
                tint = Color.White
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(50))
                .background(HudGlass)
                .border(1.5.dp, CoinGoldLight.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = StarYellow, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "BEST ${hud.highScore}",
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color.White
            )
        }

        // Compact 16:9 upper-center Logo
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "SUPER CAP",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 48.sp,
                    color = CoinGoldLight,
                    letterSpacing = 1.5.sp,
                    shadow = Shadow(color = CapRedDark, offset = Offset(0f, 8f), blurRadius = 8f)
                ),
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .offset(y = (-8).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CapRed)
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "3D ADVENTURE",
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White,
                    letterSpacing = 2.sp
                )
            }
        }

        // Side-by-side PLAY & WORLDS buttons for 16:9 widescreen
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToyButton(
                text = stringResource(R.string.action_play),
                icon = Icons.Rounded.PlayArrow,
                topColor = CapRedLight,
                bottomColor = CapRed,
                borderColor = CoinGoldLight,
                onClick = onPlay,
                modifier = Modifier.weight(1f).testTag("play_button")
            )
            ToyButton(
                text = stringResource(R.string.action_worlds),
                icon = Icons.Rounded.Map,
                topColor = SkyBlue,
                bottomColor = SkyBlueDeep,
                borderColor = Color.White,
                onClick = onOpenWorlds,
                modifier = Modifier.weight(1f).testTag("worlds_button")
            )
        }
    }
}

@Composable
fun WorldSelectOverlay(
    hud: HudSnapshot,
    onSelectWorld: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val worlds = LevelFactory.metadataList()
    val colors = listOf(
        MeadowGreen to Color(0xFF1B5E20),
        CoinGoldDark to Color(0xFFE65100),
        CapRed to Color(0xFF4A148C)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC20D1626))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(HudGlass)
                        .border(1.dp, HudBorder, CircleShape)
                        .testTag("world_select_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.worlds_title),
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = CoinGoldLight
                )
            }

            // Three side-by-side world cards tailored for 16:9 widescreen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                worlds.forEachIndexed { idx, (code, name, subtitle) ->
                    val (c1, c2) = colors[idx]
                    val stars = hud.starsByWorld[idx] ?: 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 178.dp)
                            .shadow(8.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(c1, c2)))
                            .border(2.5.dp, Color(0xAAFFFFFF), RoundedCornerShape(22.dp))
                            .clickable { onSelectWorld(idx) }
                            .padding(16.dp)
                            .testTag("world_card_$idx"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = code,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = StarYellow
                                )
                                if (idx == 2) {
                                    Text(
                                        text = "BOSS",
                                        fontFamily = FredokaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x88000000))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = name,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = Color.White,
                                lineHeight = 22.sp
                            )
                            Text(
                                text = subtitle,
                                fontFamily = NunitoFontFamily,
                                fontSize = 12.sp,
                                color = Color(0xEEFFFFFF),
                                lineHeight = 16.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (s in 0..2) {
                                Icon(
                                    imageVector = if (s < stars) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = null,
                                    tint = if (s < stars) StarYellow else Color(0x88FFFFFF),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onWorlds: () -> Unit,
    onMenu: () -> Unit
) {
    BackHandler(onBack = onResume)

    ModalCard(title = stringResource(R.string.paused_title), accent = SkyBlue) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToyButton(
                text = stringResource(R.string.action_resume),
                icon = Icons.Rounded.PlayArrow,
                topColor = MeadowGreen,
                bottomColor = Color(0xFF2E7D32),
                borderColor = Color.White,
                onClick = onResume,
                modifier = Modifier.weight(1f).testTag("resume_button")
            )
            ToyButton(
                text = stringResource(R.string.action_restart),
                icon = Icons.Rounded.Refresh,
                topColor = CoinGold,
                bottomColor = CoinGoldDark,
                borderColor = Color.White,
                onClick = onRetry,
                modifier = Modifier.weight(1f).testTag("pause_retry_button")
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallMenuButton(stringResource(R.string.action_worlds), onWorlds, Modifier.weight(1f).testTag("pause_worlds_button"))
            SmallMenuButton(stringResource(R.string.action_menu), onMenu, Modifier.weight(1f).testTag("pause_menu_button"))
        }
    }
}

@Composable
fun VictoryOverlay(
    hud: HudSnapshot,
    onNextWorld: () -> Unit,
    onRetry: () -> Unit,
    onMenu: () -> Unit
) {
    BackHandler(onBack = onMenu)

    val title = if (hud.bossDefeated && hud.worldIndex == 2) {
        stringResource(R.string.boss_defeated_title)
    } else {
        stringResource(R.string.victory_title)
    }

    ModalCard(title = title, accent = CoinGold) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in 0 until hud.starsTotal) {
                val got = s < hud.starsCollected.coerceAtLeast(1)
                Icon(
                    imageVector = if (got) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (got) StarYellow else Color(0x66FFFFFF),
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("SCORE", "${hud.score}", Modifier.weight(1f))
            StatChip("COINS", "${hud.coins}", Modifier.weight(1f))
            StatChip("BEST", "${hud.highScore}", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToyButton(
                text = stringResource(R.string.action_next_world),
                icon = Icons.Rounded.FastForward,
                topColor = MeadowGreen,
                bottomColor = Color(0xFF2E7D32),
                borderColor = CoinGoldLight,
                onClick = onNextWorld,
                modifier = Modifier.weight(1.4f).testTag("next_world_button")
            )
            SmallMenuButton(stringResource(R.string.action_restart), onRetry, Modifier.weight(0.8f).testTag("victory_retry_button"))
            SmallMenuButton(stringResource(R.string.action_menu), onMenu, Modifier.weight(0.8f).testTag("victory_menu_button"))
        }
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    onRetry: () -> Unit,
    onWorlds: () -> Unit,
    onMenu: () -> Unit
) {
    BackHandler(onBack = onMenu)

    ModalCard(title = stringResource(R.string.game_over_title), accent = CapRed) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatChip("SCORE", "${hud.score}", Modifier.weight(1f))
            StatChip("BEST", "${hud.highScore}", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToyButton(
                text = stringResource(R.string.action_restart),
                icon = Icons.Rounded.Refresh,
                topColor = CapRedLight,
                bottomColor = CapRed,
                borderColor = CoinGoldLight,
                onClick = onRetry,
                modifier = Modifier.weight(1.3f).testTag("gameover_retry_button")
            )
            SmallMenuButton(stringResource(R.string.action_worlds), onWorlds, Modifier.weight(0.85f).testTag("gameover_worlds_button"))
            SmallMenuButton(stringResource(R.string.action_menu), onMenu, Modifier.weight(0.85f).testTag("gameover_menu_button"))
        }
    }
}

@Composable
private fun ModalCard(
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990A1220))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF0182438))
                .border(3.dp, accent, RoundedCornerShape(26.dp))
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = StarYellow,
                textAlign = TextAlign.Center
            )
            content()
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x55000000))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontFamily = FredokaFontFamily, fontSize = 11.sp, color = Color(0xFFB8C9E8))
        Text(value, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
    }
}

@Composable
private fun ToyButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    topColor: Color,
    bottomColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(52.dp)
            .shadow(6.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(2.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = Color.White,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun SmallMenuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF283752))
            .border(1.5.dp, HudBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color.White
        )
    }
}
