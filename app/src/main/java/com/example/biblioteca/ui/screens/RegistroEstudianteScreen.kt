package com.example.biblioteca.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biblioteca.R
import com.example.biblioteca.ui.components.BibliotecaBrandLogo
import com.example.biblioteca.ui.components.BrandLogoStyle
import com.example.biblioteca.ui.components.GlassCard
import com.example.biblioteca.ui.components.backgroundBlurIfSupported
import com.example.biblioteca.ui.theme.LocalIsDarkTheme
import com.example.biblioteca.ui.theme.StatusAvailableBg
import com.example.biblioteca.ui.theme.StatusAvailableText
import com.example.biblioteca.ui.viewmodel.BibliotecaViewModel

val CARRERAS_OFICIALES_UNAMAD = listOf(
    "Ingeniería de Sistemas e Informática",
    "Ingeniería Forestal y Medio Ambiente",
    "Ingeniería Agroindustrial",
    "Medicina Veterinaria y Zootecnia",
    "Ecoturismo",
    "Enfermería",
    "Educación: Especialidad Matemática y Computación",
    "Educación: Especialidad Inicial y Especial",
    "Educación: Especialidad Primaria e Informática",
    "Administración y Negocios Internacionales",
    "Contabilidad y Finanzas",
    "Derecho y Ciencias Políticas"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistroEstudianteScreen(
    viewModel: BibliotecaViewModel,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.registroUiState.collectAsState()
    var expandedDropdown by remember { mutableStateOf(false) }
    val isGoogleOnboarding = state.googleIdToken != null
    val isDark = LocalIsDarkTheme.current
    val glassFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
    )

    BackHandler(enabled = !state.isLoading) {
        if (isGoogleOnboarding) viewModel.cancelarOnboardingGoogle()
        onNavigateToLogin()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.bg_login_library),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .backgroundBlurIfSupported(6.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF050A14).copy(alpha = 0.62f),
                                Color(0xFF06111C).copy(alpha = 0.78f),
                                Color(0xFF050912).copy(alpha = 0.90f)
                            )
                        } else {
                            listOf(
                                Color(0xFF082420).copy(alpha = 0.58f),
                                Color(0xFF0A1F28).copy(alpha = 0.68f),
                                Color(0xFF07131B).copy(alpha = 0.82f)
                            )
                        }
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Escudo oficial de la UNAMAD en medallón Glass
            BibliotecaBrandLogo(
                size = 84.dp,
                style = BrandLogoStyle.Hero,
                contentDescription = "Logo Oficial UNAMAD"
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "REGISTRO DE ESTUDIANTE",
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                letterSpacing = 1.sp,
                color = Color.White
            )

            Text(
                text = "Universidad Nacional Amazónica de Madre de Dios",
                fontSize = 12.sp,
                color = Color(0xFFD1E5E0),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Tarjeta Glassmorphism con el formulario
            GlassCard(
                overImage = true,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isGoogleOnboarding) "Completa tu Perfil Académico" else "Crea tu Cuenta Institucional",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Accede al repositorio digital y solicita préstamos físicos",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (isGoogleOnboarding) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusAvailableBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = StatusAvailableText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Cuenta Google verificada (${state.email}). Solo faltan tus datos universitarios.",
                                    color = StatusAvailableText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Alerta de error si existe
                    if (state.error != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.error!!,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 1. Código de estudiante (8 dígitos)
                    OutlinedTextField(
                        value = state.codigo,
                        onValueChange = { viewModel.onRegistroCodigoChange(it) },
                        label = { Text("Código de Estudiante (8 dígitos)") },
                        placeholder = { Text("Ej: 20240999") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // 2. Correo electrónico real (para recuperación OTP o cuenta Google)
                    OutlinedTextField(
                        value = state.email,
                        onValueChange = { viewModel.onRegistroEmailChange(it) },
                        enabled = !isGoogleOnboarding,
                        label = { Text("Correo Electrónico") },
                        placeholder = { Text("Ej: rmontufarm@unamad.edu.pe o tu correo") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isGoogleOnboarding) {
                        Spacer(modifier = Modifier.height(8.dp))

                        // 3. Contraseña
                        OutlinedTextField(
                            value = state.password,
                            onValueChange = { viewModel.onRegistroPasswordChange(it) },
                            label = { Text("Contraseña (mínimo 6 caracteres)") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                IconButton(onClick = { viewModel.onToggleRegistroPasswordVisibility() }) {
                                    Icon(
                                        imageVector = if (state.passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (state.passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 3. Primer Nombre y Primer Apellido en dos columnas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.nombre,
                            onValueChange = { viewModel.onRegistroNombreChange(it) },
                            label = { Text("Primer Nombre") },
                            placeholder = { Text("Ej: Carlos") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassFieldColors,
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = state.apellido,
                            onValueChange = { viewModel.onRegistroApellidoChange(it) },
                            label = { Text("Primer Apellido") },
                            placeholder = { Text("Ej: Quispe") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassFieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 4. Selector de Carrera Oficial UNAMAD
                    ExposedDropdownMenuBox(
                        expanded = expandedDropdown,
                        onExpandedChange = { expandedDropdown = !expandedDropdown },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = state.carrera,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Carrera Profesional") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = glassFieldColors,
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )

                        ExposedDropdownMenu(
                            expanded = expandedDropdown,
                            onDismissRequest = { expandedDropdown = false }
                        ) {
                            CARRERAS_OFICIALES_UNAMAD.forEach { carrera ->
                                DropdownMenuItem(
                                    text = { Text(carrera, fontSize = 12.sp) },
                                    onClick = {
                                        viewModel.onRegistroCarreraChange(carrera)
                                        expandedDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 5. Teléfono de contacto
                    OutlinedTextField(
                        value = state.telefono,
                        onValueChange = { viewModel.onRegistroTelefonoChange(it) },
                        label = { Text("Teléfono de Contacto") },
                        placeholder = { Text("Ej: 982123456") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Botón de registro
                    Button(
                        onClick = { viewModel.registrarEstudiante(onSuccess = {}) },
                        enabled = !state.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (isGoogleOnboarding) "COMPLETAR REGISTRO" else "REGISTRARME E INGRESAR",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Enlace volver al login
                    TextButton(onClick = {
                        if (isGoogleOnboarding) viewModel.cancelarOnboardingGoogle()
                        onNavigateToLogin()
                    }) {
                        Text(
                            text = if (isGoogleOnboarding) "Cancelar y volver al inicio de sesión" else "¿Ya tienes cuenta institucional? Inicia sesión",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
