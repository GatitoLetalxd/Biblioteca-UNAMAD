package com.example.biblioteca.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biblioteca.model.EstadoMulta
import com.example.biblioteca.model.Multa
import com.example.biblioteca.ui.components.AdminExpandedDialogShell
import com.example.biblioteca.ui.components.AdminFormSubDialogShell
import com.example.biblioteca.ui.components.GlassCard
import com.example.biblioteca.ui.theme.StatusAvailableBg
import com.example.biblioteca.ui.theme.StatusAvailableText
import com.example.biblioteca.ui.theme.StatusDigitalBg
import com.example.biblioteca.ui.theme.StatusDigitalText
import com.example.biblioteca.ui.theme.StatusLoanBg
import com.example.biblioteca.ui.theme.StatusLoanText
import com.example.biblioteca.ui.theme.StatusOutBg
import com.example.biblioteca.ui.theme.StatusOutText
import com.example.biblioteca.ui.viewmodel.BibliotecaViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GestionMultasDialog(
    viewModel: BibliotecaViewModel,
    onDismiss: () -> Unit
) {
    val multasUiState by viewModel.multasUiState.collectAsState()
    var tabSeleccionada by remember { mutableIntStateOf(0) }
    var filtroQuery by remember { mutableStateOf("") }
    var multaParaCondonar by remember { mutableStateOf<Multa?>(null) }

    val pagadas = remember(multasUiState.historialMultas) {
        multasUiState.historialMultas.filter { it.estado == EstadoMulta.PAGADA }
    }
    val condonadas = remember(multasUiState.historialMultas) {
        multasUiState.historialMultas.filter { it.estado == EstadoMulta.CONDONADA }
    }
    val totalRecaudado = remember(pagadas) { pagadas.sumOf { it.montoTotal } }
    val totalCondonado = remember(condonadas) { condonadas.sumOf { it.montoTotal } }

    val listaTab = if (tabSeleccionada == 0) multasUiState.multasPendientes else multasUiState.historialMultas
    val listaMostrar = remember(listaTab, filtroQuery) {
        val q = filtroQuery.trim()
        if (q.isEmpty()) {
            listaTab
        } else {
            listaTab.filter { multa ->
                multa.nombreEstudiante.contains(q, ignoreCase = true) ||
                    multa.codigoEstudiante.contains(q, ignoreCase = true) ||
                    multa.tituloLibro.contains(q, ignoreCase = true)
            }
        }
    }
    val hayMultasRegistradas = multasUiState.multasPendientes.isNotEmpty() || multasUiState.historialMultas.isNotEmpty()

    AdminExpandedDialogShell(
        title = "Control de Multas y Deudas",
        subtitle = "Seguimiento de cobros, mora e historial financiero",
        icon = Icons.Default.MonetizationOn,
        accentColor = MaterialTheme.colorScheme.secondary,
        onDismiss = onDismiss,
        footerInfo = "${multasUiState.multasPendientes.size} pendiente(s) • ${multasUiState.historialMultas.size} en historial"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Financial Card: Monto Total por Cobrar
            Surface(
                color = StatusLoanBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StatusLoanText.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monto Total por Cobrar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusLoanText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "S/. ${String.format(Locale.US, "%.2f", multasUiState.totalMontoPendiente)}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = StatusLoanText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "${multasUiState.multasPendientes.size} pendiente(s)",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Secondary Financial Summary: Recaudado & Condonado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusAvailableBg,
                    border = BorderStroke(1.dp, StatusAvailableText.copy(alpha = 0.30f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Recaudado",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusAvailableText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "S/. ${String.format(Locale.US, "%.2f", totalRecaudado)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = StatusAvailableText,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "${pagadas.size} pagada(s)",
                            fontSize = 11.sp,
                            color = StatusAvailableText.copy(alpha = 0.85f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusDigitalBg,
                    border = BorderStroke(1.dp, StatusDigitalText.copy(alpha = 0.30f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Condonado",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusDigitalText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "S/. ${String.format(Locale.US, "%.2f", totalCondonado)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = StatusDigitalText,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "${condonadas.size} exonerada(s)",
                            fontSize = 11.sp,
                            color = StatusDigitalText.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Segmented Pill Tab Switcher (Pendientes vs Historial)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to "Pendientes (${multasUiState.multasPendientes.size})",
                        1 to "Historial (${multasUiState.historialMultas.size})"
                    ).forEach { (idx, label) ->
                        val selected = tabSeleccionada == idx
                        Surface(
                            onClick = { tabSeleccionada = idx },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Local Search Filter
            if (hayMultasRegistradas) {
                OutlinedTextField(
                    value = filtroQuery,
                    onValueChange = { filtroQuery = it },
                    placeholder = {
                        Text(
                            text = "Buscar por estudiante, código o libro...",
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (filtroQuery.isNotEmpty()) {
                            IconButton(onClick = { filtroQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (listaMostrar.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = when {
                                filtroQuery.isNotBlank() && listaTab.isNotEmpty() -> "Sin coincidencias para \"$filtroQuery\""
                                tabSeleccionada == 0 -> "No hay multas pendientes"
                                else -> "Sin historial de multas"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                filtroQuery.isNotBlank() && listaTab.isNotEmpty() ->
                                    "Prueba con otro nombre, código universitario o título de libro."
                                tabSeleccionada == 0 ->
                                    "Los estudiantes se encuentran al día con sus préstamos y entregas."
                                else ->
                                    "Aquí se registrarán los pagos y condonaciones efectuados."
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    items(listaMostrar, key = { it.id }) { multa ->
                        MultaCard(
                            multa = multa,
                            onCobrar = { viewModel.cobrarMulta(multa) },
                            onCondonar = { multaParaCondonar = multa }
                        )
                    }
                }
            }
        }
    }

    multaParaCondonar?.let { target ->
        CondonarMultaSubDialog(
            multa = target,
            onDismiss = { multaParaCondonar = null },
            onConfirmar = { motivo ->
                viewModel.condonarMulta(target, motivo)
                multaParaCondonar = null
            }
        )
    }
}

@Composable
private fun CondonarMultaSubDialog(
    multa: Multa,
    onDismiss: () -> Unit,
    onConfirmar: (motivo: String) -> Unit
) {
    var motivo by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val motivosRapidos = listOf(
        "Resolución de Dirección",
        "Error administrativo en fecha",
        "Justificación médica / académica"
    )

    AdminFormSubDialogShell(
        title = "Condonar Multa",
        subtitle = "Registra el motivo oficial de exoneración",
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    val clean = motivo.trim()
                    if (clean.length < 4) {
                        errorMsg = "Ingresa un motivo válido de al menos 4 caracteres"
                        return@Button
                    }
                    onConfirmar(clean)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Confirmar Condonación", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = multa.tituloLibro,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${multa.nombreEstudiante} (${multa.codigoEstudiante})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Monto a condonar: S/. ${String.format(Locale.US, "%.2f", multa.montoTotal)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Selecciona o escribe el motivo obligatorio:",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                motivosRapidos.forEach { opcion ->
                    FilterChip(
                        selected = motivo == opcion,
                        onClick = { motivo = opcion; errorMsg = null },
                        label = { Text(opcion, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = motivo,
                onValueChange = { motivo = it; errorMsg = null },
                label = { Text("Motivo o resolución *") },
                placeholder = { Text("Mínimo 4 caracteres...") },
                shape = RoundedCornerShape(12.dp),
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun MultaCard(
    multa: Multa,
    onCobrar: () -> Unit,
    onCondonar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val fechaGeneracionStr = dateFormat.format(Date(multa.fechaGeneracion))
    val fechaPagoStr = multa.fechaPago?.let { dateFormat.format(Date(it)) }
    val isPendiente = multa.estado == EstadoMulta.PENDIENTE

    val (statusBg, statusText, borderColor) = when (multa.estado) {
        EstadoMulta.PENDIENTE -> Triple(StatusOutBg, StatusOutText, StatusOutText.copy(alpha = 0.45f))
        EstadoMulta.PAGADA -> Triple(StatusAvailableBg, StatusAvailableText, StatusAvailableText.copy(alpha = 0.35f))
        EstadoMulta.CONDONADA -> Triple(StatusDigitalBg, StatusDigitalText, StatusDigitalText.copy(alpha = 0.30f))
    }

    GlassCard(
        shape = RoundedCornerShape(16.dp),
        borderColorOverride = borderColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Book Title + Prominent Amount Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = multa.tituloLibro,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusBg
                ) {
                    Text(
                        text = "S/. ${String.format(Locale.US, "%.2f", multa.montoTotal)}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = statusText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Reader Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = multa.nombreEstudiante,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = multa.codigoEstudiante,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Badges Row: Mora + Estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusLoanBg
                ) {
                    Text(
                        text = "${multa.diasRetraso} día(s) de mora",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusLoanText,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg
                ) {
                    Text(
                        text = multa.estado.etiqueta,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusText,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Date Row
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Generada: $fechaGeneracionStr",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (fechaPagoStr != null) {
                        Text(
                            text = "Resuelta: $fechaPagoStr",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Observations Box
            if (multa.observaciones.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Observación: ${multa.observaciones}",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Action Buttons for Pending Fines
            if (isPendiente) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCondonar,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = "Condonar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = onCobrar,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Paid,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cobrar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
