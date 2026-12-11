package com.example.biblioteca.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biblioteca.model.RolUsuario
import com.example.biblioteca.model.Usuario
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

@Composable
fun GestionUsuariosAdminDialog(
    viewModel: BibliotecaViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.adminUsuariosUiState.collectAsState()
    val currentUser by viewModel.usuarioActual.collectAsState()
    var queryInput by remember { mutableStateOf(state.query) }
    var filtroRol by remember { mutableStateOf("TODOS") }
    var usuarioParaEditarEmail by remember { mutableStateOf<Usuario?>(null) }
    var showCrearPersonalDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val personalCount = remember(state.usuarios) {
        state.usuarios.count { it.rol == RolUsuario.ADMIN || it.rol == RolUsuario.BIBLIOTECARIO }
    }
    val estudiantesCount = remember(state.usuarios) {
        state.usuarios.count { it.rol == RolUsuario.ESTUDIANTE }
    }
    val usuariosFiltrados = remember(state.usuarios, filtroRol) {
        when (filtroRol) {
            "PERSONAL" -> state.usuarios.filter { it.rol == RolUsuario.ADMIN || it.rol == RolUsuario.BIBLIOTECARIO }
            "ESTUDIANTES" -> state.usuarios.filter { it.rol == RolUsuario.ESTUDIANTE }
            else -> state.usuarios
        }
    }

    AdminExpandedDialogShell(
        title = "Personal y Accesos",
        subtitle = "${state.usuarios.size} cuenta(s) en el directorio institucional",
        icon = Icons.Default.AdminPanelSettings,
        accentColor = MaterialTheme.colorScheme.primary,
        onDismiss = onDismiss,
        footerInfo = if (state.query.isNotBlank()) "Filtro: \"${state.query}\"" else "Directorio completo"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Primary Staff Creation CTA
            Button(
                onClick = { showCrearPersonalDialog = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Crear Bibliotecario / Admin",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Single-row Search Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = { queryInput = it },
                    placeholder = {
                        Text(
                            text = "Código, nombre o correo...",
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
                        if (queryInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    queryInput = ""
                                    viewModel.buscarUsuariosAdmin("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { viewModel.buscarUsuariosAdmin(queryInput) }
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = { viewModel.buscarUsuariosAdmin(queryInput) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text(
                        text = "Buscar",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Role Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filtroRol == "TODOS",
                    onClick = { filtroRol = "TODOS" },
                    label = { Text("Todos (${state.usuarios.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
                FilterChip(
                    selected = filtroRol == "PERSONAL",
                    onClick = { filtroRol = "PERSONAL" },
                    label = { Text("Personal ($personalCount)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
                FilterChip(
                    selected = filtroRol == "ESTUDIANTES",
                    onClick = { filtroRol = "ESTUDIANTES" },
                    label = { Text("Estudiantes ($estudiantesCount)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }

            if (state.error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = state.error ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 13.sp
                    )
                }
            }

            // Generated Temp Password Banner
            state.ultimoReset?.let { reset ->
                Surface(
                    color = StatusAvailableBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusAvailableText.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Contraseña Temporal Generada",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = StatusAvailableText
                        )
                        Text(
                            text = "${reset.nombreCompleto} (${reset.codigo})",
                            fontSize = 13.sp,
                            color = StatusAvailableText
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = reset.passwordTemporal,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                color = StatusAvailableText
                            )
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Clave temporal", reset.passwordTemporal)
                                    )
                                    Toast.makeText(context, "Clave copiada al portapapeles", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text(
                            text = "Entrega esta clave al usuario; la app le exigirá cambiarla al iniciar sesión.",
                            fontSize = 12.sp,
                            color = StatusAvailableText.copy(alpha = 0.90f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.limpiarUltimoResetAdmin() }) {
                                Text(
                                    text = "Entendido",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusAvailableText
                                )
                            }
                        }
                    }
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(34.dp))
                }
            } else if (usuariosFiltrados.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Sin cuentas encontradas",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Cambia el filtro de rol o ajusta el término de búsqueda.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(usuariosFiltrados, key = { it.id }) { usuario ->
                        val isSelf = usuario.id == currentUser?.id
                        val (rolBg, rolText) = when (usuario.rol) {
                            RolUsuario.ADMIN -> StatusDigitalBg to StatusDigitalText
                            RolUsuario.BIBLIOTECARIO -> StatusLoanBg to StatusLoanText
                            RolUsuario.ESTUDIANTE -> StatusAvailableBg to StatusAvailableText
                        }

                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Header Row: Avatar + Name/Badges + Role Pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = rolBg,
                                        border = BorderStroke(1.dp, rolText.copy(alpha = 0.25f)),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = usuario.iniciales,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Black,
                                                color = rolText
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = usuario.nombreCompleto,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Cód: ${usuario.codigo}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (usuario.googleVinculado) {
                                                Surface(
                                                    color = StatusDigitalBg,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "Google",
                                                        fontSize = 11.sp,
                                                        color = StatusDigitalText,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (usuario.debeCambiarPassword) {
                                                Surface(
                                                    color = StatusOutBg,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "Clave temp.",
                                                        fontSize = 11.sp,
                                                        color = StatusOutText,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        color = rolBg,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = usuario.rol.name,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = rolText,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Details Block: Email & Area/Career
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Email,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = usuario.email.ifBlank { "Sin correo registrado" },
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (usuario.carreraOArea.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (usuario.rol == RolUsuario.ESTUDIANTE) Icons.Default.School else Icons.Default.Work,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = usuario.carreraOArea,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))

                                // Non-wrapping Action Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.restablecerPasswordUsuarioAdmin(usuario.id) },
                                        enabled = !isSelf && !state.isLoading,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isSelf) "Tu cuenta" else "Restablecer clave",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { usuarioParaEditarEmail = usuario },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .height(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Correo",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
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

    usuarioParaEditarEmail?.let { target ->
        AdminEditarEmailSubDialog(
            usuario = target,
            onDismiss = { usuarioParaEditarEmail = null },
            onSave = { nuevoEmail, onSuccess, onError ->
                viewModel.actualizarEmailUsuarioAdmin(target.id, nuevoEmail, onSuccess, onError)
            }
        )
    }

    if (showCrearPersonalDialog) {
        AdminCrearPersonalSubDialog(
            onDismiss = { showCrearPersonalDialog = false },
            onSave = { codigo, password, nombre, apellido, area, telefono, email, rol, onSuccess, onError ->
                viewModel.crearPersonalAdmin(
                    codigo = codigo,
                    password = password,
                    nombre = nombre,
                    apellido = apellido,
                    carreraOArea = area,
                    telefono = telefono,
                    email = email,
                    rol = rol,
                    onSuccess = onSuccess,
                    onError = onError
                )
            }
        )
    }
}

@Composable
private fun AdminCrearPersonalSubDialog(
    onDismiss: () -> Unit,
    onSave: (
        codigo: String,
        password: String,
        nombre: String,
        apellido: String,
        carreraOArea: String,
        telefono: String,
        email: String,
        rol: RolUsuario,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    var rolSeleccionado by remember { mutableStateOf(RolUsuario.BIBLIOTECARIO) }
    var codigoInput by remember { mutableStateOf("") }
    var nombreInput by remember { mutableStateOf("") }
    var apellidoInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var areaInput by remember { mutableStateOf("Atención en Sala y Circulación") }
    var telefonoInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val defaultAreaBiblio = "Atención en Sala y Circulación"
    val defaultAreaAdmin = "Dirección de Biblioteca Central UNAMAD"

    AdminFormSubDialogShell(
        title = "Crear Cuenta de Personal",
        subtitle = "Registra un nuevo bibliotecario o administrador",
        onDismiss = onDismiss,
        dismissEnabled = !isSaving,
        actions = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    isSaving = true
                    errorMsg = null
                    onSave(
                        codigoInput,
                        passwordInput,
                        nombreInput,
                        apellidoInput,
                        areaInput,
                        telefonoInput,
                        emailInput,
                        rolSeleccionado,
                        { isSaving = false; onDismiss() },
                        { err -> isSaving = false; errorMsg = err }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = if (isSaving) "Creando..." else "Crear Cuenta",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Rol institucional *",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = rolSeleccionado == RolUsuario.BIBLIOTECARIO,
                    onClick = {
                        rolSeleccionado = RolUsuario.BIBLIOTECARIO
                        if (areaInput.isBlank() || areaInput == defaultAreaAdmin) {
                            areaInput = defaultAreaBiblio
                        }
                        errorMsg = null
                    },
                    label = { Text("Bibliotecario", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = rolSeleccionado == RolUsuario.ADMIN,
                    onClick = {
                        rolSeleccionado = RolUsuario.ADMIN
                        if (areaInput.isBlank() || areaInput == defaultAreaBiblio) {
                            areaInput = defaultAreaAdmin
                        }
                        errorMsg = null
                    },
                    label = { Text("Administrador", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = codigoInput,
                onValueChange = { codigoInput = it; errorMsg = null },
                label = { Text("Código de personal *") },
                placeholder = { Text("Ej: BIBLIO-02") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nombreInput,
                    onValueChange = { nombreInput = it; errorMsg = null },
                    label = { Text("Primer nombre *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = apellidoInput,
                    onValueChange = { apellidoInput = it; errorMsg = null },
                    label = { Text("Primer apellido *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it; errorMsg = null },
                label = { Text("Correo electrónico *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = areaInput,
                onValueChange = { areaInput = it; errorMsg = null },
                label = { Text("Área / Cargo *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = telefonoInput,
                onValueChange = { telefonoInput = it.filter { ch -> ch.isDigit() }.take(15); errorMsg = null },
                label = { Text("Teléfono (opcional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it; errorMsg = null },
                label = { Text("Contraseña inicial *") },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Ocultar" else "Mostrar"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AdminEditarEmailSubDialog(
    usuario: Usuario,
    onDismiss: () -> Unit,
    onSave: (nuevoEmail: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    var emailInput by remember { mutableStateOf(usuario.email) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AdminFormSubDialogShell(
        title = "Editar Correo",
        subtitle = "${usuario.nombreCompleto} (${usuario.codigo})",
        onDismiss = onDismiss,
        dismissEnabled = !isSaving,
        actions = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    isSaving = true
                    errorMsg = null
                    onSave(
                        emailInput,
                        { isSaving = false; onDismiss() },
                        { err -> isSaving = false; errorMsg = err }
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = if (isSaving) "Guardando..." else "Guardar",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it; errorMsg = null },
                label = { Text("Nuevo Correo Electrónico") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
