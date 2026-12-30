package com.example.skyagent.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SoapBorder
import com.example.ui.theme.SoapDanger
import com.example.ui.theme.SoapDangerBorder
import com.example.ui.theme.SoapDangerInk
import com.example.ui.theme.SoapDangerSoft
import com.example.ui.theme.SoapInk
import com.example.ui.theme.SoapPearlBlue
import com.example.ui.theme.SoapPrimary
import com.example.ui.theme.SoapPrimaryDeep
import com.example.ui.theme.SoapPrimaryGlow
import com.example.ui.theme.SoapPureWhite
import com.example.ui.theme.SoapShadowAmbient
import com.example.ui.theme.SoapShadowSpot
import com.example.ui.theme.SoapSuccess
import com.example.ui.theme.SoapSuccessSoft

/**
 * Reusable "White Soft Glossy Soap" surface card with 24-26.dp rounded corners,
 * 14.dp soft ambient/spot shadow, cool #E4ECF7 border, delicate top white specular
 * highlight gradient, and optional spring-physics press animation.
 */
@Composable
fun SoapCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 14.dp,
    topColor: Color = SoapPureWhite,
    bottomColor: Color = SoapPearlBlue,
    borderColor: Color = SoapBorder,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.968f else 1f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "soap_card_scale"
    )

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(
            elevation = if (onClick != null && isPressed) 6.dp else elevation,
            shape = shape,
            ambientColor = SoapShadowAmbient,
            spotColor = SoapShadowSpot,
            clip = false
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(colors = listOf(topColor, bottomColor)),
            shape = shape
        )
        .drawBehind {
            // Delicate top specular white soap gloss highlight
            val glossHeight = size.height * 0.42f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.88f),
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = glossHeight
                ),
                topLeft = Offset(2f, 2f),
                size = Size((size.width - 4f).coerceAtLeast(0f), glossHeight),
                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            )
            // Soft bottom pearl reflection line
            drawLine(
                color = Color.White.copy(alpha = 0.7f),
                start = Offset(cornerRadius.toPx(), size.height - 2f),
                end = Offset(size.width - cornerRadius.toPx(), size.height - 2f),
                strokeWidth = 2f
            )
        }
        .border(width = 1.dp, color = borderColor, shape = shape)
        .let { base ->
            if (onClick != null) {
                base.clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = SoapPrimary.copy(alpha = 0.14f)),
                    role = Role.Button,
                    onClick = onClick
                )
            } else {
                base
            }
        }
        .padding(contentPadding)

    Column(modifier = cardModifier, content = content)
}

enum class SoapButtonStyle {
    PRIMARY,
    SECONDARY,
    SUCCESS,
    DANGER,
    DANGER_SOLID
}

/**
 * Reusable glossy soap button with spring-physics press animation and >= 48.dp touch target.
 */
@Composable
fun SoapButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: SoapButtonStyle = SoapButtonStyle.PRIMARY,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.945f else 1f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "soap_button_scale"
    )

    val (topBg, bottomBg, border, contentColor, shadowColor) = when (style) {
        SoapButtonStyle.PRIMARY -> SoapButtonPalette(
            top = SoapPrimaryGlow,
            bottom = SoapPrimaryDeep,
            border = SoapPrimaryDeep.copy(alpha = 0.35f),
            content = SoapPureWhite,
            shadow = SoapPrimary.copy(alpha = 0.32f)
        )
        SoapButtonStyle.SECONDARY -> SoapButtonPalette(
            top = SoapPureWhite,
            bottom = SoapPearlBlue,
            border = SoapBorder,
            content = SoapInk,
            shadow = SoapShadowAmbient
        )
        SoapButtonStyle.SUCCESS -> SoapButtonPalette(
            top = Color(0xFF34D399),
            bottom = SoapSuccess,
            border = Color(0xFF059669).copy(alpha = 0.3f),
            content = SoapPureWhite,
            shadow = SoapSuccess.copy(alpha = 0.28f)
        )
        SoapButtonStyle.DANGER -> SoapButtonPalette(
            top = SoapPureWhite,
            bottom = SoapDangerSoft,
            border = SoapDangerBorder,
            content = SoapDangerInk,
            shadow = SoapDanger.copy(alpha = 0.14f)
        )
        SoapButtonStyle.DANGER_SOLID -> SoapButtonPalette(
            top = Color(0xFFF87171),
            bottom = SoapDanger,
            border = SoapDangerInk.copy(alpha = 0.25f),
            content = SoapPureWhite,
            shadow = SoapDanger.copy(alpha = 0.30f)
        )
    }

    val alphaFactor = if (enabled) 1f else 0.48f

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = alphaFactor
            }
            .shadow(
                elevation = if (enabled && !isPressed) 10.dp else 4.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)), shape)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (style == SoapButtonStyle.SECONDARY) 0.8f else 0.38f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.52f
                    ),
                    size = Size(size.width, size.height * 0.52f),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .border(1.dp, border, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

private data class SoapButtonPalette(
    val top: Color,
    val bottom: Color,
    val border: Color,
    val content: Color,
    val shadow: Color
)

@Composable
fun SoapBadgePill(
    text: String,
    backgroundColor: Color = SoapSuccessSoft,
    contentColor: Color = SoapSuccess,
    borderColor: Color = contentColor.copy(alpha = 0.22f),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun SoapGlossDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, SoapBorder, Color.Transparent)
                )
            )
    )
}
