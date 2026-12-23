package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import kotlin.math.hypot

private val JOYSTICK_TICKS = arrayOf(
    Offset(0f, -1f),
    Offset(0f, 1f),
    Offset(-1f, 0f),
    Offset(1f, 0f)
)

@Composable
fun GameControlsOverlay(
    canShootFire: Boolean,
    onMoveChange: (Float, Float) -> Unit,
    onJumpChange: (Boolean) -> Unit,
    onActionTap: () -> Unit,
    onPoundTap: () -> Unit,
    onCameraDrag: (Float) -> Unit,
    onCameraTurnButton: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    onCameraDrag(-dragAmount.x * 0.0065f)
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        // Camera Orbit buttons tucked cleanly at bottom-center
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldCameraChip(
                onHoldChange = { held -> onCameraTurnButton(if (held) 1f else 0f) },
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                contentDescription = stringResource(R.string.cd_camera_left),
                testTag = "camera_left_button"
            )
            HoldCameraChip(
                onHoldChange = { held -> onCameraTurnButton(if (held) -1f else 0f) },
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                contentDescription = stringResource(R.string.cd_camera_right),
                testTag = "camera_right_button"
            )
        }

        // Left thumb: Ergonomic 16:9 Analog Virtual Joystick
        VirtualJoystick(
            size = 128.dp,
            onMoveChange = onMoveChange,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 4.dp)
                .testTag("virtual_joystick")
        )

        // Right thumb: Classic Landscape Arcade Action Cluster
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(width = 180.dp, height = 154.dp)
        ) {
            ArcadeActionButton(
                size = 54.dp,
                topColor = Color(0xFF8E24AA),
                bottomColor = Color(0xFF4A148C),
                label = stringResource(R.string.action_pound),
                onPress = onPoundTap,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .testTag("pound_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_pound),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            ArcadeActionButton(
                size = 66.dp,
                topColor = if (canShootFire) FireOrange else SkyBlue,
                bottomColor = if (canShootFire) Color(0xFFBF360C) else SkyBlueDeep,
                label = stringResource(if (canShootFire) R.string.action_fire else R.string.action_spin),
                onPress = onActionTap,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 10.dp)
                    .testTag("action_button")
            ) {
                Icon(
                    imageVector = if (canShootFire) Icons.Rounded.LocalFireDepartment else Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_action),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            HoldJumpButton(
                size = 86.dp,
                onJumpChange = onJumpChange,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .testTag("jump_button")
            )
        }
    }
}

@Composable
private fun VirtualJoystick(
    size: Dp,
    onMoveChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (size / 2).toPx() * 0.72f }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val currentOnMove by rememberUpdatedState(onMoveChange)

    DisposableEffect(Unit) {
        onDispose { currentOnMove(0f, 0f) }
    }

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            event.changes.forEach { it.consume() }
                            val center = Offset(this.size.width / 2f, this.size.height / 2f)
                            val delta = active.position - center
                            val dist = hypot(delta.x, delta.y)
                            val clamped = if (dist > radiusPx) {
                                Offset(delta.x / dist * radiusPx, delta.y / dist * radiusPx)
                            } else {
                                delta
                            }
                            knobOffset = clamped
                            val nx = (clamped.x / radiusPx).let { if (kotlin.math.abs(it) < 0.1f) 0f else it }
                            val ny = (clamped.y / radiusPx).let { if (kotlin.math.abs(it) < 0.1f) 0f else it }
                            currentOnMove(nx, ny)
                        } else {
                            event.changes.forEach { it.consume() }
                            if (knobOffset != Offset.Zero) {
                                knobOffset = Offset.Zero
                                currentOnMove(0f, 0f)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = this.size.minDimension / 2f
            drawCircle(
                color = Color(0x55121B2B),
                radius = baseR,
                center = c
            )
            drawCircle(
                color = Color(0x88FFFFFF),
                radius = baseR - 2f,
                center = c,
                style = Stroke(width = 3.5f)
            )
            val tickDist = baseR * 0.72f
            for (dir in JOYSTICK_TICKS) {
                drawCircle(
                    color = Color(0x66FFFFFF),
                    radius = 4.5f,
                    center = Offset(c.x + dir.x * tickDist, c.y + dir.y * tickDist)
                )
            }
            val puckCenter = c + knobOffset
            drawCircle(
                color = Color(0x44000000),
                radius = baseR * 0.42f,
                center = puckCenter + Offset(0f, 4f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFD9E6F7)),
                    center = puckCenter + Offset(-7f, -9f),
                    radius = baseR * 0.5f
                ),
                radius = baseR * 0.40f,
                center = puckCenter
            )
            drawCircle(
                color = CapRed,
                radius = baseR * 0.16f,
                center = puckCenter
            )
        }
    }
}

@Composable
private fun HoldJumpButton(
    size: Dp,
    onJumpChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val currentOnJump by rememberUpdatedState(onJumpChange)

    DisposableEffect(Unit) {
        onDispose { currentOnJump(false) }
    }

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown != pressed) {
                            pressed = isDown
                            currentOnJump(isDown)
                        }
                        if (event.type == PointerEventType.Press ||
                            event.type == PointerEventType.Move ||
                            event.type == PointerEventType.Release
                        ) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .shadow(if (pressed) 2.dp else 6.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    if (pressed) listOf(CapRedDark, Color(0xFF8E0000))
                    else listOf(CapRedLight, CapRed)
                )
            )
            .border(3.dp, Color(0xCCFFE57F), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.ArrowUpward,
                contentDescription = stringResource(R.string.cd_jump),
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = stringResource(R.string.action_jump),
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ArcadeActionButton(
    size: Dp,
    topColor: Color,
    bottomColor: Color,
    label: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val currentOnPress by rememberUpdatedState(onPress)
    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown && !pressed) {
                            currentOnPress()
                        }
                        pressed = isDown
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .shadow(if (pressed) 2.dp else 5.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(if (pressed) listOf(bottomColor, bottomColor) else listOf(topColor, bottomColor)))
            .border(2.dp, Color(0xAAFFFFFF), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Text(
                text = label,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = Color.White,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
private fun HoldCameraChip(
    onHoldChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String
) {
    var held by remember { mutableStateOf(false) }
    val currentOnHold by rememberUpdatedState(onHoldChange)

    DisposableEffect(Unit) {
        onDispose { currentOnHold(false) }
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown != held) {
                            held = isDown
                            currentOnHold(isDown)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (held) Color(0xAA2691E3) else Color(0x66162032))
            .border(1.5.dp, HudBorder, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}
