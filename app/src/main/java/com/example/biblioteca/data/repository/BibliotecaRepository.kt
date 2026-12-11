package com.example.biblioteca.data.repository

import android.util.Log
import com.example.biblioteca.data.local.BibliotecaDatabase
import com.example.biblioteca.data.local.dao.LibroDao
import com.example.biblioteca.data.local.dao.MultaDao
import com.example.biblioteca.data.local.dao.PrestamoDao
import com.example.biblioteca.data.local.dao.SolicitudPrestamoDao
import com.example.biblioteca.data.local.dao.SolicitudWithLibroInfo
import com.example.biblioteca.data.local.dao.UsuarioDao
import com.example.biblioteca.data.local.entity.LibroEntity
import com.example.biblioteca.data.local.entity.MultaEntity
import com.example.biblioteca.data.local.entity.PrestamoEntity
import com.example.biblioteca.data.local.entity.SolicitudPrestamoEntity
import com.example.biblioteca.data.local.entity.UsuarioEntity
import com.example.biblioteca.data.local.session.SessionManager
import com.example.biblioteca.data.remote.ApiClient
import com.example.biblioteca.data.remote.RealtimeScope
import com.example.biblioteca.data.remote.api.BibliotecaApiService
import com.example.biblioteca.data.remote.dto.*
import com.example.biblioteca.model.BibliotecaStats
import com.example.biblioteca.model.CarreraStats
import com.example.biblioteca.model.EstadoMulta
import com.example.biblioteca.model.EstadoPrestamo
import com.example.biblioteca.model.EstadoSolicitud
import com.example.biblioteca.model.FormatoLibro
import com.example.biblioteca.model.Libro
import com.example.biblioteca.model.LibroPopular
import com.example.biblioteca.model.Multa
import com.example.biblioteca.model.Prestamo
import com.example.biblioteca.model.ReporteInstitucional
import com.example.biblioteca.model.RolUsuario
import com.example.biblioteca.model.SolicitudPrestamo
import com.example.biblioteca.model.Usuario
import com.example.biblioteca.ui.theme.ThemeMode
import com.example.biblioteca.util.PasswordHasher
import com.example.biblioteca.util.PdfUrlResolver
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Locale

class BibliotecaRepository(
    private val libroDao: LibroDao,
    private val prestamoDao: PrestamoDao,
    private val usuarioDao: UsuarioDao,
    private val solicitudPrestamoDao: SolicitudPrestamoDao,
    private val multaDao: MultaDao,
    private val sessionManager: SessionManager,
    private val apiService: BibliotecaApiService = ApiClient.getApiService()
) {
    private val gson = Gson()
    private val syncMutex = Mutex()

    sealed class GoogleLoginResult {
        data class Authenticated(val usuario: Usuario) : GoogleLoginResult()
        data class NeedsRegistration(
            val idToken: String,
            val email: String,
            val nombre: String,
            val apellido: String
        ) : GoogleLoginResult()
    }

    // -------------------------------------------------------------------------
    // USUARIOS Y AUTENTICACIÓN
    // -------------------------------------------------------------------------

    val todosLosUsuarios: Flow<List<Usuario>> = usuarioDao.getAllUsuarios().map { list ->
        list.map { it.toDomain() }
    }

    private fun UsuarioRemoteDto.toDomainUser(): Usuario {
        val parsedRol = try {
            RolUsuario.valueOf(rol)
        } catch (_: Exception) {
            RolUsuario.ESTUDIANTE
        }
        return Usuario(
            id = id,
            codigo = codigo,
            nombre = nombre,
            apellidos = apellido,
            carreraOArea = carrera ?: "",
            telefono = telefono ?: "",
            email = email,
            rol = parsedRol,
            activo = activo,
            debeCambiarPassword = debeCambiarPassword,
            googleVinculado = googleVinculado
        )
    }

    private suspend fun persistirSesionYSincronizar(
        userDto: UsuarioRemoteDto,
        token: String?,
        plainPasswordForLocalHash: String? = null
    ): Usuario {
        val usuario = userDto.toDomainUser()
        sessionManager.guardarSesion(usuario, token)

        val existingLocal = usuarioDao.getUsuarioByCodigo(usuario.codigo)
        val localPasswordHash = when {
            !plainPasswordForLocalHash.isNullOrBlank() -> PasswordHasher.hash(plainPasswordForLocalHash)
            existingLocal != null -> existingLocal.password
            else -> ""
        }

        usuarioDao.insertUsuario(
            UsuarioEntity(
                id = usuario.id,
                codigo = usuario.codigo,
                password = localPasswordHash,
                nombre = usuario.nombre,
                apellidos = usuario.apellidos,
                carreraOArea = usuario.carreraOArea,
                telefono = usuario.telefono,
                email = usuario.email,
                rol = usuario.rol.name,
                activo = usuario.activo,
                debeCambiarPassword = usuario.debeCambiarPassword,
                googleVinculado = usuario.googleVinculado
            )
        )

        limpiarDatosOperativosLocales()
        sincronizarLibros()
        sincronizarDatosOperativos(usuario)
        return usuario
    }

    /**
     * Limpia tablas operativas cacheadas en Room respetando el orden hijo -> padre de llaves foráneas.
     */
    suspend fun limpiarDatosOperativosLocales() {
        multaDao.deleteAllMultas()
        solicitudPrestamoDao.deleteAllSolicitudes()
        prestamoDao.deleteAllPrestamos()
    }

    /**
     * Autenticación híbrida:
     * 1. Consulta la API REST en el VPS (por código o correo y obtiene token JWT).
     * 2. Si hay conexión, sincroniza en Room y guarda sesión con token.
     * 3. Si no hay red, valida contra la base de datos local Room.
     */
    suspend fun autenticar(codigo: String, password: String): Result<Usuario> {
        val cleanCodigo = codigo.trim()
        val cleanPassword = password.trim()

        try {
            val response = apiService.login(LoginRequest(cleanCodigo, cleanPassword))
            if (response.isSuccessful && response.body()?.data != null) {
                val authData = response.body()!!.data!!
                val usuario = persistirSesionYSincronizar(
                    userDto = authData.usuario,
                    token = authData.token,
                    plainPasswordForLocalHash = cleanPassword
                )
                return Result.success(usuario)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "Código/correo o contraseña no válidos"
                return Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Fallo de red al autenticar contra VPS, verificando caché Room: ${e.message}")
        }

        // Fallback Offline: Buscar usuario en Room por código o correo y verificar hash local
        val usuarioEntity = usuarioDao.getUsuarioByCodigo(cleanCodigo)
            ?: usuarioDao.getUsuarioByEmail(cleanCodigo)
        if (usuarioEntity == null || !PasswordHasher.verify(cleanPassword, usuarioEntity.password)) {
            return Result.failure(Exception("Sin conexión al servidor o credenciales no válidas localmente"))
        }

        if (!usuarioEntity.activo) {
            return Result.failure(Exception("Esta cuenta de usuario se encuentra inhabilitada"))
        }

        val usuario = usuarioEntity.toDomain()
        sessionManager.guardarSesion(usuario)
        return Result.success(usuario)
    }

    /**
     * Registro público de estudiante en el backend en VPS:
     * Código de 8 dígitos, correo real, primer nombre, primer apellido, carrera UNAMAD y teléfono.
     */
    suspend fun registrarEstudiante(
        codigo: String,
        password: String,
        nombre: String,
        apellido: String,
        carrera: String,
        telefono: String,
        email: String
    ): Result<Usuario> {
        try {
            val cleanPassword = password.trim()
            val req = RegisterEstudianteRequest(
                codigo = codigo.trim(),
                password = cleanPassword,
                nombre = nombre.trim(),
                apellido = apellido.trim(),
                carrera = carrera.trim(),
                telefono = telefono.trim(),
                email = email.trim().lowercase(Locale.ROOT)
            )

            val response = apiService.register(req)
            if (response.isSuccessful && response.body()?.data != null) {
                val authData = response.body()!!.data!!
                val usuario = persistirSesionYSincronizar(
                    userDto = authData.usuario,
                    token = authData.token,
                    plainPasswordForLocalHash = cleanPassword
                )
                return Result.success(usuario)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo completar el registro de estudiante"
                return Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            return Result.failure(Exception("Error de conexión al registrar estudiante: ${e.message}"))
        }
    }

    /**
     * Solicita el envío de un código OTP de 6 dígitos al correo real (requiere conexión al servidor).
     */
    suspend fun solicitarRecuperacionPassword(identificador: String): Result<ForgotPasswordResponseData> {
        return try {
            val response = apiService.forgotPassword(ForgotPasswordRequest(identificador.trim()))
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo enviar el código de verificación"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet con el servidor para recuperar tu contraseña."))
        }
    }

    /**
     * Verifica el código OTP de 6 dígitos y restablece la contraseña en el servidor.
     */
    suspend fun restablecerPasswordConOtp(
        identificador: String,
        codigoOtp: String,
        nuevaPassword: String
    ): Result<String> {
        return try {
            val response = apiService.resetPassword(
                ResetPasswordRequest(
                    identificador = identificador.trim(),
                    codigoOtp = codigoOtp.trim(),
                    nuevaPassword = nuevaPassword.trim()
                )
            )
            if (response.isSuccessful) {
                val msg = response.body()?.message ?: "Contraseña restablecida exitosamente"
                Result.success(msg)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo verificar el código OTP"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet con el servidor para restablecer la contraseña."))
        }
    }

    /**
     * Cambia la contraseña del usuario autenticado (también limpia debeCambiarPassword tras reset temporal).
     */
    suspend fun cambiarPassword(passwordActual: String?, nuevaPassword: String): Result<Usuario> {
        return try {
            val cleanNew = nuevaPassword.trim()
            val response = apiService.changePassword(
                ChangePasswordRequest(
                    passwordActual = passwordActual?.trim()?.takeIf { it.isNotEmpty() },
                    nuevaPassword = cleanNew
                )
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val updatedDto = response.body()!!.data!!
                val updated = updatedDto.toDomainUser()
                usuarioDao.updatePasswordAndFlag(
                    id = updated.id,
                    password = PasswordHasher.hash(cleanNew),
                    debeCambiarPassword = false
                )
                sessionManager.guardarSesion(updated)
                Result.success(updated)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo actualizar la contraseña"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet para actualizar la contraseña."))
        }
    }

    /**
     * Actualiza el correo electrónico del usuario autenticado y lo refleja en Room/SessionManager.
     */
    suspend fun actualizarEmail(nuevoEmail: String, passwordActual: String?): Result<Usuario> {
        return try {
            val cleanEmail = nuevoEmail.trim().lowercase(Locale.ROOT)
            val response = apiService.updateMyEmail(
                UpdateEmailRequest(
                    nuevoEmail = cleanEmail,
                    passwordActual = passwordActual?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val updated = response.body()!!.data!!.toDomainUser()
                usuarioDao.updateEmail(updated.id, updated.email)
                sessionManager.actualizarEmail(updated.email)
                Result.success(updated)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo actualizar el correo electrónico"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet para cambiar tu correo electrónico."))
        }
    }

    /**
     * Autenticación con token ID de Google OAuth 2.0 (requiere servidor en línea).
     */
    suspend fun autenticarConGoogle(idToken: String): Result<GoogleLoginResult> {
        return try {
            val response = apiService.googleAuth(GoogleAuthRequest(idToken))
            if (response.isSuccessful && response.body()?.data != null) {
                val data = response.body()!!.data!!
                if (data.needsRegistration) {
                    val profile = data.googleProfile
                        ?: return Result.failure(Exception("Google no retornó el correo verificado de la cuenta."))
                    Result.success(
                        GoogleLoginResult.NeedsRegistration(
                            idToken = idToken,
                            email = profile.email,
                            nombre = profile.nombre,
                            apellido = profile.apellido
                        )
                    )
                } else {
                    val userDto = data.usuario
                        ?: return Result.failure(Exception("Respuesta incompleta del servidor al validar Google."))
                    val usuario = persistirSesionYSincronizar(
                        userDto = userDto,
                        token = data.token,
                        plainPasswordForLocalHash = null
                    )
                    Result.success(GoogleLoginResult.Authenticated(usuario))
                }
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo iniciar sesión con Google"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet para iniciar sesión con Google."))
        }
    }

    /**
     * Completa el registro académico de un estudiante autenticado mediante Google.
     */
    suspend fun completarRegistroGoogle(
        idToken: String,
        codigo: String,
        nombre: String,
        apellido: String,
        carrera: String,
        telefono: String
    ): Result<Usuario> {
        return try {
            val response = apiService.googleComplete(
                GoogleCompleteRequest(
                    idToken = idToken,
                    codigo = codigo.trim(),
                    nombre = nombre.trim(),
                    apellido = apellido.trim(),
                    carrera = carrera.trim(),
                    telefono = telefono.trim()
                )
            )
            if (response.isSuccessful && response.body()?.data?.usuario != null) {
                val data = response.body()!!.data!!
                val usuario = persistirSesionYSincronizar(
                    userDto = data.usuario!!,
                    token = data.token,
                    plainPasswordForLocalHash = null
                )
                Result.success(usuario)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo completar el registro con Google"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión a internet para completar el registro con Google."))
        }
    }

    /**
     * Administración (Solo ADMIN): buscar usuarios de cualquier rol para soporte de accesos.
     */
    suspend fun buscarUsuariosAdmin(query: String?): Result<List<Usuario>> {
        return try {
            val response = apiService.buscarUsuariosAdmin(query?.trim()?.takeIf { it.isNotEmpty() })
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!.map { it.toDomainUser() })
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo consultar la lista de usuarios"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión con el servidor para buscar usuarios."))
        }
    }

    /**
     * Administración (Solo ADMIN): genera contraseña temporal y exige cambio al ingresar.
     */
    suspend fun restablecerPasswordPorAdmin(usuarioId: Long): Result<AdminResetPasswordResponseData> {
        return try {
            val response = apiService.resetPasswordAdmin(usuarioId)
            if (response.isSuccessful && response.body()?.data != null) {
                Result.success(response.body()!!.data!!)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo restablecer la contraseña del usuario"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión con el servidor para restablecer contraseñas."))
        }
    }

    /**
     * Administración (Solo ADMIN): crea un usuario de personal (BIBLIOTECARIO o ADMIN) en PostgreSQL.
     */
    suspend fun crearPersonalPorAdmin(
        codigo: String,
        password: String,
        nombre: String,
        apellido: String,
        carreraOArea: String,
        telefono: String,
        email: String,
        rol: RolUsuario
    ): Result<Usuario> {
        if (rol != RolUsuario.BIBLIOTECARIO && rol != RolUsuario.ADMIN) {
            return Result.failure(Exception("Solo se pueden crear cuentas con rol BIBLIOTECARIO o ADMIN."))
        }
        return try {
            val cleanPassword = password.trim()
            val response = apiService.crearPersonalAdmin(
                CrearPersonalRequest(
                    codigo = codigo.trim(),
                    password = cleanPassword,
                    nombre = nombre.trim(),
                    apellido = apellido.trim(),
                    carreraOArea = carreraOArea.trim(),
                    telefono = telefono.trim().ifBlank { null },
                    email = email.trim().lowercase(Locale.ROOT),
                    rol = rol.name
                )
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val usuario = response.body()!!.data!!.toDomainUser()
                usuarioDao.insertUsuario(
                    UsuarioEntity(
                        id = usuario.id,
                        codigo = usuario.codigo,
                        password = PasswordHasher.hash(cleanPassword),
                        nombre = usuario.nombre,
                        apellidos = usuario.apellidos,
                        carreraOArea = usuario.carreraOArea,
                        telefono = usuario.telefono,
                        email = usuario.email,
                        rol = usuario.rol.name,
                        activo = usuario.activo,
                        debeCambiarPassword = usuario.debeCambiarPassword,
                        googleVinculado = usuario.googleVinculado
                    )
                )
                Result.success(usuario)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo crear la cuenta de personal (${response.code()})"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión con el servidor para crear personal."))
        }
    }

    /**
     * Administración (Solo ADMIN): corrige el correo electrónico de un usuario.
     */
    suspend fun actualizarEmailPorAdmin(usuarioId: Long, nuevoEmail: String): Result<Usuario> {
        return try {
            val response = apiService.actualizarEmailAdmin(
                usuarioId = usuarioId,
                request = AdminUpdateEmailRequest(nuevoEmail.trim().lowercase(Locale.ROOT))
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val updated = response.body()!!.data!!.toDomainUser()
                usuarioDao.updateEmail(updated.id, updated.email)
                Result.success(updated)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo actualizar el correo del usuario"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Se requiere conexión con el servidor para actualizar correos."))
        }
    }

    suspend fun obtenerUsuarioActual(): Usuario? {
        val codigo = sessionManager.obtenerCodigoSesion() ?: return null
        return usuarioDao.getUsuarioByCodigo(codigo)?.toDomain()
    }

    suspend fun obtenerUsuarioPorCodigo(codigo: String): Usuario? {
        return usuarioDao.getUsuarioByCodigo(codigo.trim())?.toDomain()
    }

    fun obtenerAuthToken(): String? = sessionManager.getAuthToken()

    fun cerrarSesion() {
        sessionManager.cerrarSesion()
    }

    // -------------------------------------------------------------------------
    // CATÁLOGO DE LIBROS Y SINCRONIZACIÓN
    // -------------------------------------------------------------------------

    val todosLosLibros: Flow<List<Libro>> = libroDao.getAllLibros().map { list ->
        list.map { it.toDomain() }
    }

    val categorias: Flow<List<String>> = libroDao.getAllCategorias()

    fun buscarLibros(query: String): Flow<List<Libro>> {
        return libroDao.searchLibros(query).map { list -> list.map { it.toDomain() } }
    }

    /**
     * Sincroniza todo el catálogo paginado del backend en VPS con la base de datos Room local.
     */
    suspend fun sincronizarLibros(): Result<Int> = syncMutex.withLock {
        sincronizarLibrosInternal()
    }

    private suspend fun sincronizarLibrosInternal(): Result<Int> {
        try {
            val remoteBooks = mutableListOf<LibroRemoteDto>()
            var page = 1
            var totalPaginas = 1
            val maxPages = 20

            do {
                val response = apiService.getLibros(page = page, limit = 200)
                val pageData = response.body()?.data
                if (!response.isSuccessful || pageData == null) {
                    if (page == 1) {
                        return Result.failure(Exception("No se pudo conectar con el servidor"))
                    }
                    break
                }
                remoteBooks.addAll(pageData.libros)
                totalPaginas = pageData.totalPaginas.coerceAtLeast(1)
                page++
            } while (page <= totalPaginas && page <= maxPages)

            val entities = remoteBooks.map { dto ->
                // Resolver y sanear URL para streaming/descarga evitando inconsistencias del seeder
                val pdfUrl = PdfUrlResolver.resolverUrlPdf(
                    rawUrl = dto.archivoUrl,
                    categoria = dto.categoria,
                    titulo = dto.titulo
                )

                LibroEntity(
                    id = dto.id,
                    titulo = dto.titulo,
                    autor = dto.autor,
                    categoria = dto.categoria,
                    isbn = dto.isbn,
                    descripcion = dto.resumen ?: "Recurso digital UNAMAD.",
                    formato = dto.formato,
                    ejemplaresTotales = dto.ejemplaresTotales,
                    ejemplaresDisponibles = dto.ejemplaresDisponibles,
                    ubicacion = dto.ubicacion,
                    archivoUrl = pdfUrl,
                    tamanoMb = dto.tamanoMb,
                    portadaUrl = dto.portadaUrl?.takeIf { it.isNotBlank() }
                        ?: resolverPortadaLocal(dto.isbn, dto.titulo)
                )
            }

            libroDao.insertAll(entities)
            if (entities.isNotEmpty()) {
                libroDao.deleteRemovedLibrosSafely(entities.map { it.id })
            }
            Log.d("BibliotecaRepo", "Sincronizados ${entities.size} libros desde el VPS hacia Room")
            return Result.success(entities.size)
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "No se pudo sincronizar catálogo con VPS (usando caché Room): ${e.message}")
        }
        return Result.failure(Exception("No se pudo conectar con el servidor"))
    }

    private fun PrestamoRemoteDto.toEntity(): PrestamoEntity = PrestamoEntity(
        id = id,
        libroId = libroId,
        nombreLector = nombreLector,
        codigoLector = codigoLector,
        carreraOArea = carreraOArea,
        telefonoLector = telefonoLector ?: "",
        fechaPrestamo = parseDateMillis(fechaPrestamo),
        fechaDevolucionEstimada = parseDateMillis(fechaDevolucionEstimada),
        fechaDevolucionReal = fechaDevolucionReal?.let { parseDateMillis(it) },
        estado = estado,
        notas = notas ?: ""
    )

    private fun MultaRemoteDto.toEntity(): MultaEntity = MultaEntity(
        id = id,
        prestamoId = prestamoId,
        usuarioId = usuarioId,
        codigoEstudiante = codigoEstudiante,
        nombreEstudiante = nombreEstudiante,
        tituloLibro = tituloLibro,
        diasRetraso = diasRetraso,
        montoTotal = montoTotal,
        estado = estado,
        fechaGeneracion = parseDateMillis(fechaGeneracion),
        fechaPago = fechaPago?.let { parseDateMillis(it) },
        observaciones = observaciones ?: ""
    )

    /**
     * Sincroniza y reconcilia solicitudes, préstamos y multas desde el VPS según el rol autenticado.
     */
    suspend fun sincronizarDatosOperativos(usuario: Usuario): Result<Unit> = syncMutex.withLock {
        sincronizarDatosOperativosInternal(usuario)
    }

    /**
     * Sincronización selectiva disparada por eventos SSE en tiempo real o retorno a primer plano.
     */
    suspend fun sincronizarPorScope(scope: RealtimeScope, usuario: Usuario): Result<Unit> = syncMutex.withLock {
        when (scope) {
            RealtimeScope.LIBROS -> sincronizarLibrosInternal().map { Unit }
            RealtimeScope.SOLICITUDES,
            RealtimeScope.PRESTAMOS,
            RealtimeScope.MULTAS -> sincronizarDatosOperativosInternal(usuario)
            RealtimeScope.ALL -> {
                val librosRes = sincronizarLibrosInternal()
                val opRes = sincronizarDatosOperativosInternal(usuario)
                if (librosRes.isSuccess && opRes.isSuccess) Result.success(Unit)
                else opRes.exceptionOrNull()?.let { Result.failure(it) }
                    ?: librosRes.exceptionOrNull()?.let { Result.failure(it) }
                    ?: Result.failure(Exception("No se pudo sincronizar"))
            }
        }
    }

    private suspend fun sincronizarDatosOperativosInternal(usuario: Usuario): Result<Unit> {
        if (sessionManager.getAuthToken().isNullOrBlank()) {
            return Result.failure(Exception("No hay token JWT activo para sincronizar datos operativos"))
        }

        return try {
            val validLibroIds = libroDao.getAllLibroIds().toSet()

            val solicitudesResp = if (usuario.esBibliotecario) {
                apiService.getSolicitudes()
            } else {
                apiService.getMisSolicitudes()
            }
            if (solicitudesResp.isSuccessful && solicitudesResp.body()?.data != null) {
                val entities = solicitudesResp.body()!!.data!!
                    .filter { it.libroId in validLibroIds }
                    .map { dto ->
                        SolicitudPrestamoEntity(
                            id = dto.id,
                            usuarioId = dto.usuarioId,
                            libroId = dto.libroId,
                            codigoEstudiante = dto.codigoEstudiante,
                            nombreEstudiante = dto.nombreEstudiante,
                            carreraEstudiante = dto.carreraEstudiante,
                            telefonoEstudiante = dto.telefonoEstudiante,
                            fechaSolicitud = parseDateMillis(dto.fechaSolicitud),
                            estado = dto.estado,
                            motivoRechazo = dto.motivoRechazo,
                            fechaRespuesta = dto.fechaRespuesta?.let { parseDateMillis(it) },
                            diasSolicitados = dto.diasSolicitados,
                            notas = dto.notas ?: ""
                        )
                    }
                solicitudPrestamoDao.deleteAllSolicitudes()
                if (entities.isNotEmpty()) {
                    solicitudPrestamoDao.insertAll(entities)
                }
            }

            val prestamosResp = if (usuario.esBibliotecario) {
                apiService.getPrestamos()
            } else {
                apiService.getMisPrestamos()
            }
            val remotePrestamos = if (prestamosResp.isSuccessful) prestamosResp.body()?.data else null

            val remoteMultas: List<MultaRemoteDto>? = if (usuario.esBibliotecario) {
                val multasResp = apiService.getMultas()
                if (multasResp.isSuccessful) multasResp.body()?.data?.multas else null
            } else {
                val solvenciaResp = apiService.getMiSolvencia()
                if (solvenciaResp.isSuccessful) solvenciaResp.body()?.data?.multas else null
            }

            if (remotePrestamos != null && remoteMultas != null) {
                val prestamoEntities = remotePrestamos
                    .filter { it.libroId in validLibroIds }
                    .map { it.toEntity() }
                multaDao.deleteAllMultas()
                prestamoDao.deleteAllPrestamos()
                if (prestamoEntities.isNotEmpty()) {
                    prestamoDao.insertAll(prestamoEntities)
                }

                val validPrestamoIds = prestamoDao.getAllPrestamoIds().toSet()
                val multaEntities = remoteMultas
                    .filter { it.prestamoId in validPrestamoIds }
                    .map { it.toEntity() }
                if (multaEntities.isNotEmpty()) {
                    multaDao.insertAll(multaEntities)
                }
            } else if (remotePrestamos != null) {
                val prestamoEntities = remotePrestamos
                    .filter { it.libroId in validLibroIds }
                    .map { it.toEntity() }
                if (prestamoEntities.isNotEmpty()) {
                    prestamoDao.insertAll(prestamoEntities)
                }
            } else if (remoteMultas != null) {
                val validPrestamoIds = prestamoDao.getAllPrestamoIds().toSet()
                val multaEntities = remoteMultas
                    .filter { it.prestamoId in validPrestamoIds }
                    .map { it.toEntity() }
                multaDao.deleteAllMultas()
                if (multaEntities.isNotEmpty()) {
                    multaDao.insertAll(multaEntities)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "No se pudieron sincronizar datos operativos con VPS: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun guardarLibro(libro: Libro): Result<Long> {
        val isbnSeguro = libro.isbn.trim().ifBlank { "UNAMAD-${System.currentTimeMillis()}" }
        val ubicacionSegura = if (libro.formato == FormatoLibro.DIGITAL) {
            "Repositorio Digital UNAMAD"
        } else {
            libro.ubicacion.trim().ifBlank { "Estante General UNAMAD" }
        }
        val portadaSegura = libro.portadaUrl.ifBlank {
            resolverPortadaLocal(isbnSeguro, libro.titulo)
        }

        val request = CrearLibroManualRequest(
            titulo = libro.titulo.trim(),
            autor = libro.autor.trim(),
            categoria = libro.categoria.trim(),
            isbn = isbnSeguro,
            formato = libro.formato.name,
            ejemplaresTotales = libro.ejemplaresTotales,
            ejemplaresDisponibles = libro.ejemplaresDisponibles,
            ubicacion = ubicacionSegura,
            archivoUrl = libro.archivoUrl.trim().ifBlank { null },
            portadaUrl = portadaSegura.ifBlank { null },
            resumen = libro.descripcion.trim().ifBlank { null }
        )

        try {
            val response = if (libro.id == 0L) {
                apiService.crearLibroManual(request)
            } else {
                apiService.actualizarLibro(libro.id, request)
            }

            if (response.isSuccessful && response.body()?.data != null) {
                val dto = response.body()!!.data!!
                val savedEntity = LibroEntity(
                    id = dto.id,
                    titulo = dto.titulo,
                    autor = dto.autor,
                    categoria = dto.categoria,
                    isbn = dto.isbn,
                    descripcion = dto.resumen ?: libro.descripcion,
                    formato = dto.formato,
                    ejemplaresTotales = dto.ejemplaresTotales,
                    ejemplaresDisponibles = dto.ejemplaresDisponibles,
                    ubicacion = dto.ubicacion,
                    archivoUrl = dto.archivoUrl,
                    tamanoMb = dto.tamanoMb,
                    portadaUrl = dto.portadaUrl?.takeIf { it.isNotBlank() }
                        ?: resolverPortadaLocal(dto.isbn, dto.titulo)
                )
                libroDao.insertLibro(savedEntity)
                return Result.success(dto.id)
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo guardar el libro en el servidor (${response.code()})"
                return Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Fallo de red al guardar libro en VPS, usando caché Room: ${e.message}")
        }

        val entity = LibroEntity.fromDomain(
            libro.copy(
                isbn = isbnSeguro,
                ubicacion = ubicacionSegura,
                portadaUrl = portadaSegura
            )
        )
        val localId = if (libro.id == 0L) {
            libroDao.insertLibro(entity)
        } else {
            libroDao.updateLibro(entity)
            libro.id
        }
        return Result.success(localId)
    }

    suspend fun eliminarLibro(libro: Libro): Result<Unit> {
        try {
            val response = apiService.deleteLibro(libro.id)
            if (!response.isSuccessful) {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo eliminar el libro en el servidor (${response.code()})"
                return Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Eliminación remota sin conexión, procediendo localmente: ${e.message}")
        }
        libroDao.deleteLibro(LibroEntity.fromDomain(libro))
        return Result.success(Unit)
    }

    // -------------------------------------------------------------------------
    // SISTEMA DE SOLICITUDES DE PRÉSTAMO
    // -------------------------------------------------------------------------

    val todasLasSolicitudes: Flow<List<SolicitudPrestamo>> =
        solicitudPrestamoDao.getAllSolicitudesConLibro().map { list ->
            list.map { mapearSolicitud(it) }
        }

    val solicitudesPendientes: Flow<List<SolicitudPrestamo>> =
        solicitudPrestamoDao.getSolicitudesPendientesConLibro().map { list ->
            list.map { mapearSolicitud(it) }
        }

    val conteoSolicitudesPendientes: Flow<Int> = solicitudPrestamoDao.countPendientes()

    fun solicitudesPorEstudiante(codigoEstudiante: String): Flow<List<SolicitudPrestamo>> {
        return solicitudPrestamoDao.getSolicitudesPorEstudiante(codigoEstudiante.trim()).map { list ->
            list.map { mapearSolicitud(it) }
        }
    }

    private fun mapearSolicitud(item: SolicitudWithLibroInfo): SolicitudPrestamo {
        val estadoEnum = try {
            EstadoSolicitud.valueOf(item.estado)
        } catch (e: Exception) {
            EstadoSolicitud.PENDIENTE
        }

        return SolicitudPrestamo(
            id = item.id,
            usuarioId = item.usuarioId,
            libroId = item.libroId,
            codigoEstudiante = item.codigoEstudiante,
            nombreEstudiante = item.nombreEstudiante,
            carreraEstudiante = item.carreraEstudiante ?: "",
            telefonoEstudiante = item.telefonoEstudiante ?: "",
            tituloLibro = item.libroTitulo ?: "",
            autorLibro = item.libroAutor ?: "",
            fechaSolicitud = item.fechaSolicitud,
            estado = estadoEnum,
            motivoRechazo = item.motivoRechazo,
            fechaRespuesta = item.fechaRespuesta,
            diasSolicitados = item.diasSolicitados,
            notas = item.notas ?: ""
        )
    }

    /**
     * Emisión de solicitud con evaluación del candado de solvencia en el VPS
     */
    suspend fun crearSolicitudPrestamo(
        libroId: Long,
        usuario: Usuario,
        dias: Int = 7,
        notas: String = ""
    ): Result<Long> {
        // Intentar registrar en el VPS para evaluar solvencia
        try {
            val response = apiService.crearSolicitud(
                SolicitudRequest(
                    libroId = libroId,
                    diasSolicitados = dias,
                    notas = notas.trim().ifBlank { null }
                )
            )

            if (response.isSuccessful && response.body()?.data != null) {
                val data = response.body()!!.data!!
                val entity = SolicitudPrestamoEntity(
                    id = data.id,
                    usuarioId = usuario.id,
                    libroId = libroId,
                    codigoEstudiante = usuario.codigo,
                    nombreEstudiante = usuario.nombreCompleto,
                    carreraEstudiante = usuario.carreraOArea,
                    telefonoEstudiante = usuario.telefono,
                    fechaSolicitud = parseDateMillis(data.fechaSolicitud),
                    estado = EstadoSolicitud.PENDIENTE.name,
                    diasSolicitados = dias,
                    notas = notas.trim()
                )
                solicitudPrestamoDao.insertSolicitud(entity)
                return Result.success(data.id)
            } else if (response.code() == 403) {
                // Candado de solvencia activado en el servidor
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "Cuenta no solvente: Tienes multas pendientes de pago por mora en ventanilla."
                return Result.failure(Exception(errorMsg))
            } else {
                val errorMsg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo registrar la solicitud"
                return Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Fallo de conexión al enviar solicitud al VPS: ${e.message}")
        }

        // Fallback Local con verificación estricta de solvencia en Room
        val multasPendientesCount = multaDao.countMultasPendientesDirect(usuario.codigo)
        if (multasPendientesCount > 0) {
            return Result.failure(Exception("Cuenta no solvente: Tienes $multasPendientesCount multa(s) pendiente(s) de pago en ventanilla."))
        }

        val prestamosVencidosCount = prestamoDao.countPrestamosVencidosDirect(usuario.codigo, System.currentTimeMillis())
        if (prestamosVencidosCount > 0) {
            return Result.failure(Exception("Cuenta no solvente: Tienes $prestamosVencidosCount préstamo(s) vencido(s) pendiente(s) de devolución."))
        }

        val libro = libroDao.getLibroById(libroId)
            ?: return Result.failure(Exception("Libro no encontrado en catálogo"))

        if (libro.formato == FormatoLibro.DIGITAL.name) {
            return Result.failure(Exception("Los libros digitales no requieren solicitud física. Puedes leerlos directamente en PDF."))
        }

        if (libro.ejemplaresDisponibles <= 0) {
            return Result.failure(Exception("En este momento no hay ejemplares físicos disponibles para préstamo."))
        }

        if (solicitudPrestamoDao.countSolicitudPendienteLibroDirect(usuario.codigo, libroId) > 0) {
            return Result.failure(Exception("Ya tienes una solicitud pendiente para este libro."))
        }

        if (prestamoDao.countPrestamoActivoLibroDirect(usuario.codigo, libroId) > 0) {
            return Result.failure(Exception("Ya tienes un ejemplar de este libro en préstamo activo."))
        }

        val entity = SolicitudPrestamoEntity(
            usuarioId = usuario.id,
            libroId = libroId,
            codigoEstudiante = usuario.codigo,
            nombreEstudiante = usuario.nombreCompleto,
            carreraEstudiante = usuario.carreraOArea,
            telefonoEstudiante = usuario.telefono,
            fechaSolicitud = System.currentTimeMillis(),
            estado = EstadoSolicitud.PENDIENTE.name,
            diasSolicitados = dias,
            notas = notas.trim()
        )

        val id = solicitudPrestamoDao.insertSolicitud(entity)
        return Result.success(id)
    }

    suspend fun aprobarSolicitud(solicitudId: Long): Result<Long> {
        try {
            val response = apiService.aprobarSolicitud(solicitudId)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                val remotePrestamo = data.prestamo
                val remoteSolicitud = data.solicitud

                prestamoDao.insertPrestamo(remotePrestamo.toEntity())

                val libroLocal = libroDao.getLibroById(remotePrestamo.libroId)
                if (libroLocal != null && libroLocal.formato != FormatoLibro.DIGITAL.name) {
                    libroDao.decrementarStock(remotePrestamo.libroId)
                }

                solicitudPrestamoDao.actualizarEstado(
                    id = solicitudId,
                    nuevoEstado = EstadoSolicitud.APROBADA.name,
                    fechaRespuesta = parseDateMillis(remoteSolicitud.fechaRespuesta),
                    motivo = null
                )

                return Result.success(remotePrestamo.id)
            } else {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo aprobar la solicitud en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Error de red al aprobar en VPS, procesando localmente: ${e.message}")
        }

        val solicitud = solicitudPrestamoDao.getSolicitudById(solicitudId)
            ?: return Result.failure(Exception("Solicitud no encontrada"))

        if (solicitud.estado != EstadoSolicitud.PENDIENTE.name) {
            return Result.failure(Exception("La solicitud ya fue procesada anteriormente"))
        }

        val libro = libroDao.getLibroById(solicitud.libroId)
            ?: return Result.failure(Exception("El libro solicitado ya no existe en el catálogo"))

        if (libro.formato == FormatoLibro.DIGITAL.name) {
            return Result.failure(Exception("Este libro es 100% digital y no requiere préstamo físico."))
        }

        if (libro.ejemplaresDisponibles <= 0) {
            return Result.failure(Exception("No hay ejemplares físicos disponibles para aprobar esta solicitud"))
        }

        val now = System.currentTimeMillis()
        if (multaDao.countMultasPendientesDirect(solicitud.codigoEstudiante) > 0) {
            return Result.failure(Exception("No se puede aprobar: el estudiante tiene multas pendientes de pago."))
        }
        if (prestamoDao.countPrestamosVencidosDirect(solicitud.codigoEstudiante, now) > 0) {
            return Result.failure(Exception("No se puede aprobar: el estudiante tiene préstamos vencidos sin devolver."))
        }

        val plazoMillis = solicitud.diasSolicitados.toLong() * 24L * 60 * 60 * 1000
        val fechaEstimada = now + plazoMillis

        val prestamo = PrestamoEntity(
            libroId = solicitud.libroId,
            nombreLector = solicitud.nombreEstudiante,
            codigoLector = solicitud.codigoEstudiante,
            carreraOArea = solicitud.carreraEstudiante,
            telefonoLector = solicitud.telefonoEstudiante,
            fechaPrestamo = now,
            fechaDevolucionEstimada = fechaEstimada,
            estado = EstadoPrestamo.ACTIVO.name,
            notas = "Aprobado desde solicitud #${solicitud.id}. ${solicitud.notas}".trim()
        )
        val prestamoId = prestamoDao.insertPrestamo(prestamo)

        if (libro.formato != FormatoLibro.DIGITAL.name) {
            libroDao.decrementarStock(solicitud.libroId)
        }

        solicitudPrestamoDao.actualizarEstado(
            id = solicitudId,
            nuevoEstado = EstadoSolicitud.APROBADA.name,
            fechaRespuesta = now,
            motivo = null
        )

        return Result.success(prestamoId)
    }

    suspend fun rechazarSolicitud(solicitudId: Long, motivo: String): Result<Unit> {
        val motivoLimpio = motivo.trim().ifBlank {
            "Solicitud no aprobada por administración de biblioteca."
        }

        try {
            val response = apiService.rechazarSolicitud(solicitudId, RechazoRequest(motivoLimpio))
            if (!response.isSuccessful) {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo rechazar la solicitud en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Error de red al rechazar en VPS, procesando localmente: ${e.message}")
        }

        solicitudPrestamoDao.actualizarEstado(
            id = solicitudId,
            nuevoEstado = EstadoSolicitud.RECHAZADA.name,
            fechaRespuesta = System.currentTimeMillis(),
            motivo = motivoLimpio
        )

        return Result.success(Unit)
    }

    suspend fun cancelarSolicitud(solicitudId: Long): Result<Unit> {
        try {
            val response = apiService.cancelarSolicitud(solicitudId)
            if (!response.isSuccessful) {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo cancelar la solicitud en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Error de red al cancelar en VPS, procesando localmente: ${e.message}")
        }

        solicitudPrestamoDao.actualizarEstado(
            id = solicitudId,
            nuevoEstado = EstadoSolicitud.CANCELADA.name,
            fechaRespuesta = System.currentTimeMillis(),
            motivo = "Cancelada voluntariamente por el estudiante."
        )

        return Result.success(Unit)
    }

    // -------------------------------------------------------------------------
    // SISTEMA DE MULTAS Y PENALIZACIONES
    // -------------------------------------------------------------------------

    val todasLasMultas: Flow<List<Multa>> = multaDao.getAllMultas().map { list ->
        list.map { it.toDomain() }
    }

    val multasPendientes: Flow<List<Multa>> = multaDao.getMultasPendientes().map { list ->
        list.map { it.toDomain() }
    }

    val totalMultasPendientesCount: Flow<Int> = multaDao.countMultasPendientes()
    val totalMontoMultasPendientes: Flow<Double> = multaDao.sumMontoMultasPendientes()

    fun multasPorEstudiante(codigo: String): Flow<List<Multa>> {
        return multaDao.getMultasPorEstudiante(codigo.trim()).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun multasPendientesPorEstudiante(codigo: String): Flow<List<Multa>> {
        return multaDao.getMultasPendientesPorEstudiante(codigo.trim()).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun cobrarMulta(multaId: Long): Result<Unit> {
        try {
            val response = apiService.cobrarMulta(multaId)
            if (!response.isSuccessful) {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo registrar el cobro en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Error de red al cobrar en VPS, procesando localmente: ${e.message}")
        }

        multaDao.actualizarEstadoMulta(
            id = multaId,
            nuevoEstado = EstadoMulta.PAGADA.name,
            fechaPago = System.currentTimeMillis(),
            observaciones = "Pago registrado en ventanilla de biblioteca."
        )
        return Result.success(Unit)
    }

    suspend fun condonarMulta(multaId: Long, motivo: String): Result<Unit> {
        val motivoLimpio = motivo.trim().ifBlank { "Condonación autorizada por administración de biblioteca." }

        try {
            val response = apiService.condonarMulta(multaId, CondonarRequest(motivoLimpio))
            if (!response.isSuccessful) {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo condonar la multa en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Error de red al condonar en VPS, procesando localmente: ${e.message}")
        }

        multaDao.actualizarEstadoMulta(
            id = multaId,
            nuevoEstado = EstadoMulta.CONDONADA.name,
            fechaPago = System.currentTimeMillis(),
            observaciones = motivoLimpio
        )
        return Result.success(Unit)
    }

    // -------------------------------------------------------------------------
    // GESTIÓN DE PRÉSTAMOS
    // -------------------------------------------------------------------------

    val todosLosPrestamos: Flow<List<Prestamo>> = prestamoDao.getAllPrestamosConLibro().map { list ->
        list.map { item ->
            mapearPrestamoConEstado(item)
        }
    }

    val prestamosActivos: Flow<List<Prestamo>> = todosLosPrestamos.map { list ->
        list.filter { it.estado != EstadoPrestamo.DEVUELTO }
    }

    fun prestamosPorCodigoLector(codigoLector: String): Flow<List<Prestamo>> {
        return prestamoDao.getPrestamosPorCodigoLector(codigoLector).map { list ->
            list.map { mapearPrestamoConEstado(it) }
        }
    }

    private fun mapearPrestamoConEstado(item: com.example.biblioteca.data.local.dao.PrestamoWithLibroInfo): Prestamo {
        val now = System.currentTimeMillis()
        val estadoCalculado = when {
            item.estado == EstadoPrestamo.DEVUELTO.name -> EstadoPrestamo.DEVUELTO
            now > item.fechaDevolucionEstimada -> EstadoPrestamo.VENCIDO
            else -> EstadoPrestamo.ACTIVO
        }
        return Prestamo(
            id = item.id,
            libroId = item.libroId,
            tituloLibro = item.libroTitulo ?: "",
            autorLibro = item.libroAutor ?: "",
            nombreLector = item.nombreLector,
            codigoLector = item.codigoLector,
            carreraOArea = item.carreraOArea ?: "",
            telefonoLector = item.telefonoLector ?: "",
            fechaPrestamo = item.fechaPrestamo,
            fechaDevolucionEstimada = item.fechaDevolucionEstimada,
            fechaDevolucionReal = item.fechaDevolucionReal,
            estado = estadoCalculado,
            notas = item.notas ?: ""
        )
    }

    suspend fun registrarPrestamo(
        libroId: Long,
        nombreLector: String,
        codigoLector: String,
        carreraOArea: String,
        telefonoLector: String,
        diasPrestamo: Int = 7,
        notas: String
    ): Result<Long> {
        val cleanCodigo = codigoLector.trim()
        val cleanNombre = nombreLector.trim()
        val cleanCarrera = carreraOArea.trim()
        val cleanTelefono = telefonoLector.trim()
        val cleanNotas = notas.trim()

        // 1. Intentar registrar préstamo directo en el VPS
        try {
            val response = apiService.crearPrestamoDirecto(
                PrestamoDirectoRequest(
                    libroId = libroId,
                    codigoLector = cleanCodigo,
                    nombreLector = cleanNombre,
                    carreraOArea = cleanCarrera,
                    telefonoLector = cleanTelefono.ifBlank { null },
                    diasPrestamo = diasPrestamo,
                    notas = cleanNotas.ifBlank { null }
                )
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val dto = response.body()!!.data!!
                prestamoDao.insertPrestamo(
                    PrestamoEntity(
                        id = dto.id,
                        libroId = dto.libroId,
                        nombreLector = dto.nombreLector,
                        codigoLector = dto.codigoLector,
                        carreraOArea = dto.carreraOArea,
                        telefonoLector = dto.telefonoLector ?: "",
                        fechaPrestamo = parseDateMillis(dto.fechaPrestamo),
                        fechaDevolucionEstimada = parseDateMillis(dto.fechaDevolucionEstimada),
                        estado = dto.estado,
                        notas = dto.notas ?: ""
                    )
                )
                val libroLocal = libroDao.getLibroById(libroId)
                if (libroLocal != null && libroLocal.formato != FormatoLibro.DIGITAL.name) {
                    libroDao.decrementarStock(libroId)
                }
                return Result.success(dto.id)
            } else {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo registrar el préstamo en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Fallo de red al registrar préstamo en VPS, validando localmente: ${e.message}")
        }

        // 2. Fallback Offline en Room con verificación de disponibilidad y solvencia
        val libro = libroDao.getLibroById(libroId) ?: return Result.failure(Exception("Libro no encontrado"))

        if (libro.formato == FormatoLibro.DIGITAL.name) {
            return Result.failure(Exception("Este libro es 100% digital y no requiere préstamo físico."))
        }

        if (libro.ejemplaresDisponibles <= 0) {
            return Result.failure(Exception("No hay ejemplares disponibles para préstamo físico"))
        }

        val now = System.currentTimeMillis()
        if (multaDao.countMultasPendientesDirect(cleanCodigo) > 0) {
            return Result.failure(Exception("Lector no solvente: tiene multas pendientes de pago."))
        }
        if (prestamoDao.countPrestamosVencidosDirect(cleanCodigo, now) > 0) {
            return Result.failure(Exception("Lector no solvente: tiene préstamos vencidos sin devolver."))
        }
        if (prestamoDao.countPrestamoActivoLibroDirect(cleanCodigo, libroId) > 0) {
            return Result.failure(Exception("Este estudiante ya tiene un ejemplar de este libro en préstamo activo."))
        }

        val fechaDevolucionEstimada = now + (diasPrestamo.toLong() * 24L * 60 * 60 * 1000)
        val prestamo = PrestamoEntity(
            libroId = libroId,
            nombreLector = cleanNombre,
            codigoLector = cleanCodigo,
            carreraOArea = cleanCarrera,
            telefonoLector = cleanTelefono,
            fechaPrestamo = now,
            fechaDevolucionEstimada = fechaDevolucionEstimada,
            estado = EstadoPrestamo.ACTIVO.name,
            notas = cleanNotas
        )

        val id = prestamoDao.insertPrestamo(prestamo)

        if (libro.formato != FormatoLibro.DIGITAL.name) {
            libroDao.decrementarStock(libroId)
        }

        return Result.success(id)
    }

    suspend fun registrarDevolucion(prestamoId: Long, libroId: Long): Result<String> {
        // 1. Intentar registrar en el VPS para que aplique la mora del backend
        try {
            val response = apiService.devolverPrestamo(prestamoId)
            if (response.isSuccessful && response.body()?.data != null) {
                val data = response.body()!!.data!!

                prestamoDao.marcarDevolucion(
                    prestamoId = prestamoId,
                    fechaDevolucion = System.currentTimeMillis(),
                    nuevoEstado = EstadoPrestamo.DEVUELTO.name
                )
                libroDao.incrementarStock(libroId)

                // Si se generó multa en el backend, sincronizarla en Room
                if (data.multa != null) {
                    val m = data.multa
                    multaDao.insertMulta(
                        MultaEntity(
                            id = m.id,
                            prestamoId = m.prestamoId,
                            usuarioId = m.usuarioId,
                            codigoEstudiante = m.codigoEstudiante,
                            nombreEstudiante = m.nombreEstudiante,
                            tituloLibro = m.tituloLibro,
                            diasRetraso = m.diasRetraso,
                            montoTotal = m.montoTotal,
                            estado = m.estado,
                            fechaGeneracion = parseDateMillis(m.fechaGeneracion),
                            observaciones = m.observaciones ?: ""
                        )
                    )
                }

                return Result.success(data.mensaje)
            } else {
                val msg = extraerMensajeError(response.errorBody()?.string())
                    ?: "No se pudo registrar la devolución en el servidor (${response.code()})"
                return Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Log.w("BibliotecaRepo", "Devolución remota no disponible, procesando localmente en Room: ${e.message}")
        }

        // 2. Procesamiento local Room (Offline Fallback)
        val prestamo = prestamoDao.getPrestamoById(prestamoId)
            ?: return Result.failure(Exception("Préstamo no encontrado"))

        val now = System.currentTimeMillis()
        prestamoDao.marcarDevolucion(
            prestamoId = prestamoId,
            fechaDevolucion = now,
            nuevoEstado = EstadoPrestamo.DEVUELTO.name
        )

        libroDao.incrementarStock(libroId)

        var mensajeResultado = "Devolución registrada. Ejemplar devuelto al inventario."
        if (now > prestamo.fechaDevolucionEstimada) {
            val diff = now - prestamo.fechaDevolucionEstimada
            val dayMillis = 24L * 60 * 60 * 1000
            val diasRetraso = kotlin.math.max(1, (diff / dayMillis).toInt())
            val tarifaPorDia = 1.50
            val montoTotal = diasRetraso * tarifaPorDia

            val multaExistente = multaDao.getMultaByPrestamoId(prestamoId)
            if (multaExistente != null) {
                if (multaExistente.estado == EstadoMulta.PENDIENTE.name && diasRetraso > multaExistente.diasRetraso) {
                    multaDao.insertMulta(
                        multaExistente.copy(
                            diasRetraso = diasRetraso,
                            montoTotal = montoTotal,
                            observaciones = "Actualizada automáticamente a $diasRetraso día(s) de retraso al registrar devolución."
                        )
                    )
                    mensajeResultado = "Devolución con $diasRetraso día(s) de retraso. Multa actualizada a S/. ${String.format(Locale.US, "%.2f", montoTotal)}."
                } else {
                    mensajeResultado = "Devolución registrada con multa previa asociada (S/. ${String.format(Locale.US, "%.2f", multaExistente.montoTotal)})."
                }
            } else {
                val libro = libroDao.getLibroById(libroId)
                val tituloLibro = libro?.titulo ?: "Libro #$libroId"

                val multaEntity = MultaEntity(
                    prestamoId = prestamoId,
                    usuarioId = 0,
                    codigoEstudiante = prestamo.codigoLector,
                    nombreEstudiante = prestamo.nombreLector,
                    tituloLibro = tituloLibro,
                    diasRetraso = diasRetraso,
                    montoTotal = montoTotal,
                    estado = EstadoMulta.PENDIENTE.name,
                    fechaGeneracion = now,
                    observaciones = "Generada automáticamente por $diasRetraso día(s) de retraso en devolución."
                )
                multaDao.insertMulta(multaEntity)
                mensajeResultado = "Devolución con $diasRetraso día(s) de retraso. Se generó multa de S/. ${String.format(Locale.US, "%.2f", montoTotal)}."
            }
        }

        return Result.success(mensajeResultado)
    }

    // -------------------------------------------------------------------------
    // ESTADÍSTICAS Y DASHBOARD
    // -------------------------------------------------------------------------

    val estadisticas: Flow<BibliotecaStats> = combine(
        todosLosLibros,
        todosLosPrestamos,
        conteoSolicitudesPendientes,
        totalMultasPendientesCount,
        totalMontoMultasPendientes
    ) { libros, prestamos, pendientesCount, multasCount, multasMonto ->
        val totalTitulos = libros.size
        val totalEjemplaresFisicos = libros
            .filter { it.formato != FormatoLibro.DIGITAL }
            .sumOf { it.ejemplaresTotales }
        val totalDisponiblesFisicos = libros
            .filter { it.formato != FormatoLibro.DIGITAL }
            .sumOf { it.ejemplaresDisponibles }
        val totalLibrosDigitales = libros
            .count { it.formato == FormatoLibro.DIGITAL || it.formato == FormatoLibro.HIBRIDO }

        val prestamosActivosCount = prestamos.count { it.estado != EstadoPrestamo.DEVUELTO }
        val prestamosVencidosCount = prestamos.count { it.estado == EstadoPrestamo.VENCIDO }
        val totalDevueltosCount = prestamos.count { it.estado == EstadoPrestamo.DEVUELTO }

        BibliotecaStats(
            totalTitulos = totalTitulos,
            totalEjemplaresFisicos = totalEjemplaresFisicos,
            totalDisponiblesFisicos = totalDisponiblesFisicos,
            totalLibrosDigitales = totalLibrosDigitales,
            prestamosActivos = prestamosActivosCount,
            prestamosVencidos = prestamosVencidosCount,
            totalDevueltos = totalDevueltosCount,
            solicitudesPendientes = pendientesCount,
            totalMultasPendientesCount = multasCount,
            totalMontoMultasPendientes = multasMonto
        )
    }

    val reporteInstitucional: Flow<ReporteInstitucional> = combine(
        todosLosLibros,
        todosLosPrestamos,
        todasLasMultas
    ) { libros, prestamos, multas ->
        val totalLibros = libros.size
        val totalEjemplares = libros.filter { it.formato != FormatoLibro.DIGITAL }.sumOf { it.ejemplaresTotales }
        val totalPrestamosHistoricos = prestamos.size

        val devueltos = prestamos.filter { it.estado == EstadoPrestamo.DEVUELTO }
        val aTiempo = devueltos.count { d ->
            val real = d.fechaDevolucionReal ?: 0L
            real <= d.fechaDevolucionEstimada
        }
        val tasaDevolucion = if (devueltos.isEmpty()) 100 else ((aTiempo.toDouble() / devueltos.size) * 100).toInt()

        val totalRecaudado = multas.filter { it.estado == EstadoMulta.PAGADA }.sumOf { it.montoTotal }
        val totalCondonado = multas.filter { it.estado == EstadoMulta.CONDONADA }.sumOf { it.montoTotal }

        val prestamosPorLibro = prestamos.groupBy { it.libroId }
        val topLibros = prestamosPorLibro.mapNotNull { (libroId, lista) ->
            val libro = libros.find { it.id == libroId }
            libro?.let {
                LibroPopular(
                    libroId = it.id,
                    titulo = it.titulo,
                    autor = it.autor,
                    categoria = it.categoria,
                    totalPrestamos = lista.size
                )
            }
        }.sortedByDescending { it.totalPrestamos }.take(5)

        val prestamosPorCarrera = prestamos.filter { it.carreraOArea.isNotBlank() }.groupBy { it.carreraOArea }
        val totalConCarrera = prestamos.count { it.carreraOArea.isNotBlank() }
        val topCarreras = prestamosPorCarrera.map { (carrera, lista) ->
            val count = lista.size
            val pct = if (totalConCarrera == 0) 0f else (count.toFloat() / totalConCarrera)
            CarreraStats(
                carrera = carrera,
                totalPrestamos = count,
                porcentaje = pct
            )
        }.sortedByDescending { it.totalPrestamos }.take(5)

        ReporteInstitucional(
            totalLibros = totalLibros,
            totalEjemplares = totalEjemplares,
            totalPrestamosHistoricos = totalPrestamosHistoricos,
            tasaDevolucionATiempo = tasaDevolucion,
            totalRecaudadoMultas = totalRecaudado,
            totalMultasCondonadas = totalCondonado,
            topLibros = topLibros,
            topCarreras = topCarreras
        )
    }

    // -------------------------------------------------------------------------
    // INICIALIZACIÓN Y SINCRONIZACIÓN
    // -------------------------------------------------------------------------

    suspend fun verificarYPrecargarDatos(): Boolean {
        return try {
            // Intentar primero sincronizar los libros del VPS
            val syncResult = sincronizarLibros()
            if (syncResult.isFailure && libroDao.getCountDirect() == 0) {
                // Fallback offline si la base de datos está totalmente vacía
                recargarDatosIniciales()
            }
            syncResult.isSuccess
        } catch (e: Exception) {
            Log.e("BibliotecaRepo", "Error al verificar datos iniciales", e)
            if (libroDao.getCountDirect() == 0) {
                recargarDatosIniciales()
            }
            false
        }
    }

    suspend fun recargarDatosIniciales() {
        BibliotecaDatabase.populateInitialData(libroDao, prestamoDao, usuarioDao, solicitudPrestamoDao, multaDao)
    }

    private fun parseDateMillis(dateStr: String?): Long {
        if (dateStr.isNullOrBlank()) return System.currentTimeMillis()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US).apply {
                    if (pattern.endsWith("'Z'")) {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }
                }
                val date = format.parse(dateStr)
                if (date != null) return date.time
            } catch (_: Exception) { }
        }
        return System.currentTimeMillis()
    }

    private fun extraerMensajeError(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        return try {
            val json = gson.fromJson(rawBody, Map::class.java)
            json["message"]?.toString()
        } catch (e: Exception) {
            null
        }
    }

    fun obtenerThemeMode(): ThemeMode {
        return sessionManager.obtenerThemeMode()
    }

    fun guardarThemeMode(mode: ThemeMode) {
        sessionManager.guardarThemeMode(mode)
    }

    companion object {
        /** Resuelve el recurso drawable local oficial usando ISBN o título del libro. */
        internal fun resolverPortadaLocal(isbn: String, titulo: String): String {
            val cleanIsbn = isbn.trim()
            val titLower = titulo.lowercase(Locale.ROOT)
            return when {
                cleanIsbn == "978-607-15-0314-5" || "ingeniería de software" in titLower || "ingenieria de software" in titLower -> "portada_pressman"
                cleanIsbn == "978-612-4589-12-0" || "ecosistemas amazónicos" in titLower || "ecosistemas amazonicos" in titLower -> "portada_ecosistemas"
                cleanIsbn == "978-0672324536" || "estructuras de datos" in titLower -> "portada_lafore"
                cleanIsbn == "978-0073523323" || "bases de datos: diseño" in titLower || "bases de datos: diseno" in titLower -> "portada_silberschatz"
                cleanIsbn == "978-612-4589-33-5" || "biodiversidad y fauna" in titLower -> "portada_biodiversidad"
                cleanIsbn == "978-0307474728" || "cien años de soledad" in titLower -> "portada_marquez"
                cleanIsbn == "978-1456223960" || "metodología de la investigación científica" in titLower -> "portada_sampieri"
                else -> "" // Portada editorial dinámica con título y autor reales
            }
        }
    }
}
