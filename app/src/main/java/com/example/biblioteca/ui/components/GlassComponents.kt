package com.example.biblioteca.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.biblioteca.R
import com.example.biblioteca.ui.theme.LocalIsDarkTheme

/**
 * Applies hardware RenderEffect blur exclusively to decorative background layers on Android 12+ (API 31+).
 * Never apply this modifier to foreground containers holding legible text or interactive inputs.
 */
fun Modifier.backgroundBlurIfSupported(radius: Dp): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = radius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }
}

/**
 * Full-screen atmospheric canvas with blurred emerald, sky-blue and subtle lavender halos
 * behind translucent glass surfaces.
 */
@Composable
fun AuroraAppBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    val emeraldHalo = if (isDark) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFF6EE7B7).copy(alpha = 0.24f)
    val skyHalo = if (isDark) Color(0xFF3B82F6).copy(alpha = 0.16f) else Color(0xFF7DD3FC).copy(alpha = 0.24f)
    val lavenderHalo = if (isDark) Color(0xFF8B5CF6).copy(alpha = 0.09f) else Color(0xFFC4B5FD).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(modifier = Modifier.matchParentSize()) {
            // Top-right emerald ambient halo
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 90.dp, y = (-70).dp)
                    .size(340.dp)
                    .backgroundBlurIfSupported(48.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(emeraldHalo, Color.Transparent)
                        )
                    )
            )

            // Bottom-left sky cerulean ambient halo
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-100).dp, y = 90.dp)
                    .size(360.dp)
                    .backgroundBlurIfSupported(48.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(skyHalo, Color.Transparent)
                        )
                    )
            )

            // Center-right soft lavender accent glow
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 110.dp, y = 40.dp)
                    .size(280.dp)
                    .backgroundBlurIfSupported(52.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(lavenderHalo, Color.Transparent)
                        )
                    )
            )
        }

        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            content()
        }
    }
}

/**
 * Translucent frosted-glass surface with diagonal tonal fill and specular rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    overImage: Boolean = false,
    borderColorOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    val fillColors = when {
        isDark && overImage -> listOf(
            Color(0xFF162238).copy(alpha = 0.76f),
            Color(0xFF0B1322).copy(alpha = 0.88f)
        )
        isDark -> listOf(
            Color(0xFF18243B).copy(alpha = 0.78f),
            Color(0xFF10192B).copy(alpha = 0.90f)
        )
        overImage -> listOf(
            Color.White.copy(alpha = 0.88f),
            Color(0xFFF0F7F5).copy(alpha = 0.82f)
        )
        else -> listOf(
            Color.White.copy(alpha = 0.92f),
            Color(0xFFF6FAF9).copy(alpha = 0.88f)
        )
    }

    val specularBorder = if (borderColorOverride != null) {
        BorderStroke(1.dp, borderColorOverride)
    } else {
        val rimColors = when {
            isDark && overImage -> listOf(
                Color.White.copy(alpha = 0.28f),
                Color(0xFF60A5FA).copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.08f)
            )
            isDark -> listOf(
                Color.White.copy(alpha = 0.16f),
                Color(0xFF60A5FA).copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.05f)
            )
            overImage -> listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFF0284C7).copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.58f)
            )
            else -> listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFCBD5E1).copy(alpha = 0.55f),
                Color(0xFF94A3B8).copy(alpha = 0.28f)
            )
        }
        BorderStroke(1.dp, Brush.linearGradient(colors = rimColors))
    }

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(Brush.linearGradient(colors = fillColors))
                .border(specularBorder, shape)
                .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base },
            content = content
        )
    }
}

/**
 * Architectural/editorial hero banner backing crisp white foreground content with a protective scrim
 * and specular glass frame.
 */
@Composable
fun ImageHeroBanner(
    @DrawableRes imageRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    minHeight: Dp = 148.dp,
    blurBackground: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val rimColors = if (isDark) {
        listOf(
            Color.White.copy(alpha = 0.28f),
            Color(0xFF34D399).copy(alpha = 0.18f),
            Color.White.copy(alpha = 0.08f)
        )
    } else {
        listOf(
            Color.White.copy(alpha = 0.60f),
            Color(0xFF0F5C48).copy(alpha = 0.25f),
            Color.White.copy(alpha = 0.25f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(shape)
            .border(BorderStroke(1.dp, Brush.linearGradient(colors = rimColors)), shape)
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .let { if (blurBackground) it.backgroundBlurIfSupported(6.dp) else it }
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF060C17).copy(alpha = 0.84f),
                            Color(0xFF0A1D24).copy(alpha = 0.56f)
                        )
                    )
                )
        )

        CompositionLocalProvider(
            LocalContentColor provides Color.White
        ) {
            content()
        }
    }
}

enum class BrandLogoStyle {
    Hero,
    Badge,
    Compact
}

/**
 * Minimalist geometric brand emblem (open book + Amazonian leaf) that dynamically switches
 * between Dark Edition and Light Edition palettes according to the in-app theme setting.
 */
@Composable
fun BibliotecaBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    style: BrandLogoStyle = BrandLogoStyle.Badge,
    useDarkStyle: Boolean = LocalIsDarkTheme.current,
    contentDescription: String = "Logo Biblioteca UNAMAD"
) {
    @Composable
    fun BrandVector(iconModifier: Modifier) {
        Crossfade(
            targetState = useDarkStyle,
            label = "brand_logo_theme"
        ) { dark ->
            val resId = if (dark) R.drawable.logo_biblioteca_dark else R.drawable.logo_biblioteca_light
            Image(
                painter = painterResource(id = resId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = iconModifier
            )
        }
    }

    when (style) {
        BrandLogoStyle.Hero -> {
            val outerRim = if (useDarkStyle) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.62f),
                        Color(0xFF34D399).copy(alpha = 0.45f)
                    )
                )
            } else {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.85f),
                        Color(0xFF10B981).copy(alpha = 0.45f)
                    )
                )
            }
            val innerDiscColor = if (useDarkStyle) {
                Color(0xFF0C1628)
            } else {
                Color.White.copy(alpha = 0.95f)
            }
            val innerDiscBorder = if (useDarkStyle) {
                BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.28f))
            } else {
                BorderStroke(1.dp, Color(0xFF0B5E4A).copy(alpha = 0.22f))
            }
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, outerRim),
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = innerDiscColor,
                        border = innerDiscBorder,
                        modifier = Modifier.size(size * 0.83f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            BrandVector(
                                Modifier
                                    .fillMaxSize()
                                    .padding(size * 0.15f)
                            )
                        }
                    }
                }
            }
        }

        BrandLogoStyle.Badge -> {
            val discColor = if (useDarkStyle) {
                Color(0xFF0C1628)
            } else {
                Color.White.copy(alpha = 0.94f)
            }
            val discBorder = if (useDarkStyle) {
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color(0xFF34D399).copy(alpha = 0.28f)
                        )
                    )
                )
            } else {
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color(0xFF0B5E4A).copy(alpha = 0.22f)
                        )
                    )
                )
            }
            Surface(
                shape = CircleShape,
                color = discColor,
                border = discBorder,
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BrandVector(
                        Modifier
                            .fillMaxSize()
                            .padding(size * 0.18f)
                    )
                }
            }
        }

        BrandLogoStyle.Compact -> {
            val discColor = if (useDarkStyle) {
                Color(0xFF0D2426)
            } else {
                Color(0xFFE6F4F0)
            }
            val discBorder = if (useDarkStyle) {
                BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.28f))
            } else {
                BorderStroke(1.dp, Color(0xFF0B5E4A).copy(alpha = 0.20f))
            }
            Surface(
                shape = CircleShape,
                color = discColor,
                border = discBorder,
                modifier = modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BrandVector(
                        Modifier
                            .fillMaxSize()
                            .padding(size * 0.17f)
                    )
                }
            }
        }
    }
}

/**
 * Near-fullscreen frosted container shell for administrative dialogs (Multas, Reportes, Personal).
 * Bypasses Material AlertDialog's narrow width limit while guaranteeing legible Dark/Light contrast.
 */
@Composable
fun AdminExpandedDialogShell(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onDismiss: () -> Unit,
    footerInfo: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shellColor = if (isDark) Color(0xFF0C1322) else Color(0xFFF6FAF9)
    val rimColors = if (isDark) {
        listOf(
            Color.White.copy(alpha = 0.18f),
            Color(0xFF60A5FA).copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.06f)
        )
    } else {
        listOf(
            Color.White.copy(alpha = 0.96f),
            Color(0xFFCBD5E1).copy(alpha = 0.60f),
            Color(0xFF94A3B8).copy(alpha = 0.30f)
        )
    }
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(26.dp),
            shadowElevation = 20.dp,
            color = shellColor,
            border = BorderStroke(1.dp, Brush.linearGradient(colors = rimColors))
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accentColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = subtitle,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Scrollable / weighted body slot
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        content = content
                    )

                    HorizontalDivider(color = dividerColor)

                    // Footer bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (footerInfo != null) {
                            Text(
                                text = footerInfo,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Cerrar",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Wide form sub-dialog shell replacing narrow Material AlertDialogs for nested admin forms.
 */
@Composable
fun AdminFormSubDialogShell(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    dismissEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shellColor = if (isDark) Color(0xFF0C1322) else Color(0xFFF6FAF9)
    val rimColors = if (isDark) {
        listOf(
            Color.White.copy(alpha = 0.18f),
            Color(0xFF60A5FA).copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.06f)
        )
    } else {
        listOf(
            Color.White.copy(alpha = 0.96f),
            Color(0xFFCBD5E1).copy(alpha = 0.60f),
            Color(0xFF94A3B8).copy(alpha = 0.30f)
        )
    }
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Dialog(
        onDismissRequest = { if (dismissEnabled) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.93f),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 20.dp,
            color = shellColor,
            border = BorderStroke(1.dp, Brush.linearGradient(colors = rimColors))
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = { if (dismissEnabled) onDismiss() },
                            enabled = dismissEnabled
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        content = content
                    )

                    HorizontalDivider(color = dividerColor)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}
