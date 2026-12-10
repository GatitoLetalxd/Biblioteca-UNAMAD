package com.example.biblioteca.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biblioteca.R
import com.example.biblioteca.ui.components.AuroraAppBackground
import com.example.biblioteca.ui.components.BibliotecaBrandLogo
import com.example.biblioteca.ui.components.BrandLogoStyle
import com.example.biblioteca.ui.components.ConnectivityStatusBanner
import com.example.biblioteca.ui.dialogs.CambiarPasswordDialog
import com.example.biblioteca.ui.dialogs.DigitalViewerDialog
import com.example.biblioteca.ui.dialogs.GestionMultasDialog
import com.example.biblioteca.ui.dialogs.GestionUsuariosAdminDialog
import com.example.biblioteca.ui.dialogs.NuevoPrestamoDialog
import com.example.biblioteca.ui.dialogs.RechazoSolicitudDialog
import com.example.biblioteca.ui.dialogs.RecuperarPasswordDialog
import com.example.biblioteca.ui.dialogs.RegistroLibroDialog
import com.example.biblioteca.ui.dialogs.ReportesDialog
import com.example.biblioteca.ui.dialogs.SolicitarPrestamoDialog
import com.example.biblioteca.ui.screens.CatalogoScreen
import com.example.biblioteca.ui.screens.DashboardScreen
import com.example.biblioteca.ui.screens.GestionSolicitudesScreen
import com.example.biblioteca.ui.screens.LoginScreen
import com.example.biblioteca.ui.screens.PerfilEstudianteScreen
import com.example.biblioteca.ui.screens.PrestamosScreen
import com.example.biblioteca.ui.screens.RegistroEstudianteScreen
import com.example.biblioteca.ui.theme.LocalIsDarkTheme

import com.example.biblioteca.ui.viewmodel.BibliotecaViewModel

enum class AppDestination(val route: String, val title: String, val icon: ImageVector) {
    CATALOGO("catalogo", "Catálogo", Icons.AutoMirrored.Filled.MenuBook),
    SOLICITUDES("solicitudes", "Solicitudes", Icons.Default.PendingActions),
    PRESTAMOS("prestamos", "Préstamos", Icons.Default.SwapHoriz),
    DASHBOARD("dashboard", "Dashboard", Icons.Default.Dashboard),
    PERFIL("perfil", "Mi Perfil", Icons.Default.Person);
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibliotecaApp(
    viewModel: BibliotecaViewModel,
    modifier: Modifier = Modifier
) {
    val usuarioActual by viewModel.usuarioActual.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Estados observados desde el ViewModel
    val mensajeNotificacion by viewModel.mensajeNotificacion.collectAsState()
    val isLibroDialogOpen by viewModel.isLibroDialogOpen.collectAsState()
    val libroAEditar by viewModel.libroAEditar.collectAsState()
    val isPrestamoDialogOpen by viewModel.isPrestamoDialogOpen.collectAsState()
    val libroSeleccionadoParaPrestamo by viewModel.libroSeleccionadoParaPrestamo.collectAsState()
    val libroSeleccionadoParaVisor by viewModel.libroSeleccionadoParaVisor.collectAsState()
    val todosLosLibros by viewModel.todosLosLibros.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isSincronizando by viewModel.isSincronizando.collectAsState()
    val haptic = LocalHapticFeedback.current

    // Estados de Solicitudes (Fase 2)
    val totalPendientes by viewModel.totalSolicitudesPendientes.collectAsState()
    val libroParaSolicitar by viewModel.libroParaSolicitar.collectAsState()
    val solicitudParaRechazar by viewModel.solicitudParaRechazar.collectAsState()

    // Estados de Multas (Fase 3)
    val isGestionMultasDialogOpen by viewModel.isGestionMultasDialogOpen.collectAsState()

    // Estados de Reportes (Fase 4)
    val isReportesDialogOpen by viewModel.isReportesDialogOpen.collectAsState()

    // Recuperación de contraseña, onboarding Google y administración de usuarios
    val recuperarPasswordState by viewModel.recuperarPasswordUiState.collectAsState()
    val registroState by viewModel.registroUiState.collectAsState()
    val adminUsuariosState by viewModel.adminUsuariosUiState.collectAsState()


    // Mostrar Notificaciones tipo Snackbar
    LaunchedEffect(mensajeNotificacion) {
        mensajeNotificacion?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.limpiarMensaje()
        }
    }

    var showRegistroScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(usuarioActual) {
        if (usuarioActual != null) {
            showRegistroScreen = false
        }
    }

    LaunchedEffect(registroState.googleIdToken) {
        if (registroState.googleIdToken != null) {
            showRegistroScreen = true
        }
    }

    // SI NO HAY USUARIO AUTENTICADO -> MOSTRAR PANTALLA DE LOGIN O REGISTRO
    if (usuarioActual == null) {
        if (showRegistroScreen) {
            RegistroEstudianteScreen(
                viewModel = viewModel,
                onNavigateToLogin = { showRegistroScreen = false },
                modifier = modifier
            )
        } else {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegistro = { showRegistroScreen = true },
                modifier = modifier
            )
        }

        if (recuperarPasswordState.isOpen) {
            RecuperarPasswordDialog(
                viewModel = viewModel,
                onDismiss = { viewModel.cerrarRecuperarPassword() }
            )
        }
        return
    }

    val usuario = usuarioActual!!
    val esBibliotecario = usuario.esBibliotecario

    // Destinos según el rol activo
    val destinations = remember(esBibliotecario) {
        if (esBibliotecario) {
            listOf(
                AppDestination.CATALOGO,
                AppDestination.SOLICITUDES,
                AppDestination.PRESTAMOS,
                AppDestination.DASHBOARD,
                AppDestination.PERFIL
            )
        } else {
            listOf(
                AppDestination.CATALOGO,
                AppDestination.PRESTAMOS,
                AppDestination.PERFIL
            )
        }
    }

    var currentDestination by rememberSaveable(
        esBibliotecario,
        stateSaver = Saver(
            save = { it.name },
            restore = { runCatching { AppDestination.valueOf(it) }.getOrDefault(AppDestination.CATALOGO) }
        )
    ) {
        mutableStateOf(AppDestination.CATALOGO)
    }

    val isDark = LocalIsDarkTheme.current

    AuroraAppBackground(modifier = modifier) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BibliotecaBrandLogo(
                                    size = 38.dp,
                                    style = BrandLogoStyle.Compact,
                                    contentDescription = "Logo UNAMAD"
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = when (currentDestination) {
                                            AppDestination.CATALOGO -> "Catálogo Bibliográfico"
                                            AppDestination.SOLICITUDES -> "Gestión de Solicitudes"
                                            AppDestination.PRESTAMOS -> if (esBibliotecario) "Gestión de Préstamos" else "Mis Préstamos"
                                            AppDestination.DASHBOARD -> "Panel Institucional UNAMAD"
                                            AppDestination.PERFIL -> if (esBibliotecario) "Mi Perfil Institucional" else "Mi Carnet de Lector"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (esBibliotecario) "Portal de Administración" else "Portal del Estudiante",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            // Chip con Nombre y Rol del Usuario
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable {
                                        currentDestination = AppDestination.PERFIL
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (esBibliotecario) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (esBibliotecario) Icons.Default.AdminPanelSettings else Icons.Default.School,
                                                contentDescription = null,
                                                tint = if (esBibliotecario) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = usuario.nombre.split(" ").firstOrNull() ?: usuario.nombre,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Botón para sincronizar catálogo con el servidor VPS
                            IconButton(onClick = { viewModel.sincronizarConServidor() }) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sincronizar con Servidor",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.76f else 0.86f),
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
            },
            bottomBar = {
                val dockBg = if (isDark) {
                    listOf(
                        Color(0xFF162238).copy(alpha = 0.86f),
                        Color(0xFF0E1729).copy(alpha = 0.92f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color(0xFFF3F8F6).copy(alpha = 0.88f)
                    )
                }
                val dockBorder = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.18f),
                        Color(0xFF60A5FA).copy(alpha = 0.12f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.95f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(colors = dockBg))
                            .border(BorderStroke(1.dp, Brush.linearGradient(colors = dockBorder)), RoundedCornerShape(24.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { destination ->
                            val isSelected = currentDestination == destination
                            val itemColor = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        if (!isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentDestination = destination
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (destination == AppDestination.SOLICITUDES && totalPendientes > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(
                                                        text = "$totalPendientes",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = destination.icon,
                                                contentDescription = destination.title,
                                                tint = itemColor,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = destination.title,
                                            tint = itemColor,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = destination.title,
                                        color = itemColor,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = if (destinations.size > 3) 10.sp else 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Banner de Estado de Conectividad (Online / Offline / Sincronizando)
            ConnectivityStatusBanner(
                isOnline = isOnline,
                isSyncing = isSincronizando,
                onRetrySync = { viewModel.sincronizarConServidor() }
            )

            // Contenido con Transición Animada entre Pestañas
            AnimatedContent(
                targetState = currentDestination,
                transitionSpec = {
                    if (targetState.ordinal > initialState.ordinal) {
                        (slideInHorizontally { width -> width / 3 } + fadeIn())
                            .togetherWith(slideOutHorizontally { width -> -width / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { width -> -width / 3 } + fadeIn())
                            .togetherWith(slideOutHorizontally { width -> width / 3 } + fadeOut())
                    }
                },
                label = "navigation_tab_transition",
                modifier = Modifier.weight(1f)
            ) { destination ->
                when (destination) {
                    AppDestination.CATALOGO -> {
                        CatalogoScreen(viewModel = viewModel)
                    }
                    AppDestination.SOLICITUDES -> {
                        GestionSolicitudesScreen(viewModel = viewModel)
                    }
                    AppDestination.PRESTAMOS -> {
                        PrestamosScreen(viewModel = viewModel)
                    }
                    AppDestination.DASHBOARD -> {
                        DashboardScreen(viewModel = viewModel)
                    }
                    AppDestination.PERFIL -> {
                        PerfilEstudianteScreen(
                            viewModel = viewModel,
                            onNavigateToCatalogo = { currentDestination = AppDestination.CATALOGO }
                        )
                    }
                }
            }
        }


        // Diálogo para Solicitar Préstamo (Estudiante)
        libroParaSolicitar?.let { libro ->
            SolicitarPrestamoDialog(
                libro = libro,
                estudiante = usuario,
                onDismiss = { viewModel.cerrarDialogoSolicitudEstudiante() },
                onConfirmar = { libroId, dias, notas ->
                    viewModel.enviarSolicitudPrestamo(libroId, dias, notas)
                }
            )
        }

        // Diálogo para Rechazar Solicitud con Motivo (Bibliotecario)
        solicitudParaRechazar?.let { solicitud ->
            RechazoSolicitudDialog(
                solicitud = solicitud,
                onDismiss = { viewModel.cerrarDialogoRechazo() },
                onConfirmarRechazo = { motivo ->
                    viewModel.confirmarRechazoSolicitud(solicitud.id, motivo)
                }
            )
        }

        // Diálogo modal para Registrar / Editar Libro (solo bibliotecarios)
        if (isLibroDialogOpen && esBibliotecario) {
            RegistroLibroDialog(
                libroParaEditar = libroAEditar,
                onDismiss = { viewModel.cerrarDialogoLibro() },
                onGuardar = { libro -> viewModel.guardarLibro(libro) }
            )
        }

        // Diálogo de Nuevo Préstamo manual (solo bibliotecarios)
        if (isPrestamoDialogOpen && esBibliotecario) {
            NuevoPrestamoDialog(
                libroPreseleccionado = libroSeleccionadoParaPrestamo,
                librosDisponibles = todosLosLibros,
                onDismiss = { viewModel.cerrarDialogoPrestamo() },
                onRegistrar = { libroId, nombre, codigo, carrera, telefono, dias, notas ->
                    viewModel.registrarPrestamo(
                        libroId = libroId,
                        nombreLector = nombre,
                        codigoLector = codigo,
                        carreraOArea = carrera,
                        telefonoLector = telefono,
                        diasPrestamo = dias,
                        notas = notas
                    )
                }
            )
        }

        // Visor digital de PDF (accesible para estudiantes y bibliotecarios)
        libroSeleccionadoParaVisor?.let { libroDigital ->
            DigitalViewerDialog(
                libro = libroDigital,
                onDismiss = { viewModel.cerrarVisorDigital() }
            )
        }

        // Diálogo de Gestión de Multas y Cobros (solo bibliotecarios - Fase 3)
        if (isGestionMultasDialogOpen && esBibliotecario) {
            GestionMultasDialog(
                viewModel = viewModel,
                onDismiss = { viewModel.cerrarGestionMultasDialog() }
            )
        }

        // Diálogo de Reportes y Métricas UNAMAD (solo bibliotecarios - Fase 4)
        if (isReportesDialogOpen && esBibliotecario) {
            ReportesDialog(
                viewModel = viewModel,
                onDismiss = { viewModel.cerrarReportesDialog() }
            )
        }

        // Panel Exclusivo Admin: Restablecimiento de claves y corrección de correos
        if (adminUsuariosState.isOpen && usuario.esAdmin) {
            GestionUsuariosAdminDialog(
                viewModel = viewModel,
                onDismiss = { viewModel.cerrarGestionUsuariosAdmin() }
            )
        }

        // Diálogo obligatorio de cambio de contraseña tras reset temporal por Administrador
        if (usuario.debeCambiarPassword) {
            CambiarPasswordDialog(
                isObligatorio = true,
                googleVinculado = usuario.googleVinculado,
                onDismiss = {},
                onCerrarSesion = { viewModel.cerrarSesion() },
                onConfirm = { passwordActual, nuevaPassword, onSuccess, onError ->
                    viewModel.cambiarPasswordActual(passwordActual, nuevaPassword, onSuccess, onError)
                }
            )
        }
        }
    }
}
