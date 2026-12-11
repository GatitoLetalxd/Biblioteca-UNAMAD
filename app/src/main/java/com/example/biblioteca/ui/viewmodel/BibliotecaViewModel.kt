package com.example.biblioteca.ui.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.biblioteca.data.remote.RealtimeEventClient
import com.example.biblioteca.data.remote.RealtimeScope
import com.example.biblioteca.data.remote.dto.AdminResetPasswordResponseData
import com.example.biblioteca.data.repository.BibliotecaRepository
import com.example.biblioteca.model.BibliotecaStats
import com.example.biblioteca.model.EstadoMulta
import com.example.biblioteca.model.EstadoPrestamo
import com.example.biblioteca.model.EstadoSolicitud
import com.example.biblioteca.model.FormatoLibro
import com.example.biblioteca.model.Libro
import com.example.biblioteca.model.Multa
import com.example.biblioteca.model.Prestamo
import com.example.biblioteca.model.ReporteInstitucional
import com.example.biblioteca.model.RolUsuario
import com.example.biblioteca.model.SolicitudPrestamo
import com.example.biblioteca.model.Usuario
import com.example.biblioteca.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val codigo: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val passwordVisible: Boolean = false
)

data class RegistroUiState(
    val codigo: String = "",
    val email: String = "",
    val password: String = "",
    val nombre: String = "",
    val apellido: String = "",
    val carrera: String = "Ingeniería de Sistemas e Informática",
    val telefono: String = "",
    val googleIdToken: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val passwordVisible: Boolean = false
)

data class RecuperarPasswordUiState(
    val isOpen: Boolean = false,
    val paso: Int = 1, // 1: solicitar código, 2: ingresar OTP y nueva contraseña
    val identificador: String = "",
    val correoEnmascarado: String? = null,
    val expiraEnMinutos: Int = 15,
    val codigoOtp: String = "",
    val nuevaPassword: String = "",
    val confirmarPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

data class AdminUsuariosUiState(
    val isOpen: Boolean = false,
    val query: String = "",
    val usuarios: List<Usuario> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val ultimoReset: AdminResetPasswordResponseData? = null
)

enum class OrdenamientoCatalogo(val label: String) {
    TITULO_ASC("Título (A-Z)"),
    DISPONIBILIDAD_DESC("Mayor disponibilidad"),
    RECIENTES("Novedades / Recientes"),
    DIGITAL_PRIMERO("Digitales primero"),
    FISICO_PRIMERO("Físicos primero")
}

data class CatalogoUiState(
    val query: String = "",
    val categoriaSeleccionada: String? = null,
    val formatoSeleccionado: FormatoLibro? = null,
    val soloDisponibles: Boolean = false,
    val ordenamiento: OrdenamientoCatalogo = OrdenamientoCatalogo.TITULO_ASC,
    val libros: List<Libro> = emptyList(),
    val categorias: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false
)

data class PrestamosUiState(
    val pestanaSeleccionada: Int = 0, // 0: Activos, 1: Historial / Devueltos
    val query: String = "",
    val prestamosActivos: List<Prestamo> = emptyList(),
    val historialDevueltos: List<Prestamo> = emptyList(),
    val totalVencidos: Int = 0
)

data class SolicitudesUiState(
    val pestanaSeleccionada: Int = 0, // 0: Pendientes, 1: Historial (Aprobadas / Rechazadas)
    val query: String = "",
    val solicitudesPendientes: List<SolicitudPrestamo> = emptyList(),
    val historialSolicitudes: List<SolicitudPrestamo> = emptyList(),
    val totalPendientes: Int = 0
)

data class MultasUiState(
    val multasPendientes: List<Multa> = emptyList(),
    val historialMultas: List<Multa> = emptyList(),
    val totalMontoPendiente: Double = 0.0
)

class BibliotecaViewModel(
    private val repository: BibliotecaRepository
) : ViewModel() {

    // -------------------------------------------------------------------------
    // AUTENTICACIÓN Y SESIÓN
    // -------------------------------------------------------------------------
    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual.asStateFlow()

    private val _loginUiState = MutableStateFlow(LoginUiState())
    val loginUiState: StateFlow<LoginUiState> = _loginUiState.asStateFlow()

    private val _registroUiState = MutableStateFlow(RegistroUiState())
    val registroUiState: StateFlow<RegistroUiState> = _registroUiState.asStateFlow()

    private val _recuperarPasswordUiState = MutableStateFlow(RecuperarPasswordUiState())
    val recuperarPasswordUiState: StateFlow<RecuperarPasswordUiState> = _recuperarPasswordUiState.asStateFlow()

    private val _adminUsuariosUiState = MutableStateFlow(AdminUsuariosUiState())
    val adminUsuariosUiState: StateFlow<AdminUsuariosUiState> = _adminUsuariosUiState.asStateFlow()

    private val _isGoogleLoading = MutableStateFlow(false)
    val isGoogleLoading: StateFlow<Boolean> = _isGoogleLoading.asStateFlow()

    // Control de Tema (Claro / Oscuro / Sistema)
    private val _themeMode = MutableStateFlow(repository.obtenerThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val realtimeClient = RealtimeEventClient()
    private val _isAppInForeground = MutableStateFlow(true)
    @Volatile
    private var lastForegroundSyncMs: Long = 0L

    fun cambiarThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        repository.guardarThemeMode(mode)
    }

    init {
        lastForegroundSyncMs = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            val synced = repository.verificarYPrecargarDatos()
            _isOnline.value = synced
            // Recuperar sesión activa si ya existía
            val sesion = repository.obtenerUsuarioActual()
            _usuarioActual.value = sesion
            if (synced && sesion != null) {
                repository.sincronizarDatosOperativos(sesion)
                lastForegroundSyncMs = System.currentTimeMillis()
            }
        }
        observarTiempoReal()
    }

    private fun observarTiempoReal() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(_usuarioActual, _isAppInForeground) { user, inForeground ->
                if (inForeground) user else null
            }
                .distinctUntilChangedBy { it?.id }
                .collectLatest { activeUser ->
                    if (activeUser == null) return@collectLatest
                    var lastHandledMs = 0L
                    var lastHandledScope: RealtimeScope? = null

                    realtimeClient.observeEvents { repository.obtenerAuthToken() }
                        .collect { event ->
                            val now = System.currentTimeMillis()
                            if (now - lastHandledMs < 250L && lastHandledScope == event.scope) {
                                return@collect
                            }
                            lastHandledMs = now
                            lastHandledScope = event.scope
                            val result = repository.sincronizarPorScope(event.scope, activeUser)
                            if (result.isSuccess) {
                                _isOnline.value = true
                                lastForegroundSyncMs = System.currentTimeMillis()
                            }
                        }
                }
        }
    }

    fun onAppForeground() {
        _isAppInForeground.value = true
        val user = _usuarioActual.value ?: return
        val now = System.currentTimeMillis()
        if (now - lastForegroundSyncMs >= 4_000L) {
            lastForegroundSyncMs = now
            viewModelScope.launch(Dispatchers.IO) {
                val result = repository.sincronizarPorScope(RealtimeScope.ALL, user)
                if (result.isSuccess) {
                    _isOnline.value = true
                }
            }
        }
    }

    fun onAppBackground() {
        _isAppInForeground.value = false
    }

    fun onLoginCodigoChange(newCodigo: String) {
        _loginUiState.update { it.copy(codigo = newCodigo, error = null) }
    }

    fun onLoginPasswordChange(newPassword: String) {
        _loginUiState.update { it.copy(password = newPassword, error = null) }
    }

    fun onTogglePasswordVisibility() {
        _loginUiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    // Handlers para el formulario de autoregistro de estudiantes
    fun onRegistroCodigoChange(newCodigo: String) {
        // Solo permitir números y máximo 8 dígitos
        val filtered = newCodigo.filter { it.isDigit() }.take(8)
        _registroUiState.update { it.copy(codigo = filtered, error = null) }
    }

    fun onRegistroEmailChange(newEmail: String) {
        _registroUiState.update { it.copy(email = newEmail.trim(), error = null) }
    }

    fun onRegistroPasswordChange(newPassword: String) {
        _registroUiState.update { it.copy(password = newPassword, error = null) }
    }

    fun onRegistroNombreChange(newNombre: String) {
        _registroUiState.update { it.copy(nombre = newNombre, error = null) }
    }

    fun onRegistroApellidoChange(newApellido: String) {
        _registroUiState.update { it.copy(apellido = newApellido, error = null) }
    }

    fun onRegistroCarreraChange(newCarrera: String) {
        _registroUiState.update { it.copy(carrera = newCarrera, error = null) }
    }

    fun onRegistroTelefonoChange(newTelefono: String) {
        val filtered = newTelefono.filter { it.isDigit() }.take(15)
        _registroUiState.update { it.copy(telefono = filtered, error = null) }
    }

    fun onToggleRegistroPasswordVisibility() {
        _registroUiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun cancelarOnboardingGoogle() {
        _registroUiState.value = RegistroUiState()
    }

    fun registrarEstudiante(onSuccess: () -> Unit) {
        val state = _registroUiState.value
        val isGoogleOnboarding = state.googleIdToken != null

        if (state.codigo.length != 8) {
            _registroUiState.update { it.copy(error = "El código de estudiante debe tener exactamente 8 dígitos numéricos") }
            return
        }
        if (!isGoogleOnboarding && (state.email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(state.email).matches())) {
            _registroUiState.update { it.copy(error = "Por favor ingresa un correo electrónico válido") }
            return
        }
        if (!isGoogleOnboarding && state.password.length < 6) {
            _registroUiState.update { it.copy(error = "La contraseña debe tener al menos 6 caracteres") }
            return
        }
        if (state.nombre.trim().length < 2) {
            _registroUiState.update { it.copy(error = "Por favor ingresa tu primer nombre (mínimo 2 caracteres)") }
            return
        }
        if (state.apellido.trim().length < 2) {
            _registroUiState.update { it.copy(error = "Por favor ingresa tu primer apellido (mínimo 2 caracteres)") }
            return
        }
        if (state.telefono.trim().length < 6) {
            _registroUiState.update { it.copy(error = "Por favor ingresa tu número de teléfono de contacto") }
            return
        }

        viewModelScope.launch {
            _registroUiState.update { it.copy(isLoading = true, error = null) }
            val result = if (isGoogleOnboarding) {
                repository.completarRegistroGoogle(
                    idToken = state.googleIdToken!!,
                    codigo = state.codigo,
                    nombre = state.nombre,
                    apellido = state.apellido,
                    carrera = state.carrera,
                    telefono = state.telefono
                )
            } else {
                repository.registrarEstudiante(
                    codigo = state.codigo,
                    password = state.password,
                    nombre = state.nombre,
                    apellido = state.apellido,
                    carrera = state.carrera,
                    telefono = state.telefono,
                    email = state.email
                )
            }
            result.fold(
                onSuccess = { usuario ->
                    _usuarioActual.value = usuario
                    _isOnline.value = true
                    _registroUiState.value = RegistroUiState()
                    _mensajeNotificacion.value = "¡Bienvenido, ${usuario.nombreCompleto}! Cuenta creada exitosamente."
                    onSuccess()
                },
                onFailure = { error ->
                    _registroUiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "No se pudo registrar la cuenta"
                        )
                    }
                }
            )
        }
    }

    // Sincronización y estado de red
    private val _isSincronizando = MutableStateFlow(false)
    val isSincronizando: StateFlow<Boolean> = _isSincronizando.asStateFlow()

    private val _isOnline = MutableStateFlow<Boolean?>(null) // null: desconocido, true: conectado VPS, false: offline/local
    val isOnline: StateFlow<Boolean?> = _isOnline.asStateFlow()

    fun sincronizarConServidor() {
        viewModelScope.launch {
            _isSincronizando.value = true
            _mensajeNotificacion.value = "Sincronizando catálogo con el servidor..."
            val result = repository.sincronizarLibros()
            result.fold(
                onSuccess = { count ->
                    _usuarioActual.value?.let { repository.sincronizarDatosOperativos(it) }
                    _isOnline.value = true
                    lastForegroundSyncMs = System.currentTimeMillis()
                    _mensajeNotificacion.value = "Sincronización completa: $count libros actualizados con el servidor."
                },
                onFailure = { error ->
                    _isOnline.value = false
                    _mensajeNotificacion.value = "Modo Offline: usando base de datos local."
                }
            )
            _isSincronizando.value = false
        }
    }

    fun iniciarSesion() {
        val state = _loginUiState.value
        if (state.codigo.isBlank()) {
            _loginUiState.update { it.copy(error = "Por favor ingresa tu código institucional o de usuario") }
            return
        }
        if (state.password.isBlank()) {
            _loginUiState.update { it.copy(error = "Por favor ingresa tu contraseña") }
            return
        }

        iniciarSesionConCredenciales(state.codigo, state.password)
    }

    private fun iniciarSesionConCredenciales(codigo: String, pass: String) {
        viewModelScope.launch {
            _loginUiState.update { it.copy(isLoading = true, error = null) }
            val result = repository.autenticar(codigo, pass)
            result.fold(
                onSuccess = { usuario ->
                    _usuarioActual.value = usuario
                    lastForegroundSyncMs = System.currentTimeMillis()
                    _loginUiState.value = LoginUiState()
                    _mensajeNotificacion.value = "¡Bienvenido, ${usuario.nombreCompleto}!"
                },
                onFailure = { error ->
                    _loginUiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Credenciales incorrectas"
                        )
                    }
                }
            )
        }
    }

    fun iniciarSesionRapida(rol: RolUsuario) {
        when (rol) {
            RolUsuario.ESTUDIANTE -> {
                iniciarSesionConCredenciales("20230451", "alumno123")
            }
            RolUsuario.BIBLIOTECARIO -> {
                iniciarSesionConCredenciales("BIBLIO-01", "biblio123")
            }
            RolUsuario.ADMIN -> {
                iniciarSesionConCredenciales("ADMIN-01", "admin123")
            }
        }
    }

    fun cerrarSesion() {
        repository.cerrarSesion()
        viewModelScope.launch(Dispatchers.IO) {
            repository.limpiarDatosOperativosLocales()
        }
        _usuarioActual.value = null
        _loginUiState.value = LoginUiState()
        _registroUiState.value = RegistroUiState()
        _recuperarPasswordUiState.value = RecuperarPasswordUiState()
        _adminUsuariosUiState.value = AdminUsuariosUiState()
        _isGoogleLoading.value = false
        _searchQuery.value = ""
        _categoriaSeleccionada.value = null
        _formatoSeleccionado.value = null
        _soloDisponibles.value = false
        _solicitudesQuery.value = ""
        _pestanaSolicitudes.value = 0
        _libroParaSolicitar.value = null
        _solicitudParaRechazar.value = null
        _isGestionMultasDialogOpen.value = false
        _prestamosQuery.value = ""
        _pestanaPrestamos.value = 0
        _isReportesDialogOpen.value = false
        _isLibroDialogOpen.value = false
        _libroAEditar.value = null
        _isPrestamoDialogOpen.value = false
        _libroSeleccionadoParaPrestamo.value = null
        _libroSeleccionadoParaVisor.value = null
        _mensajeNotificacion.value = "Sesión cerrada correctamente."
    }

    // -------------------------------------------------------------------------
    // RECUPERACIÓN DE CONTRASEÑA (OTP), GOOGLE OAUTH, PERFIL Y ADMIN
    // -------------------------------------------------------------------------

    fun abrirRecuperarPassword() {
        val currentLoginCode = _loginUiState.value.codigo.trim()
        _recuperarPasswordUiState.value = RecuperarPasswordUiState(
            isOpen = true,
            identificador = currentLoginCode
        )
    }

    fun cerrarRecuperarPassword() {
        _recuperarPasswordUiState.value = RecuperarPasswordUiState()
    }

    fun onRecuperarIdentificadorChange(value: String) {
        _recuperarPasswordUiState.update { it.copy(identificador = value, error = null) }
    }

    fun onRecuperarOtpChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        _recuperarPasswordUiState.update { it.copy(codigoOtp = digits, error = null) }
    }

    fun onRecuperarNuevaPassChange(value: String) {
        _recuperarPasswordUiState.update { it.copy(nuevaPassword = value, error = null) }
    }

    fun onRecuperarConfirmarPassChange(value: String) {
        _recuperarPasswordUiState.update { it.copy(confirmarPassword = value, error = null) }
    }

    fun volverAPasoSolicitarOtp() {
        _recuperarPasswordUiState.update {
            it.copy(paso = 1, codigoOtp = "", error = null, info = null)
        }
    }

    fun solicitarCodigoRecuperacion() {
        val identificador = _recuperarPasswordUiState.value.identificador.trim()
        if (identificador.length < 3) {
            _recuperarPasswordUiState.update {
                it.copy(error = "Ingresa tu código universitario o correo registrado")
            }
            return
        }
        viewModelScope.launch {
            _recuperarPasswordUiState.update { it.copy(isLoading = true, error = null, info = null) }
            val result = repository.solicitarRecuperacionPassword(identificador)
            result.fold(
                onSuccess = { data ->
                    val infoMsg = if (!data.correoEnmascarado.isNullOrBlank()) {
                        "Enviamos un código de 6 dígitos a ${data.correoEnmascarado} (válido ${data.expiraEnMinutos} min)."
                    } else {
                        "Si la cuenta existe y está activa, enviamos un código de 6 dígitos al correo registrado (válido ${data.expiraEnMinutos} min)."
                    }
                    _recuperarPasswordUiState.update {
                        it.copy(
                            isLoading = false,
                            paso = 2,
                            correoEnmascarado = data.correoEnmascarado,
                            expiraEnMinutos = data.expiraEnMinutos,
                            info = infoMsg
                        )
                    }
                },
                onFailure = { error ->
                    _recuperarPasswordUiState.update {
                        it.copy(isLoading = false, error = error.message ?: "No se pudo solicitar el código")
                    }
                }
            )
        }
    }

    fun confirmarResetConOtp() {
        val state = _recuperarPasswordUiState.value
        if (state.codigoOtp.length != 6) {
            _recuperarPasswordUiState.update { it.copy(error = "Ingresa el código OTP de 6 dígitos") }
            return
        }
        if (state.nuevaPassword.length < 6) {
            _recuperarPasswordUiState.update { it.copy(error = "La nueva contraseña debe tener al menos 6 caracteres") }
            return
        }
        if (state.nuevaPassword != state.confirmarPassword) {
            _recuperarPasswordUiState.update { it.copy(error = "Las contraseñas no coinciden") }
            return
        }

        viewModelScope.launch {
            _recuperarPasswordUiState.update { it.copy(isLoading = true, error = null) }
            val result = repository.restablecerPasswordConOtp(
                identificador = state.identificador,
                codigoOtp = state.codigoOtp,
                nuevaPassword = state.nuevaPassword
            )
            result.fold(
                onSuccess = { msg ->
                    val savedId = state.identificador.trim()
                    _recuperarPasswordUiState.value = RecuperarPasswordUiState()
                    _loginUiState.update { it.copy(codigo = savedId, password = "", error = null) }
                    _mensajeNotificacion.value = msg
                },
                onFailure = { error ->
                    _recuperarPasswordUiState.update {
                        it.copy(isLoading = false, error = error.message ?: "No se pudo restablecer la contraseña")
                    }
                }
            )
        }
    }

    fun reportarErrorLogin(message: String) {
        _loginUiState.update { it.copy(error = message, isLoading = false) }
    }

    fun iniciarSesionConGoogle(idToken: String) {
        viewModelScope.launch {
            _isGoogleLoading.value = true
            _loginUiState.update { it.copy(error = null) }
            val result = repository.autenticarConGoogle(idToken)
            _isGoogleLoading.value = false
            result.fold(
                onSuccess = { loginResult ->
                    when (loginResult) {
                        is BibliotecaRepository.GoogleLoginResult.Authenticated -> {
                            _usuarioActual.value = loginResult.usuario
                            _isOnline.value = true
                            _loginUiState.value = LoginUiState()
                            _mensajeNotificacion.value = "¡Bienvenido, ${loginResult.usuario.nombreCompleto}!"
                        }
                        is BibliotecaRepository.GoogleLoginResult.NeedsRegistration -> {
                            _registroUiState.value = RegistroUiState(
                                email = loginResult.email,
                                nombre = loginResult.nombre,
                                apellido = loginResult.apellido,
                                googleIdToken = loginResult.idToken
                            )
                            _mensajeNotificacion.value = "Cuenta Google verificada. Completa tus datos académicos."
                        }
                    }
                },
                onFailure = { error ->
                    _loginUiState.update {
                        it.copy(error = error.message ?: "No se pudo autenticar con Google")
                    }
                }
            )
        }
    }

    fun cambiarPasswordActual(
        passwordActual: String?,
        nuevaPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (nuevaPassword.trim().length < 6) {
            onError("La nueva contraseña debe tener al menos 6 caracteres")
            return
        }
        viewModelScope.launch {
            val result = repository.cambiarPassword(passwordActual, nuevaPassword)
            result.fold(
                onSuccess = { updated ->
                    _usuarioActual.value = updated
                    _mensajeNotificacion.value = "Contraseña actualizada correctamente."
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "No se pudo actualizar la contraseña")
                }
            )
        }
    }

    fun actualizarEmailActual(
        nuevoEmail: String,
        passwordActual: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = nuevoEmail.trim()
        if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onError("Ingresa un correo electrónico válido")
            return
        }
        viewModelScope.launch {
            val result = repository.actualizarEmail(cleanEmail, passwordActual)
            result.fold(
                onSuccess = { updated ->
                    _usuarioActual.value = updated
                    _mensajeNotificacion.value = "Correo actualizado a ${updated.email}"
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "No se pudo actualizar el correo electrónico")
                }
            )
        }
    }

    fun abrirGestionUsuariosAdmin() {
        _adminUsuariosUiState.value = AdminUsuariosUiState(isOpen = true, isLoading = true)
        buscarUsuariosAdmin("")
    }

    fun cerrarGestionUsuariosAdmin() {
        _adminUsuariosUiState.value = AdminUsuariosUiState()
    }

    fun limpiarUltimoResetAdmin() {
        _adminUsuariosUiState.update { it.copy(ultimoReset = null) }
    }

    fun buscarUsuariosAdmin(query: String) {
        _adminUsuariosUiState.update { it.copy(query = query, isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.buscarUsuariosAdmin(query)
            result.fold(
                onSuccess = { lista ->
                    _adminUsuariosUiState.update {
                        it.copy(usuarios = lista, isLoading = false, error = null)
                    }
                },
                onFailure = { error ->
                    _adminUsuariosUiState.update {
                        it.copy(isLoading = false, error = error.message ?: "Error al buscar usuarios")
                    }
                }
            )
        }
    }

    fun restablecerPasswordUsuarioAdmin(usuarioId: Long) {
        _adminUsuariosUiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.restablecerPasswordPorAdmin(usuarioId)
            result.fold(
                onSuccess = { resetData ->
                    _adminUsuariosUiState.update {
                        it.copy(isLoading = false, ultimoReset = resetData)
                    }
                    _mensajeNotificacion.value = "Contraseña temporal generada para ${resetData.codigo}."
                },
                onFailure = { error ->
                    _adminUsuariosUiState.update {
                        it.copy(isLoading = false, error = error.message ?: "No se pudo restablecer la clave")
                    }
                }
            )
        }
    }

    fun crearPersonalAdmin(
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
    ) {
        val cleanCodigo = codigo.trim()
        val cleanPassword = password.trim()
        val cleanNombre = nombre.trim()
        val cleanApellido = apellido.trim()
        val cleanArea = carreraOArea.trim()
        val cleanEmail = email.trim()

        if (cleanCodigo.length < 3) {
            onError("El código de personal debe tener al menos 3 caracteres")
            return
        }
        if (cleanNombre.length < 2) {
            onError("Ingresa el primer nombre (mínimo 2 caracteres)")
            return
        }
        if (cleanApellido.length < 2) {
            onError("Ingresa el primer apellido (mínimo 2 caracteres)")
            return
        }
        if (cleanArea.length < 2) {
            onError("Ingresa el área o cargo institucional")
            return
        }
        if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onError("Ingresa un correo electrónico válido")
            return
        }
        if (cleanPassword.length < 6) {
            onError("La contraseña inicial debe tener al menos 6 caracteres")
            return
        }
        if (rol != RolUsuario.BIBLIOTECARIO && rol != RolUsuario.ADMIN) {
            onError("El rol debe ser BIBLIOTECARIO o ADMIN")
            return
        }

        viewModelScope.launch {
            val result = repository.crearPersonalPorAdmin(
                codigo = cleanCodigo,
                password = cleanPassword,
                nombre = cleanNombre,
                apellido = cleanApellido,
                carreraOArea = cleanArea,
                telefono = telefono.trim(),
                email = cleanEmail,
                rol = rol
            )
            result.fold(
                onSuccess = { creado ->
                    _adminUsuariosUiState.update { state ->
                        val actualizados = (state.usuarios.filterNot { it.id == creado.id } + creado)
                            .sortedBy { it.nombre.lowercase() }
                        state.copy(usuarios = actualizados, error = null)
                    }
                    _mensajeNotificacion.value = "Cuenta ${creado.rol.name} (${creado.codigo}) creada correctamente."
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "No se pudo crear la cuenta de personal")
                }
            )
        }
    }

    fun actualizarEmailUsuarioAdmin(
        usuarioId: Long,
        nuevoEmail: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = nuevoEmail.trim()
        if (cleanEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onError("Ingresa un correo electrónico válido")
            return
        }
        viewModelScope.launch {
            val result = repository.actualizarEmailPorAdmin(usuarioId, cleanEmail)
            result.fold(
                onSuccess = { updated ->
                    _adminUsuariosUiState.update { state ->
                        state.copy(
                            usuarios = state.usuarios.map { if (it.id == updated.id) updated else it }
                        )
                    }
                    _mensajeNotificacion.value = "Correo actualizado para ${updated.codigo}."
                    onSuccess()
                },
                onFailure = { error ->
                    onError(error.message ?: "No se pudo actualizar el correo")
                }
            )
        }
    }

    // -------------------------------------------------------------------------
    // CATÁLOGO DE LIBROS Y FILTROS
    // -------------------------------------------------------------------------
    val todosLosLibros: StateFlow<List<Libro>> = repository.todosLosLibros.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    private val _categoriaSeleccionada = MutableStateFlow<String?>(null)
    private val _formatoSeleccionado = MutableStateFlow<FormatoLibro?>(null)
    private val _soloDisponibles = MutableStateFlow(false)
    private val _ordenamiento = MutableStateFlow(OrdenamientoCatalogo.TITULO_ASC)
    val ordenamiento: StateFlow<OrdenamientoCatalogo> = _ordenamiento.asStateFlow()

    private data class Filtros(
        val query: String,
        val categoria: String?,
        val formato: FormatoLibro?,
        val soloDisponibles: Boolean,
        val ordenamiento: OrdenamientoCatalogo,
        val isRefreshing: Boolean
    )

    private val _filtros = combine(
        _searchQuery,
        _categoriaSeleccionada,
        _formatoSeleccionado,
        _soloDisponibles,
        _ordenamiento
    ) { q, c, f, s, o ->
        Filtros(q, c, f, s, o, false)
    }

    val catalogoUiState: StateFlow<CatalogoUiState> = combine(
        repository.todosLosLibros,
        repository.categorias,
        _filtros,
        _isSincronizando
    ) { libros, categorias, filtros, isSyncing ->
        val query = filtros.query
        val cat = filtros.categoria
        val formato = filtros.formato
        val soloDisp = filtros.soloDisponibles
        val orden = filtros.ordenamiento
        val cleanQuery = query.trim().unaccent()

        val filtrados = libros.filter { libro ->
            val coincideQuery = if (cleanQuery.isBlank()) true else {
                libro.titulo.unaccent().contains(cleanQuery, ignoreCase = true) ||
                libro.autor.unaccent().contains(cleanQuery, ignoreCase = true) ||
                libro.isbn.contains(cleanQuery, ignoreCase = true) ||
                libro.categoria.unaccent().contains(cleanQuery, ignoreCase = true)
            }
            val coincideCategoria = if (cat.isNullOrBlank()) true else libro.categoria.equals(cat, ignoreCase = true)
            val coincideFormato = if (formato == null) true else (libro.formato == formato || libro.formato == FormatoLibro.HIBRIDO)
            val coincideDisponibilidad = if (!soloDisp) true else (libro.formato == FormatoLibro.DIGITAL || libro.ejemplaresDisponibles > 0)

            coincideQuery && coincideCategoria && coincideFormato && coincideDisponibilidad
        }

        val ordenados = when (orden) {
            OrdenamientoCatalogo.TITULO_ASC -> filtrados.sortedBy { it.titulo.lowercase() }
            OrdenamientoCatalogo.DISPONIBILIDAD_DESC -> filtrados.sortedByDescending { it.ejemplaresDisponibles }
            OrdenamientoCatalogo.RECIENTES -> filtrados.sortedByDescending { it.id }
            OrdenamientoCatalogo.DIGITAL_PRIMERO -> filtrados.sortedWith(
                compareByDescending<Libro> { it.formato == FormatoLibro.DIGITAL || it.formato == FormatoLibro.HIBRIDO }
                    .thenBy { it.titulo.lowercase() }
            )
            OrdenamientoCatalogo.FISICO_PRIMERO -> filtrados.sortedWith(
                compareByDescending<Libro> { it.formato == FormatoLibro.FISICO || it.formato == FormatoLibro.HIBRIDO }
                    .thenBy { it.titulo.lowercase() }
            )
        }

        CatalogoUiState(
            query = query,
            categoriaSeleccionada = cat,
            formatoSeleccionado = formato,
            soloDisponibles = soloDisp,
            ordenamiento = orden,
            libros = ordenados,
            categorias = categorias,
            isLoading = false,
            isRefreshing = isSyncing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CatalogoUiState(isLoading = true)
    )

    fun onOrdenamientoChange(nuevo: OrdenamientoCatalogo) {
        _ordenamiento.value = nuevo
    }

    fun resetFiltrosCatalogo() {
        _searchQuery.value = ""
        _categoriaSeleccionada.value = null
        _formatoSeleccionado.value = null
        _soloDisponibles.value = false
        _ordenamiento.value = OrdenamientoCatalogo.TITULO_ASC
    }

    // -------------------------------------------------------------------------
    // SISTEMA DE SOLICITUDES DE PRÉSTAMO (FASE 2)
    // -------------------------------------------------------------------------
    private val _solicitudesQuery = MutableStateFlow("")
    val solicitudesQuery: StateFlow<String> = _solicitudesQuery.asStateFlow()

    private val _pestanaSolicitudes = MutableStateFlow(0)
    val pestanaSolicitudes: StateFlow<Int> = _pestanaSolicitudes.asStateFlow()

    val totalSolicitudesPendientes: StateFlow<Int> = repository.conteoSolicitudesPendientes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val solicitudesUiState: StateFlow<SolicitudesUiState> = combine(
        repository.todasLasSolicitudes,
        _pestanaSolicitudes,
        _solicitudesQuery
    ) { solicitudes, pestana, query ->
        val queryClean = query.trim()
        val filtradas = if (queryClean.isBlank()) {
            solicitudes
        } else {
            solicitudes.filter {
                it.nombreEstudiante.contains(queryClean, ignoreCase = true) ||
                it.codigoEstudiante.contains(queryClean, ignoreCase = true) ||
                it.tituloLibro.contains(queryClean, ignoreCase = true) ||
                it.carreraEstudiante.contains(queryClean, ignoreCase = true)
            }
        }

        val pendientes = filtradas.filter { it.estado == EstadoSolicitud.PENDIENTE }
        val historial = filtradas.filter { it.estado != EstadoSolicitud.PENDIENTE }
        val countPendientes = solicitudes.count { it.estado == EstadoSolicitud.PENDIENTE }

        SolicitudesUiState(
            pestanaSeleccionada = pestana,
            query = query,
            solicitudesPendientes = pendientes,
            historialSolicitudes = historial,
            totalPendientes = countPendientes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SolicitudesUiState()
    )

    // Solicitudes del estudiante actualmente logueado
    val misSolicitudesEstudiante: StateFlow<List<SolicitudPrestamo>> = combine(
        repository.todasLasSolicitudes,
        _usuarioActual
    ) { todas, usuario ->
        if (usuario == null) emptyList()
        else todas.filter { it.codigoEstudiante.equals(usuario.codigo, ignoreCase = true) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSolicitudesPestanaChange(index: Int) {
        _pestanaSolicitudes.value = index
    }

    fun onSolicitudesQueryChange(query: String) {
        _solicitudesQuery.value = query
    }

    // Modal para solicitar préstamo (Estudiante)
    private val _libroParaSolicitar = MutableStateFlow<Libro?>(null)
    val libroParaSolicitar = _libroParaSolicitar.asStateFlow()

    fun abrirDialogoSolicitudEstudiante(libro: Libro) {
        _libroParaSolicitar.value = libro
    }

    fun cerrarDialogoSolicitudEstudiante() {
        _libroParaSolicitar.value = null
    }

    fun enviarSolicitudPrestamo(libroId: Long, dias: Int, notas: String) {
        val estudiante = _usuarioActual.value
        if (estudiante == null) {
            _mensajeNotificacion.value = "Debes iniciar sesión para realizar solicitudes."
            return
        }

        viewModelScope.launch {
            val result = repository.crearSolicitudPrestamo(
                libroId = libroId,
                usuario = estudiante,
                dias = dias,
                notas = notas
            )
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "¡Solicitud registrada! El bibliotecario la revisará para su entrega."
                    cerrarDialogoSolicitudEstudiante()
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo procesar la solicitud"
                }
            )
        }
    }

    // Modal para rechazar solicitud (Bibliotecario)
    private val _solicitudParaRechazar = MutableStateFlow<SolicitudPrestamo?>(null)
    val solicitudParaRechazar = _solicitudParaRechazar.asStateFlow()

    fun abrirDialogoRechazo(solicitud: SolicitudPrestamo) {
        _solicitudParaRechazar.value = solicitud
    }

    fun cerrarDialogoRechazo() {
        _solicitudParaRechazar.value = null
    }

    fun confirmarRechazoSolicitud(solicitudId: Long, motivo: String) {
        viewModelScope.launch {
            val result = repository.rechazarSolicitud(solicitudId, motivo)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Solicitud rechazada. Se notificó el motivo al estudiante."
                    cerrarDialogoRechazo()
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo rechazar la solicitud"
                }
            )
        }
    }

    fun aprobarSolicitud(solicitud: SolicitudPrestamo) {
        viewModelScope.launch {
            val result = repository.aprobarSolicitud(solicitud.id)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "¡Solicitud aprobada! Préstamo generado e inventario actualizado."
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo aprobar la solicitud"
                }
            )
        }
    }

    fun cancelarSolicitudEstudiante(solicitud: SolicitudPrestamo) {
        viewModelScope.launch {
            val result = repository.cancelarSolicitud(solicitud.id)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Solicitud de préstamo cancelada."
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo cancelar la solicitud"
                }
            )
        }
    }

    // -------------------------------------------------------------------------
    // SISTEMA DE MULTAS Y PENALIZACIONES (FASE 3)
    // -------------------------------------------------------------------------
    private val _isGestionMultasDialogOpen = MutableStateFlow(false)
    val isGestionMultasDialogOpen: StateFlow<Boolean> = _isGestionMultasDialogOpen.asStateFlow()

    val todasLasMultas: StateFlow<List<Multa>> = repository.todasLasMultas.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val multasPendientes: StateFlow<List<Multa>> = repository.multasPendientes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val totalMontoMultasPendientes: StateFlow<Double> = repository.totalMontoMultasPendientes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val multasUiState: StateFlow<MultasUiState> = combine(
        repository.todasLasMultas,
        repository.totalMontoMultasPendientes
    ) { todas, monto ->
        val pendientes = todas.filter { it.estado == EstadoMulta.PENDIENTE }
        val historial = todas.filter { it.estado != EstadoMulta.PENDIENTE }
        MultasUiState(
            multasPendientes = pendientes,
            historialMultas = historial,
            totalMontoPendiente = monto
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MultasUiState()
    )

    // Multas del estudiante en sesión
    val misMultasEstudiante: StateFlow<List<Multa>> = combine(
        repository.todasLasMultas,
        _usuarioActual
    ) { todas, usuario ->
        if (usuario == null) emptyList()
        else todas.filter { it.codigoEstudiante.equals(usuario.codigo, ignoreCase = true) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val misMultasPendientesEstudiante: StateFlow<List<Multa>> = misMultasEstudiante.map { list ->
        list.filter { it.estado == EstadoMulta.PENDIENTE }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun abrirGestionMultasDialog() {
        _isGestionMultasDialogOpen.value = true
    }

    fun cerrarGestionMultasDialog() {
        _isGestionMultasDialogOpen.value = false
    }

    fun cobrarMulta(multa: Multa) {
        viewModelScope.launch {
            val result = repository.cobrarMulta(multa.id)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Pago de multa registrado: S/. ${String.format(java.util.Locale.US, "%.2f", multa.montoTotal)}"
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo registrar el pago"
                }
            )
        }
    }

    fun condonarMulta(multa: Multa, motivo: String) {
        viewModelScope.launch {
            val result = repository.condonarMulta(multa.id, motivo)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Multa condonada exitosamente."
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo condonar la multa"
                }
            )
        }
    }

    // -------------------------------------------------------------------------
    // CONTROL DE PRÉSTAMOS (DIFERENCIADO POR ROL)
    // -------------------------------------------------------------------------
    private val _prestamosQuery = MutableStateFlow("")
    private val _pestanaPrestamos = MutableStateFlow(0)

    val prestamosUiState: StateFlow<PrestamosUiState> = combine(
        repository.todosLosPrestamos,
        _pestanaPrestamos,
        _prestamosQuery,
        _usuarioActual
    ) { todosPrestamos, pestana, query, usuario ->
        // Si es estudiante, solo ve sus propios préstamos
        val prestamosBase = if (usuario?.esEstudiante == true) {
            todosPrestamos.filter { it.codigoLector.equals(usuario.codigo, ignoreCase = true) }
        } else {
            todosPrestamos
        }

        val prestamosFiltrados = if (query.isBlank()) {
            prestamosBase
        } else {
            prestamosBase.filter {
                it.nombreLector.contains(query, ignoreCase = true) ||
                it.codigoLector.contains(query, ignoreCase = true) ||
                it.tituloLibro.contains(query, ignoreCase = true)
            }
        }

        val activos = prestamosFiltrados.filter { it.estado != EstadoPrestamo.DEVUELTO }
        val devueltos = prestamosFiltrados.filter { it.estado == EstadoPrestamo.DEVUELTO }
        val vencidosCount = prestamosBase.count { it.estado == EstadoPrestamo.VENCIDO }

        PrestamosUiState(
            pestanaSeleccionada = pestana,
            query = query,
            prestamosActivos = activos,
            historialDevueltos = devueltos,
            totalVencidos = vencidosCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PrestamosUiState()
    )

    val estadisticas: StateFlow<BibliotecaStats> = repository.estadisticas.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BibliotecaStats()
    )

    val reporteInstitucional: StateFlow<ReporteInstitucional> = repository.reporteInstitucional.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReporteInstitucional()
    )

    private val _isReportesDialogOpen = MutableStateFlow(false)
    val isReportesDialogOpen: StateFlow<Boolean> = _isReportesDialogOpen.asStateFlow()

    fun abrirReportesDialog() {
        _isReportesDialogOpen.value = true
    }

    fun cerrarReportesDialog() {
        _isReportesDialogOpen.value = false
    }

    val prestamosActivosPorLibro: StateFlow<Map<Long, List<Prestamo>>> = repository.prestamosActivos
        .map { activos -> activos.groupBy { it.libroId } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    // -------------------------------------------------------------------------
    // DIÁLOGOS Y MODALES
    // -------------------------------------------------------------------------
    private val _isLibroDialogOpen = MutableStateFlow(false)
    val isLibroDialogOpen = _isLibroDialogOpen.asStateFlow()

    private val _libroAEditar = MutableStateFlow<Libro?>(null)
    val libroAEditar = _libroAEditar.asStateFlow()

    private val _isPrestamoDialogOpen = MutableStateFlow(false)
    val isPrestamoDialogOpen = _isPrestamoDialogOpen.asStateFlow()

    private val _libroSeleccionadoParaPrestamo = MutableStateFlow<Libro?>(null)
    val libroSeleccionadoParaPrestamo = _libroSeleccionadoParaPrestamo.asStateFlow()

    private val _libroSeleccionadoParaVisor = MutableStateFlow<Libro?>(null)
    val libroSeleccionadoParaVisor = _libroSeleccionadoParaVisor.asStateFlow()

    private val _mensajeNotificacion = MutableStateFlow<String?>(null)
    val mensajeNotificacion = _mensajeNotificacion.asStateFlow()

    // Acciones de Catálogo
    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onSelectCategoria(categoria: String?) {
        _categoriaSeleccionada.value = if (_categoriaSeleccionada.value == categoria) null else categoria
    }

    fun onSelectFormato(formato: FormatoLibro?) {
        _formatoSeleccionado.value = if (_formatoSeleccionado.value == formato) null else formato
    }

    fun onToggleSoloDisponibles() {
        _soloDisponibles.value = !_soloDisponibles.value
    }

    // Acciones de Préstamos
    fun onPrestamosPestanaChange(index: Int) {
        _pestanaPrestamos.value = index
    }

    fun onPrestamosQueryChange(query: String) {
        _prestamosQuery.value = query
    }

    // Modales de Libro (Solo Bibliotecario)
    fun abrirDialogoNuevoLibro(libro: Libro? = null) {
        _libroAEditar.value = libro
        _isLibroDialogOpen.value = true
    }

    fun cerrarDialogoLibro() {
        _libroAEditar.value = null
        _isLibroDialogOpen.value = false
    }

    fun guardarLibro(libro: Libro) {
        viewModelScope.launch {
            val result = repository.guardarLibro(libro)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = if (libro.id == 0L) "¡Libro registrado exitosamente!" else "Libro actualizado correctamente."
                    cerrarDialogoLibro()
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "Error al guardar el libro"
                }
            )
        }
    }

    fun eliminarLibro(libro: Libro) {
        viewModelScope.launch {
            val result = repository.eliminarLibro(libro)
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Libro eliminado del catálogo."
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "Error al eliminar el libro"
                }
            )
        }
    }

    // Modales de Préstamo (Bibliotecario directo o Estudiante solicitud)
    fun abrirDialogoPrestamo(libro: Libro? = null) {
        val usuario = _usuarioActual.value
        if (usuario?.esEstudiante == true && libro != null) {
            // Abre el modal de solicitud de préstamo para estudiante
            abrirDialogoSolicitudEstudiante(libro)
        } else {
            // Flujo manual del bibliotecario
            _libroSeleccionadoParaPrestamo.value = libro
            _isPrestamoDialogOpen.value = true
        }
    }

    fun cerrarDialogoPrestamo() {
        _libroSeleccionadoParaPrestamo.value = null
        _isPrestamoDialogOpen.value = false
    }

    fun registrarPrestamo(
        libroId: Long,
        nombreLector: String,
        codigoLector: String,
        carreraOArea: String,
        telefonoLector: String,
        diasPrestamo: Int,
        notas: String
    ) {
        viewModelScope.launch {
            val result = repository.registrarPrestamo(
                libroId = libroId,
                nombreLector = nombreLector,
                codigoLector = codigoLector,
                carreraOArea = carreraOArea,
                telefonoLector = telefonoLector,
                diasPrestamo = diasPrestamo,
                notas = notas
            )
            result.fold(
                onSuccess = {
                    _mensajeNotificacion.value = "Préstamo registrado. Stock actualizado."
                    cerrarDialogoPrestamo()
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo registrar el préstamo"
                }
            )
        }
    }

    fun registrarDevolucion(prestamo: Prestamo) {
        viewModelScope.launch {
            val result = repository.registrarDevolucion(prestamo.id, prestamo.libroId)
            result.fold(
                onSuccess = { mensaje ->
                    _mensajeNotificacion.value = mensaje
                },
                onFailure = { error ->
                    _mensajeNotificacion.value = error.message ?: "No se pudo registrar la devolución"
                }
            )
        }
    }

    // Visor Digital
    fun abrirVisorDigital(libro: Libro) {
        _libroSeleccionadoParaVisor.value = libro
    }

    fun cerrarVisorDigital() {
        _libroSeleccionadoParaVisor.value = null
    }

    fun limpiarMensaje() {
        _mensajeNotificacion.value = null
    }
}

class BibliotecaViewModelFactory(
    private val repository: BibliotecaRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BibliotecaViewModel::class.java)) {
            return BibliotecaViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

fun String.unaccent(): String {
    val temp = java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
    return "\\p{InCombiningDiacriticalMarks}+".toRegex().replace(temp, "")
}
