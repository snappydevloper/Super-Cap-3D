package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.pow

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
    onCameraPitchDrag: (Float) -> Unit = {},
    onCameraTurnButton: (Float) -> Unit,
    onCameraRecenter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentOnCameraDrag by rememberUpdatedState(onCameraDrag)
    val currentOnCameraPitchDrag by rememberUpdatedState(onCameraPitchDrag)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    currentOnCameraDrag(-dragAmount.x * 0.0052f)
                    currentOnCameraPitchDrag(dragAmount.y * 0.0028f)
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Camera Orbit + Recenter cluster tucked cleanly at bottom-center
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldCameraChip(
                onHoldChange = { held -> onCameraTurnButton(if (held) 1f else 0f) },
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                contentDescription = stringResource(R.string.cd_camera_left),
                testTag = "camera_left_button"
            )
            TapCameraChip(
                onTap = onCameraRecenter,
                icon = Icons.Rounded.CenterFocusWeak,
                contentDescription = stringResource(R.string.cd_camera_recenter),
                testTag = "camera_recenter_button"
            )
            HoldCameraChip(
                onHoldChange = { held -> onCameraTurnButton(if (held) -1f else 0f) },
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                contentDescription = stringResource(R.string.cd_camera_right),
                testTag = "camera_right_button"
            )
        }

        // Left thumb: Generous floating-anchor multi-touch Analog Virtual Joystick
        VirtualJoystick(
            visualSize = 128.dp,
            touchZoneSize = 164.dp,
            onMoveChange = onMoveChange,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .testTag("virtual_joystick")
        )

        // Right thumb: Ergonomic 16:9 Landscape Arcade Action Arc
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(width = 194.dp, height = 164.dp)
        ) {
            ArcadeActionButton(
                size = 56.dp,
                topColor = Color(0xFF8E24AA),
                bottomColor = Color(0xFF4A148C),
                label = stringResource(R.string.action_pound),
                onPress = onPoundTap,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp)
                    .testTag("pound_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_pound),
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            ArcadeActionButton(
                size = 68.dp,
                topColor = if (canShootFire) FireOrange else SkyBlue,
                bottomColor = if (canShootFire) Color(0xFFBF360C) else SkyBlueDeep,
                label = stringResource(if (canShootFire) R.string.action_fire else R.string.action_spin),
                onPress = onActionTap,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 14.dp)
                    .testTag("action_button")
            ) {
                Icon(
                    imageVector = if (canShootFire) Icons.Rounded.LocalFireDepartment else Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_action),
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }

            HoldJumpButton(
                size = 90.dp,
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
    visualSize: Dp,
    touchZoneSize: Dp,
    onMoveChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseRadiusPx = with(density) { (visualSize / 2).toPx() }
    val knobTravelPx = baseRadiusPx * 0.76f
    val maxAnchorShiftPx = with(density) { ((touchZoneSize - visualSize) / 2).toPx() * 0.75f }

    var anchorOffset by remember { mutableStateOf(Offset.Zero) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isActive by remember { mutableStateOf(false) }
    val currentOnMove by rememberUpdatedState(onMoveChange)

    DisposableEffect(Unit) {
        onDispose { currentOnMove(0f, 0f) }
    }

    Box(
        modifier = modifier
            .size(touchZoneSize)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)

                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                // Floating anchor shifts smoothly toward where the thumb lands
                                val rawShift = down.position - center
                                val shiftDist = hypot(rawShift.x, rawShift.y)
                                val clampedShift = if (shiftDist > maxAnchorShiftPx && shiftDist > 0f) {
                                    Offset(
                                        rawShift.x / shiftDist * maxAnchorShiftPx,
                                        rawShift.y / shiftDist * maxAnchorShiftPx
                                    )
                                } else {
                                    rawShift
                                }
                                anchorOffset = clampedShift
                                knobOffset = Offset.Zero
                                isActive = true
                                emitAnalogMove(rawShift - clampedShift, knobTravelPx, currentOnMove)
                                knobOffset = clampOffset(rawShift - clampedShift, knobTravelPx)
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                isActive = false
                                anchorOffset = Offset.Zero
                                knobOffset = Offset.Zero
                                currentOnMove(0f, 0f)
                            } else {
                                tracked.consume()
                                val origin = center + anchorOffset
                                val delta = tracked.position - origin
                                knobOffset = clampOffset(delta, knobTravelPx)
                                emitAnalogMove(delta, knobTravelPx, currentOnMove)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f) + anchorOffset
            drawCircle(
                color = if (isActive) Color(0x6E121B2B) else Color(0x4D121B2B),
                radius = baseRadiusPx,
                center = c
            )
            drawCircle(
                color = if (isActive) Color(0xBBFFFFFF) else Color(0x7AFFFFFF),
                radius = baseRadiusPx - 2f,
                center = c,
                style = Stroke(width = if (isActive) 4f else 3f)
            )
            // Glowing directional arc showing active tilt angle
            val knobDist = hypot(knobOffset.x, knobOffset.y)
            if (isActive && knobDist > knobTravelPx * 0.14f) {
                val angleDeg = (atan2(knobOffset.y.toDouble(), knobOffset.x.toDouble()) * 180.0 / PI).toFloat()
                val arcRadius = baseRadiusPx - 2f
                drawArc(
                    color = CoinGoldLight.copy(alpha = 0.88f),
                    startAngle = angleDeg - 32f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(c.x - arcRadius, c.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }
            val tickDist = baseRadiusPx * 0.72f
            for (dir in JOYSTICK_TICKS) {
                drawCircle(
                    color = Color(0x66FFFFFF),
                    radius = 4.2f,
                    center = Offset(c.x + dir.x * tickDist, c.y + dir.y * tickDist)
                )
            }
            val puckCenter = c + knobOffset
            drawCircle(
                color = Color(0x48000000),
                radius = baseRadiusPx * 0.42f,
                center = puckCenter + Offset(0f, 4f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFD6E5F8)),
                    center = puckCenter + Offset(-7f, -9f),
                    radius = baseRadiusPx * 0.5f
                ),
                radius = baseRadiusPx * if (isActive) 0.42f else 0.39f,
                center = puckCenter
            )
            drawCircle(
                color = if (isActive) CapRedLight else CapRed,
                radius = baseRadiusPx * 0.17f,
                center = puckCenter
            )
        }
    }
}

private fun clampOffset(delta: Offset, maxRadius: Float): Offset {
    val dist = hypot(delta.x, delta.y)
    return if (dist > maxRadius && dist > 0f) {
        Offset(delta.x / dist * maxRadius, delta.y / dist * maxRadius)
    } else {
        delta
    }
}

private fun emitAnalogMove(delta: Offset, maxRadius: Float, onMove: (Float, Float) -> Unit) {
    val dist = hypot(delta.x, delta.y)
    if (dist <= 0.001f || maxRadius <= 0.001f) {
        onMove(0f, 0f)
        return
    }
    val rawMag = (dist / maxRadius).coerceIn(0f, 1f)
    val deadzone = 0.12f
    if (rawMag <= deadzone) {
        onMove(0f, 0f)
        return
    }
    // Smoothly rescale past deadzone and apply gentle curve for precise ledge control
    val linear = ((rawMag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
    val curved = linear.pow(1.35f)
    val ux = delta.x / dist
    val uy = delta.y / dist
    onMove(ux * curved, uy * curved)
}

@Composable
private fun HoldJumpButton(
    size: Dp,
    onJumpChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.6f),
        label = "jump_scale"
    )
    val currentOnJump by rememberUpdatedState(onJumpChange)

    DisposableEffect(Unit) {
        onDispose { currentOnJump(false) }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                pressed = true
                                currentOnJump(true)
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                pressed = false
                                currentOnJump(false)
                            } else {
                                tracked.consume()
                            }
                        }
                    }
                }
            }
            .shadow(if (pressed) 2.dp else 7.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    if (pressed) listOf(CapRedDark, Color(0xFF8E0000))
                    else listOf(CapRedLight, CapRed)
                )
            )
            .border(3.dp, if (pressed) Color.White else Color(0xCCFFE57F), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.ArrowUpward,
                contentDescription = stringResource(R.string.cd_jump),
                tint = Color.White,
                modifier = Modifier.size(30.dp)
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
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.6f),
        label = "action_scale"
    )
    val currentOnPress by rememberUpdatedState(onPress)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                pressed = true
                                currentOnPress()
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                pressed = false
                            } else {
                                tracked.consume()
                            }
                        }
                    }
                }
            }
            .shadow(if (pressed) 2.dp else 5.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    if (pressed) listOf(bottomColor, bottomColor) else listOf(topColor, bottomColor)
                )
            )
            .border(2.dp, if (pressed) CoinGoldLight else Color(0xAAFFFFFF), CircleShape),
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
    icon: ImageVector,
    contentDescription: String,
    testTag: String
) {
    var held by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (held) 0.90f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.65f),
        label = "cam_hold_scale"
    )
    val currentOnHold by rememberUpdatedState(onHoldChange)

    DisposableEffect(Unit) {
        onDispose { currentOnHold(false) }
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                held = true
                                currentOnHold(true)
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                held = false
                                currentOnHold(false)
                            } else {
                                tracked.consume()
                            }
                        }
                    }
                }
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (held) Color(0xAA2691E3) else Color(0x66162032))
            .border(1.5.dp, if (held) Color.White else HudBorder, RoundedCornerShape(14.dp)),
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

@Composable
private fun TapCameraChip(
    onTap: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    testTag: String
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.65f),
        label = "cam_tap_scale"
    )
    val currentOnTap by rememberUpdatedState(onTap)

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                pressed = true
                                currentOnTap()
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                pressed = false
                            } else {
                                tracked.consume()
                            }
                        }
                    }
                }
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) Color(0xAA2691E3) else Color(0x66162032))
            .border(1.5.dp, if (pressed) Color.White else HudBorder, RoundedCornerShape(14.dp)),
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
