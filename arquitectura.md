# Arquitectura de Software, Modelo de Datos y Flujos del Sistema
## Sistema Móvil Biblioteca UNAMAD

**Institución:** Universidad Nacional Amazónica de Madre de Dios (UNAMAD)  
**Proyecto:** Aplicación Móvil de Biblioteca Universitaria y Repositorio Digital  
**Versión del Sistema:** 3.0.0 (Producción / Room Database v7)  
**Patrón Arquitectónico:** Clean Architecture + MVVM + Unidirectional Data Flow (UDF)  

---

## 1. Principios y Patrones Arquitectónicos

La aplicación móvil de la Biblioteca UNAMAD está diseñada siguiendo los principios de **Clean Architecture** (Arquitectura Limpia) recomendados por Google para Android, organizada en tres capas concéntricas con desacoplamiento estricto y flujo unidireccional de datos:

```text
┌──────────────────────────────────────────────────────────────────┐
│                     CAPA DE PRESENTACIÓN (UI)                   │
│  Jetpack Compose + Material 3 + Navigation + BibliotecaViewModel │
└─────────────────────────────────┬────────────────────────────────┘
                                  │ Observa StateFlow / Emite Eventos
                                  ▼
┌──────────────────────────────────────────────────────────────────┐
│                     CAPA DE DOMINIO (Domain)                    │
│   Modelos Puros (Libro, Prestamo, Usuario, Solicitud, Multa)     │
└─────────────────────────────────▲────────────────────────────────┘
                                  │ Mapea entidades a dominio
                                  │
┌─────────────────────────────────┴────────────────────────────────┐
│                      CAPA DE DATOS (Data)                        │
│   BibliotecaRepository (SSOT) + SessionManager (SharedPreferences)│
│            Room Database v7 (DAOs + Entities SQLite)             │
└──────────────────────────────────────────────────────────────────┘
```

### 1.1. Separación de Responsabilidades (SoC)
1. **Capa de Presentación (UI Layer):** Implementada exclusivamente en **Jetpack Compose**. Las vistas son funciones composables declarativas y sin estado (`stateless` en su mayoría), que reciben eventos hacia arriba (*events up*) y consumen estado hacia abajo (*state down*).
2. **Capa de Dominio (Domain Layer):** Encapsula las reglas de negocio institucionales (cálculo de mora de S/. 1.50/día, solvencia del lector, disponibilidad de stock físico, plazos de préstamo).
3. **Capa de Datos (Data Layer):** Implementa el patrón **Repository** como la *Fuente Única de Verdad* (SSOT). Abstrae la persistencia relacional local (Room) y las preferencias de sesión (`SessionManager`).

### 1.2. Unidirectional Data Flow (UDF)
El estado de la aplicación fluye en un solo sentido:
- La base de datos SQLite emite cambios reactivos mediante `Flow<T>`.
- El repositorio combina y transforma dichos flujos hacia modelos de dominio.
- El `BibliotecaViewModel` expone estos flujos a través de `StateFlow<UiState>` utilizando el operador `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialValue)`.
- La UI en Compose se recompone automáticamente ante cada emisión de estado.
- Las acciones del usuario (taps, entradas de texto) son enviadas al ViewModel como llamadas a métodos estándar, ejecutadas en corrutinas de fondo (`Dispatchers.IO`).

---

## 2. Capa de Datos (Data Layer)

### 2.1. Persistencia Relacional con Room Database v7
La base de datos local `biblioteca_unamad_db` utiliza **Room 2.7.2** con compilador **KSP**.

#### Entidades SQLite:
1. **`usuarios` (`UsuarioEntity`):** Contiene la información de autenticación (contraseñas cacheadas con hash `SHA-256` con salt en local y `bcrypt` en servidor), correo electrónico real, banderas `debeCambiarPassword` y `googleVinculado`, y segregación por roles (`ESTUDIANTE`, `BIBLIOTECARIO`, `ADMIN`). El campo `codigo` posee índice único (`unique = true`).
2. **`libros` (`LibroEntity`):** Catálogo bibliográfico. Incluye control de ejemplares totales (`ejemplaresTotales`) y en estante (`ejemplaresDisponibles`), ubicación física y formatos (`FISICO`, `DIGITAL`, `HIBRIDO`).
3. **`solicitudes_prestamo` (`SolicitudPrestamoEntity`):** Solicitudes de préstamos físicos con llaves foráneas indexadas hacia `libros(id)`, registrando plazo solicitado, estado y motivo de rechazo dictaminado.
4. **`prestamos` (`PrestamoEntity`):** Préstamos físicos activos y devueltos. Llave foránea hacia `libros(id)`. Incluye fechas UNIX en milisegundos para cálculo de retraso.
5. **`multas` (`MultaEntity`):** Registro de penalizaciones por mora. Llave foránea hacia `prestamos(id)`. Registra días de atraso, importe en soles, fecha de cobro y observaciones de condonación.

### 2.2. Estrategia de Migraciones de Base de Datos
- **Evolución de esquema (`v1 → v7`):** La caché local `biblioteca_unamad_db` utiliza `fallbackToDestructiveMigration(dropAllTables = true)` respaldada por sincronización directa con PostgreSQL (fuente maestra en producción, que además incorpora la tabla `password_reset_tokens` para códigos OTP temporales) y re-siembra automática mediante `RoomDatabase.Callback.onCreate` / `populateInitialData`.

### 2.3. Seeding Inicial (`populateInitialData`)
Al inicializar o recargar la base de datos de respaldo offline, se ejecutan de manera idempotente:
- 4 cuentas de usuario institucionales (`ADMIN-01`, `BIBLIO-01`, `20230451`, `20220120`) con contraseñas protegidas por hash SHA-256.
- Los **7 libros oficiales de respaldo** (`IDs 101..107`) con portadas WebP locales vinculadas y enlaces reales al repositorio de PDFs.
- Préstamos iniciales de demostración (`id = 1, 2`), solicitudes (`id = 1, 2`) y multa inicial por mora (`id = 1`, 2 días de retraso).

---

## 3. Diagrama Entidad-Relación (Mermaid ERD)

```mermaid
erDiagram
    USUARIOS ||--o{ SOLICITUDES_PRESTAMO : "emite"
    USUARIOS ||--o{ PRESTAMOS : "solicita"
    USUARIOS ||--o{ MULTAS : "incurre"
    USUARIOS ||--o{ PASSWORD_RESET_TOKENS : "solicita OTP (PostgreSQL)"
    LIBROS ||--o{ SOLICITUDES_PRESTAMO : "es solicitado"
    LIBROS ||--o{ PRESTAMOS : "es prestado"
    PRESTAMOS ||--o| MULTAS : "genera por mora"

    USUARIOS {
        INTEGER id PK "autoincrement"
        TEXT codigo "UNIQUE, NOT NULL"
        TEXT password "NOT NULL"
        TEXT nombre "NOT NULL"
        TEXT apellidos "NOT NULL"
        TEXT carreraOArea "NOT NULL"
        TEXT telefono "NOT NULL"
        TEXT email "UNIQUE, NOT NULL"
        TEXT rol "ESTUDIANTE | BIBLIOTECARIO | ADMIN"
        INTEGER activo "BOOLEAN"
        INTEGER debeCambiarPassword "BOOLEAN"
        INTEGER googleVinculado "BOOLEAN"
        INTEGER fechaRegistro "UNIX TIMESTAMP"
    }

    PASSWORD_RESET_TOKENS {
        INTEGER id PK "Solo servidor PostgreSQL"
        INTEGER usuarioId FK "ref: usuarios.id"
        TEXT codeHash "SHA-256(usuarioId:otp)"
        DATETIME expiresAt "15 minutos"
        INTEGER attempts "Max 5 intentos"
        DATETIME usedAt "NULLABLE"
    }

    LIBROS {
        INTEGER id PK "autoincrement"
        TEXT titulo "NOT NULL"
        TEXT autor "NOT NULL"
        TEXT categoria "NOT NULL"
        TEXT isbn "NOT NULL"
        TEXT descripcion "NOT NULL"
        TEXT formato "FISICO | DIGITAL | HIBRIDO"
        INTEGER ejemplaresTotales "NOT NULL"
        INTEGER ejemplaresDisponibles "NOT NULL"
        TEXT ubicacion "NOT NULL"
        TEXT archivoUrl "NOT NULL"
        REAL tamanoMb "NOT NULL"
        INTEGER fechaRegistro "UNIX TIMESTAMP"
        TEXT portadaUrl "DRAWABLE NAME O URL"
    }

    SOLICITUDES_PRESTAMO {
        INTEGER id PK "autoincrement"
        INTEGER usuarioId FK "ref: usuarios.id"
        INTEGER libroId FK "ref: libros.id"
        TEXT codigoEstudiante "NOT NULL"
        TEXT nombreEstudiante "NOT NULL"
        TEXT carreraEstudiante "NOT NULL"
        TEXT telefonoEstudiante "NOT NULL"
        INTEGER fechaSolicitud "UNIX TIMESTAMP"
        TEXT estado "PENDIENTE | APROBADA | RECHAZADA | CANCELADA"
        INTEGER diasSolicitados "3 | 7 | 14"
        TEXT notas "OBSERVACION DEL ALUMNO"
        INTEGER fechaRespuesta "UNIX TIMESTAMP (NULLABLE)"
        TEXT motivoRechazo "MOTIVO OFICIAL (NULLABLE)"
        INTEGER bibliotecarioId "FK NULLABLE"
    }

    PRESTAMOS {
        INTEGER id PK "autoincrement"
        INTEGER solicitudId FK "ref: solicitudes_prestamo.id"
        INTEGER usuarioId FK "ref: usuarios.id"
        INTEGER libroId FK "ref: libros.id"
        TEXT nombreLector "NOT NULL"
        TEXT codigoLector "NOT NULL"
        TEXT carreraOArea "NOT NULL"
        TEXT telefonoLector "NOT NULL"
        INTEGER fechaPrestamo "UNIX TIMESTAMP"
        INTEGER fechaDevolucionEstimada "UNIX TIMESTAMP"
        INTEGER fechaDevolucionReal "UNIX TIMESTAMP (NULLABLE)"
        TEXT estado "ACTIVO | DEVUELTO | VENCIDO"
        TEXT notas "NOT NULL"
    }

    MULTAS {
        INTEGER id PK "autoincrement"
        INTEGER prestamoId FK "ref: prestamos.id"
        INTEGER usuarioId FK "ref: usuarios.id"
        TEXT codigoEstudiante "NOT NULL"
        TEXT nombreEstudiante "NOT NULL"
        INTEGER libroId "FK ref: libros.id"
        TEXT tituloLibro "NOT NULL"
        INTEGER diasRetraso "NOT NULL"
        REAL montoTotal "S/. 1.50 * diasRetraso"
        TEXT estado "PENDIENTE | PAGADA | CONDONADA"
        INTEGER fechaGeneracion "UNIX TIMESTAMP"
        INTEGER fechaPago "UNIX TIMESTAMP (NULLABLE)"
        TEXT observaciones "NOT NULL"
    }
```

---

## 4. Capa de Dominio y Repositorio

El `BibliotecaRepository` centraliza la lógica empresarial y combina fuentes de datos reactivas mediante los operadores `combine` y `map` de Kotlin Flow:

### 4.1. Flujo Agregado: `inventarioConLectores`
Alimenta al **Panel de Base de Datos e Inventario** combinando en tiempo real el acervo bibliográfico con los préstamos físicos que se encuentran fuera de estantería:

```kotlin
val inventarioConLectores: Flow<List<LibroConCirculacion>> = combine(
    todosLosLibros,
    todosLosPrestamos
) { libros, prestamos ->
    val activos = prestamos.filter { it.estado != EstadoPrestamo.DEVUELTO }
    libros.map { libro ->
        val lectoresFisicos = activos.filter { it.libroId == libro.id }
        LibroConCirculacion(
            libro = libro,
            prestamosFisicosActivos = lectoresFisicos
        )
    }
}
```

### 4.2. Flujo Agregado: `estadisticas`
Calcula reactivamente los KPIs del Dashboard institucional:
- Total títulos activos.
- Ejemplares físicos en estante vs. totales.
- Préstamos activos, vencidos y devueltos.
- Solicitudes pendientes por autorizar.
- Multas pendientes y saldo económico por cobrar.

### 4.3. Flujo Agregado: `reporteInstitucional`
Genera las métricas de rendimiento académico e institucional:
- Tasa porcentual de retorno a tiempo.
- Total acumulado de préstamos históricos.
- Total recaudado por multas en ventanilla y monto total condonado.
- Top 5 de libros con mayor circulación.
- Desglose y porcentaje relativo de préstamos por Carrera Profesional.

---

## 5. Capa de Presentación (UI Layer)

### 5.1. Arquitectura de Estado en Jetpack Compose
Cada vista se alimenta de `StateFlow` expuestos por `BibliotecaViewModel`:

```
┌────────────────────────────────────────────────────────┐
│                   BibliotecaViewModel                  │
├────────────────────────────────────────────────────────┤
│ + currentUser: StateFlow<Usuario?>                     │
│ + catalogoUiState: StateFlow<CatalogoUiState>          │
│ + solicitudesUiState: StateFlow<SolicitudesUiState>    │
│ + prestamosUiState: StateFlow<PrestamosUiState>        │
│ + inventarioConLectores: StateFlow<List<LibroCirc...>> │
│ + estadisticas: StateFlow<BibliotecaStats>             │
│ + reporteInstitucional: StateFlow<ReporteInstitucional>│
│ + isPanelInventarioOpen: StateFlow<Boolean>            │
│ + isGestionMultasDialogOpen: StateFlow<Boolean>        │
│ + isReportesDialogOpen: StateFlow<Boolean>             │
│ + isDigitalViewerOpen: StateFlow<Boolean>              │
└───────────────────────────┬────────────────────────────┘
                            │ CollectAsStateWithLifecycle
                            ▼
┌────────────────────────────────────────────────────────┐
│               BibliotecaApp (Compose Router)           │
├────────────────────────────────────────────────────────┤
│ • Si currentUser == null    ➔ LoginScreen              │
│ • Si rol == ESTUDIANTE      ➔ CatalogoEstudiante       │
│                                MisPrestamosEstudiante  │
│                                PerfilEstudiante (Carnet│
│ • Si rol == BIBLIOTECARIO   ➔ CatalogoAdmin (CRUD)     │
│                                GestionSolicitudes      │
│                                PrestamosAdmin          │
│                                DashboardScreen         │
└────────────────────────────────────────────────────────┘
```

### 5.2. Sistema de Diseño y Accesibilidad
- **Soporte Light / Dark:** El tema institucional en `Theme.kt` implementa `DarkColorScheme` configurando `onPrimary = Color.White` y asegurando que los textos dentro de componentes `surfaceVariant` utilicen `MaterialTheme.colorScheme.primary` o `onSurface`, cumpliendo con las pautas de accesibilidad **WCAG AAA** (ratio de contraste superior a 7:1).
- **Tipografía y Legibilidad:** Jerarquías tipográficas claras (`titleLarge`, `titleMedium`, `bodyMedium`, `labelSmall`) con pesos tipográficos marcados (`FontWeight.Bold`, `FontWeight.Black`).

---

## 6. Diagramas de Flujo y Secuencia (Mermaid)

### 6.1. Ciclo de Vida de una Solicitud de Préstamo Físico

```mermaid
sequenceDiagram
    autonumber
    actor E as Estudiante
    participant UI as CatalogoScreen
    participant VM as BibliotecaViewModel
    participant Repo as BibliotecaRepository
    participant DB as Room Database (libros / solicitudes)
    actor B as Bibliotecario

    E->>UI: Selecciona libro físico y pulsa "Solicitar Préstamo"
    UI->>UI: Abre SolicitarPrestamoDialog (3, 7 o 14 días)
    E->>UI: Pulsa "Enviar Solicitud"
    UI->>VM: solicitarPrestamo(libroId, dias, notas)
    VM->>Repo: solicitarPrestamo(...)
    Repo->>DB: INSERT INTO solicitudes_prestamo (estado = 'PENDIENTE')
    DB-->>UI: Emisión reactiva Flow: Solicitud visible en "Mis Solicitudes" (⏳ En Revisión)

    Note over B,DB: El bibliotecario revisa la bandeja de solicitudes
    B->>UI: Abre pestaña "Solicitudes" en Gestión de Solicitudes
    B->>VM: aprobarSolicitud(solicitudId)
    VM->>Repo: aprobarSolicitud(solicitudId)
    Repo->>DB: UPDATE solicitudes_prestamo SET estado = 'APROBADA'
    Repo->>DB: INSERT INTO prestamos (estado = 'ACTIVO')
    Repo->>DB: UPDATE libros SET ejemplaresDisponibles = ejemplaresDisponibles - 1
    DB-->>UI: Notificación automática en tiempo real:
    Note over E,B: Estudiante ve '✅ Aprobada' y se descuenta el stock en el catálogo
```

---

### 6.2. Devolución Física, Cálculo de Mora y Cobro de Multa

```mermaid
sequenceDiagram
    autonumber
    actor L as Lector / Alumno
    actor B as Bibliotecario
    participant UI as PanelInventarioScreen / PrestamosScreen
    participant VM as BibliotecaViewModel
    participant Repo as BibliotecaRepository
    participant DB as Room Database (prestamos / multas / libros)

    L->>B: Entrega libro físico en mostrador de ventanilla
    B->>UI: Pulsa "Registrar Devolución y Liberar Stock"
    UI->>VM: registrarDevolucion(prestamoId, libroId)
    VM->>Repo: registrarDevolucion(prestamoId, libroId)
    Repo->>DB: UPDATE prestamos SET estado = 'DEVUELTO', fechaDevolucionReal = NOW()
    Repo->>DB: UPDATE libros SET ejemplaresDisponibles = ejemplaresDisponibles + 1

    alt Fecha Actual > Fecha Límite Estimada (Hay Retraso)
        Note over Repo: diasRetraso = max(1, (now - fechaEstimada) / 86400000)<br/>monto = diasRetraso * S/. 1.50
        Repo->>DB: INSERT INTO multas (diasRetraso, montoTotal, estado = 'PENDIENTE')
        DB-->>UI: Snackbar: "Devolución con X día(s) de retraso. Se generó multa de S/. Y.00"
    else Entrega a Tiempo
        DB-->>UI: Snackbar: "Devolución conforme. Ejemplar devuelto al estante."
    end

    Note over B,DB: Cobro de la multa generada
    B->>UI: Abre "Gestión de Multas y Cobros"
    UI->>UI: Muestra multa pendiente del estudiante
    B->>VM: cobrarMulta(multaId)
    VM->>Repo: cobrarMulta(multaId)
    Repo->>DB: UPDATE multas SET estado = 'PAGADA', fechaPago = NOW()
    DB-->>UI: Saldo pendiente actualizado a S/. 0.00 y estudiante solvente
```

---

### 6.3. Visor PDF Nativo (`PdfRenderer`), Caché Offline y Descarga de PDF

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuario (Lector)
    participant UI as CatalogoScreen
    participant VD as DigitalViewerDialog
    participant PV as NativePdfViewer (PdfRenderer)
    participant Cache as Disco Cache (OkHttp + PDF)
    participant DM as DownloadManager / FS

    U->>UI: Pulsa "Leer PDF" en un libro digital o híbrido
    UI->>VD: Abre modal (Visor PDF Oficial por defecto) y normaliza URL vía PdfUrlResolver
    alt Modo "Visor PDF Oficial" (Predeterminado)
        VD->>PV: Solicita carga de pdfUrl HTTPS
        PV->>Cache: Verifica PDF local cacheado (hash SHA-256 URL, máx 120 MB)
        alt Cache Miss
            PV->>Cache: Descarga streaming con OkHttp y guarda .pdf en caché
        end
        PV->>PV: Abre ParcelFileDescriptor + PdfRenderer, renderiza páginas bajo demanda en LruCache (Mutex)
        U->>PV: Desliza páginas y ajusta zoom (+/-)
    else Modo "Lector de Texto"
        U->>VD: Modifica ambientación (Papel / Sepia / Noche) y tamaño (13/15/18 sp)
    end
    U->>VD: Pulsa "Descargar Copia" en barra inferior fijada
    VD->>DM: Guarda el documento PDF en almacenamiento local / Descargas
    DM-->>U: Notificación de descarga completada
```

---

### 6.4. Auditoría de Base de Datos e Inventario con Lectores en Posesión

```mermaid
sequenceDiagram
    autonumber
    actor B as Bibliotecario
    participant UI as PanelInventarioDatabaseScreen
    participant VM as BibliotecaViewModel
    participant Repo as BibliotecaRepository
    participant DB as Room Database

    B->>UI: Abre "Base de Datos de Inventario y Lectores"
    UI->>VM: Observa StateFlow inventarioConLectores
    VM->>Repo: Flow combine(todosLosLibros, todosLosPrestamosActivos)
    Repo->>DB: SELECT * FROM libros; SELECT * FROM prestamos WHERE estado != 'DEVUELTO'
    DB-->>Repo: Emite listas activas
    Repo-->>VM: Mapea a List<LibroConCirculacion>
    VM-->>UI: Renderiza panel reactivo

    Note over B,UI: Pestaña 0: Registro de Libros
    B->>UI: Toca la tarjeta expandible de un libro
    UI->>UI: Despliega los estudiantes específicos que tienen copias de ese título
    B->>UI: Toca "Devolver" en un alumno específico
    UI->>VM: registrarDevolucion(prestamo, libroId)
    VM->>DB: Libera stock y marca devolución
    DB-->>UI: La tarjeta se actualiza en tiempo real reduciendo lectores y subiendo stock en estante

    Note over B,UI: Pestaña 1: Lectores con Libros en Posesión
    B->>UI: Selecciona pestaña "Lectores con Libros"
    UI->>UI: Muestra todos los alumnos con libros físicos en mano y botón directo de devolución
```
