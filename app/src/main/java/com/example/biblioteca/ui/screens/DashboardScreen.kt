package com.example.biblioteca.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biblioteca.R
import com.example.biblioteca.ui.components.BibliotecaBrandLogo
import com.example.biblioteca.ui.components.BrandLogoStyle
import com.example.biblioteca.ui.components.GlassCard
import com.example.biblioteca.ui.components.ImageHeroBanner
import com.example.biblioteca.ui.components.StatMetricCard


import com.example.biblioteca.ui.viewmodel.BibliotecaViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: BibliotecaViewModel,
    modifier: Modifier = Modifier
) {
    val stats by viewModel.estadisticas.collectAsState()
    val isSincronizando by viewModel.isSincronizando.collectAsState()
    val usuarioActual by viewModel.usuarioActual.collectAsState()
    val haptic = LocalHapticFeedback.current

    PullToRefreshBox(
        isRefreshing = isSincronizando,
        onRefresh = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.sincronizarConServidor()
        },
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // Banner Hero Institucional UNAMAD con fotografía arquitectónica
        ImageHeroBanner(
            imageRes = R.drawable.banner_dashboard_hero,
            contentDescription = "Biblioteca Central UNAMAD",
            minHeight = 156.dp,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Gestión Bibliotecaria · Tiempo Real",
                        color = Color(0xFFA7F3D0),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BibliotecaBrandLogo(
                        size = 48.dp,
                        style = BrandLogoStyle.Badge,
                        contentDescription = "Logo UNAMAD"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Biblioteca Central UNAMAD",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Universidad Nacional Amazónica de Madre de Dios",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD1E5E0)
                        )
                    }
                }

                Text(
                    text = "Sistema Integral de Gestión Bibliotecaria, Catálogo Digital y Control de Circulación.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    lineHeight = 20.sp
                )
            }
        }

        // Título de Métricas
        Text(
            text = "Estado del Inventario y Servicios",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Cuadrícula 2x2 de métricas
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatMetricCard(
                titulo = "Títulos en Catálogo",
                valor = stats.totalTitulos.toString(),
                subtitulo = "Registros activos",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )

            StatMetricCard(
                titulo = "Ejemplares Físicos",
                valor = "${stats.totalDisponiblesFisicos}/${stats.totalEjemplaresFisicos}",
                subtitulo = "Disponibles para sala/préstamo",
                icon = Icons.Default.Inventory2,
                iconTint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatMetricCard(
                titulo = "Libros Digitales",
                valor = stats.totalLibrosDigitales.toString(),
                subtitulo = "Acceso abierto / PDF",
                icon = Icons.Default.PictureAsPdf,
                iconTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f)
            )

            StatMetricCard(
                titulo = "Préstamos Activos",
                valor = stats.prestamosActivos.toString(),
                subtitulo = if (stats.prestamosVencidos > 0) "${stats.prestamosVencidos} vencido(s)" else "Al día",
                icon = if (stats.prestamosVencidos > 0) Icons.Default.Warning else Icons.Default.SwapHoriz,
                iconTint = if (stats.prestamosVencidos > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatMetricCard(
                titulo = "Solicitudes",
                valor = stats.solicitudesPendientes.toString(),
                subtitulo = if (stats.solicitudesPendientes > 0) "Pendientes por autorizar" else "Al día",
                icon = Icons.Default.PendingActions,
                iconTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f)
            )

            StatMetricCard(
                titulo = "Multas por Cobrar",
                valor = "S/. ${String.format(Locale.US, "%.2f", stats.totalMontoMultasPendientes)}",
                subtitulo = "${stats.totalMultasPendientesCount} pendiente(s)",
                icon = Icons.Default.MonetizationOn,
                iconTint = if (stats.totalMultasPendientesCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            StatMetricCard(
                titulo = "Historial Devueltos",
                valor = stats.totalDevueltos.toString(),
                subtitulo = "Devoluciones conformes",
                icon = Icons.Default.CheckCircle,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Tarjeta Glass de Acciones de Gestión
        GlassCard(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Acciones de Gestión",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Button(
                    onClick = { viewModel.abrirGestionMultasDialog() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (stats.totalMultasPendientesCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        contentColor = if (stats.totalMultasPendientesCount > 0) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(imageVector = Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Gestión de Multas y Cobros (S/. ${String.format(Locale.US, "%.2f", stats.totalMontoMultasPendientes)})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = { viewModel.abrirReportesDialog() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(imageVector = Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ver Reportes y Métricas UNAMAD",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (usuarioActual?.esAdmin == true) {
                    Button(
                        onClick = { viewModel.abrirGestionUsuariosAdmin() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.ManageAccounts,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Gestión de Personal y Accesos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Tarjeta Glass de Información y Normas
        GlassCard(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(20.dp)
                        .padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Reglamento del Servicio Bibliotecario",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• Plazo general de préstamo domiciliario: 7 días calendario.\n• Los recursos en formato digital están habilitados para visualización sin límite de stock.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
}
