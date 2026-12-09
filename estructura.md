# Estructura del Proyecto, Paquetes y Recursos
## Sistema Móvil Biblioteca UNAMAD

**Institución:** Universidad Nacional Amazónica de Madre de Dios (UNAMAD)  
**Proyecto:** Aplicación Móvil de Biblioteca Universitaria y Repositorio Digital  
**Versión de Plataforma:** Android SDK (Compile: 37, Min: 26, Target: 37)  
**Lenguaje:** Kotlin 2.2.10 + Jetpack Compose con Material 3 + Backend Node.js/TypeScript  
**Volumen Verificado:** 38 archivos Kotlin (`.kt`) y 34 módulos TypeScript (`.ts`)  

---

## 1. Árbol de Directorios del Proyecto

```text
Biblioteca UNAMAD/
├── .gradle/                                    # Caché interno de Gradle
├── .idea/                                      # Metadatos del entorno de desarrollo Android Studio
├── app/                                        # Módulo principal de la aplicación Android (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts                        # Configuración de compilación, plugins y dependencias del módulo
│   ├── proguard-rules.pro                      # Reglas de ofuscación y optimización ProGuard/R8
│   └── src/
│       ├── test/                               # Suite de pruebas unitarias locales (JVM: 9/9 aprobadas)
│       │   └── java/com/example/biblioteca/
│       │       ├── BibliotecaLogicTest.kt      # 8 pruebas de mapeo Room, solvencia, hashing SHA-256 y URLs PDF
│       │       └── ExampleUnitTest.kt          # Prueba base de verificación JUnit 4
│       └── main/
│           ├── AndroidManifest.xml             # Manifiesto de Android (permisos de red/almacenamiento, MainActivity)
│           ├── java/com/example/biblioteca/    # 38 archivos Kotlin (Arquitectura MVVM + Clean Architecture)
│           │   ├── BibliotecaApplication.kt    # Clase Application: contenedor de inyección manual de dependencias
│           │   ├── MainActivity.kt             # Entrada principal con Edge-to-Edge y observador de tema
│           │   ├── data/                       # Capa de Acceso a Datos
│           │   │   ├── local/                  # Persistencia en SQLite con Room v7 y sesión
│           │   │   │   ├── BibliotecaDatabase.kt # Definición de RoomDatabase v7, fallback destructivo y semilla offline
│           │   │   │   ├── dao/
│           │   │   │   │   └── Daos.kt         # Interfaces DAO (LibroDao, PrestamoDao, UsuarioDao, SolicitudDao, MultaDao)
│           │   │   │   ├── entity/
│           │   │   │   │   └── Entities.kt     # Entidades Room (UsuarioEntity incluye debeCambiarPassword y googleVinculado)
│           │   │   │   └── session/
│           │   │   │       └── SessionManager.kt # Gestor de JWT, usuario y tema en SharedPreferences
│           │   │   ├── remote/                 # Cliente API REST y DTOs JSON
│           │   │   │   ├── ApiClient.kt        # Retrofit + OkHttp + AuthInterceptor Bearer JWT
│           │   │   │   ├── api/
│           │   │   │   │   └── BibliotecaApiService.kt # Contratos HTTP de Auth/Google/OTP, Admin, Libros, Préstamos, Multas, Reportes
│           │   │   │   └── dto/
│           │   │   │       └── ApiModels.kt    # DTOs de petición y respuesta REST
│           │   │   └── repository/
│           │   │       └── BibliotecaRepository.kt # SSOT: sincronización multipágina, OAuth/OTP y reglas offline
│           │   ├── model/
│           │   │   ├── Enums.kt                # RolUsuario, FormatoLibro, EstadoSolicitud, EstadoPrestamo, EstadoMulta
│           │   │   └── Models.kt               # Modelos de dominio puros y DTOs de agregación
│           │   ├── util/                       # Utilidades transversales
│           │   │   ├── GoogleAuthHelper.kt     # Google Sign-In Intent (HyperOS/Xiaomi) + Credential Manager fallback
│           │   │   ├── PasswordHasher.kt       # Hash local SHA-256 con salt para caché offline
│           │   │   └── PdfUrlResolver.kt       # Normalización HTTPS de URLs relativas /storage/libros/...
│           │   └── ui/                         # Capa de Presentación (Jetpack Compose)
│           │       ├── components/
│           │       │   ├── CommonComponents.kt # BookCoverImage, BookCard, LoanCard, Badges y banners
│           │       │   └── NativePdfViewer.kt  # Visor nativo PdfRenderer con caché en disco, LruCache, Mutex y zoom
│           │       ├── dialogs/                # Modales interactivos especializados (8 archivos)
│           │       │   ├── Dialogs.kt          # DigitalViewerDialog, RegistroLibroDialog, NuevoPrestamoDialog
│           │       │   ├── GestionMultasDialog.kt # Cobro y condonación documentada de multas
│           │       │   ├── GestionUsuariosAdminDialog.kt # Búsqueda de cuentas, clave temporal y edición de correo (Admin)
│           │       │   ├── RechazoSolicitudDialog.kt # Captura obligatoria de motivo de rechazo
│           │       │   ├── RecuperarPasswordDialog.kt # Flujo OTP en 2 pasos (código por correo + nueva clave)
│           │       │   ├── ReportesDialog.kt   # Reportes institucionales y métricas por carrera
│           │       │   ├── SeguridadCuentaDialogs.kt # Cambio de contraseña y actualización de correo desde Perfil
│           │       │   └── SolicitarPrestamoDialog.kt # Solicitud de préstamo físico (3, 7 o 14 días)
│           │       ├── navigation/
│           │       │   └── BibliotecaApp.kt    # Enrutador maestro, TopAppBar, BottomBar y onboarding Google
│           │       ├── screens/                # 8 pantallas completas de la aplicación
│           │       │   ├── CatalogoScreen.kt
│           │       │   ├── DashboardScreen.kt
│           │       │   ├── GestionSolicitudesScreen.kt
│           │       │   ├── LoginScreen.kt      # Login dual (código/correo), Google OAuth y recuperación OTP
│           │       │   ├── PanelInventarioDatabaseScreen.kt
│           │       │   ├── PerfilEstudianteScreen.kt # Carnet, seguridad de cuenta y conmutador de tema
│           │       │   ├── PrestamosScreen.kt
│           │       │   └── RegistroEstudianteScreen.kt # Autoregistro público + onboarding Google (con BackHandler)
│           │       ├── theme/                  # Color.kt (Claro UNAMAD + Oscuro Obsidian), Theme.kt, Type.kt
│           │       └── viewmodel/
│           │           └── BibliotecaViewModel.kt # ViewModel unificado con StateFlows reactivos
│           └── res/                            # Recursos de la aplicación Android
│               ├── drawable/                   # Portadas oficiales WebP, logos institucionales y vectores adaptativos
│               │   ├── logo_biblioteca.webp
│               │   ├── logo_unamad.webp
│               │   ├── portada_pressman.webp
│               │   ├── portada_ecosistemas.webp
│               │   ├── portada_lafore.webp
│               │   ├── portada_silberschatz.webp
│               │   ├── portada_marquez.webp
│               │   ├── portada_biodiversidad.webp
│               │   ├── portada_sampieri.webp
│               │   ├── ic_launcher_background.xml
│               │   └── ic_launcher_foreground_adaptive.xml
│               ├── values/                     # Recursos XML de valores
│               │   ├── colors.xml              # Colores primitivos del sistema Android
│               │   ├── strings.xml             # Cadenas de texto institucional
│               │   └── themes.xml              # Tema base de la actividad Android
│               └── xml/
│                   ├── backup_rules.xml        # Reglas de respaldo de Android
│                   └── data_extraction_rules.xml # Reglas de extracción de datos de Android 12+
├── backend/                                    # Módulo Backend API REST (Node.js + TypeScript + Prisma + PostgreSQL)
│   ├── package.json                            # Dependencias (Express, Prisma, google-auth-library, nodemailer, bcryptjs, jwt, zod)
│   ├── tsconfig.json                           # Configuración del compilador TypeScript
│   ├── .env.example                            # Plantilla de variables de entorno (DB, JWT, Google OAuth y SMTP)
│   ├── API.md                                  # Documentación exhaustiva de los endpoints REST (/api/v1)
│   ├── README.md                               # Guía completa de despliegue nativo en VPS (PM2 + Nginx + PostgreSQL)
│   ├── deploy.sh                               # Script bash automatizado de actualización para el VPS
│   ├── prisma/                                 # Capa de datos relacional
│   │   ├── schema.prisma                       # Modelos Prisma (6 tablas incluyendo PasswordResetToken)
│   │   ├── catalogo_100.json                   # Metadatos base de los 100 libros digitales
│   │   └── seed.ts                             # Script de siembra inicial de usuarios, libros y préstamos
│   ├── storage/libros/                         # Almacén estático de los libros en PDF referenciados
│   └── src/                                    # 34 módulos fuente TypeScript
│       ├── app.ts                              # Servidor Express, CORS, estáticos y manejo global de errores
│       ├── server.ts                           # Entrada principal con apagado ordenado (graceful shutdown)
│       ├── config/                             # Validación de entorno (env.ts) y cliente singleton de Prisma
│       ├── controllers/                        # 7 controladores HTTP (Auth, Admin, Libros, Solicitudes, Prestamos, Multas, Reportes)
│       ├── middlewares/                        # 4 middlewares: JWT, RBAC por rol, subida con Multer y errores
│       ├── routes/                             # 8 archivos de enrutamiento modular (/api/v1/...)
│       ├── services/                           # 7 servicios de negocio (OAuth, OTP, candado de solvencia, mora S/. 1.50/día, inventario)
│       └── utils/                              # carreras.ts, hash.ts, jwt.ts y mailer.ts (envío OTP SMTP + enmascarado)
├── libros_descargados/                         # Acervo de los 100 libros en PDF + SQL seed para PostgreSQL
├── scripts/                                    # Scripts Python de automatización y recolección bibliográfica
├── gradle/                                     # Wrapper de Gradle y catálogo de dependencias TOML
│   ├── libs.versions.toml                      # Catálogo centralizado de versiones y dependencias de Gradle
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties           # Gradle 9.0 distribution
├── build.gradle.kts                            # Configuración de Gradle a nivel de raíz del proyecto
├── settings.gradle.kts                         # Configuración de módulos y repositorios de dependencias
├── requerimientos.md                           # Especificación formal de requerimientos de software (ERS)
├── estructura.md                               # Este documento: desglose de archivos, paquetes y recursos
└── arquitectura.md                             # Arquitectura de software, modelo de datos y diagramas de flujo
```

---

## 2. Desglose Detallado de Paquetes y Responsabilidades

### 2.1. Paquete Raíz (`com.example.biblioteca`)
- **`BibliotecaApplication.kt`**: Subclase de `android.app.Application`. Instancia la base de datos Room (`BibliotecaDatabase.getDatabase(this)`) y el repositorio singleton (`BibliotecaRepository`), asegurando un ciclo de vida compartido sin fugas de memoria.
- **`MainActivity.kt`**: `ComponentActivity` única de la app. Habilita el modo `enableEdgeToEdge()` y delega el renderizado visual completo al composable `BibliotecaApp(viewModel)`.

---

### 2.2. Paquete de Datos (`com.example.biblioteca.data`)

#### `data.local.entity.Entities.kt`
Define las 5 tablas SQLite mapeadas mediante Room:
1. **`LibroEntity`**: Almacena el acervo bibliográfico (id, título, autor, categoría, isbn, descripción, formato `FISICO|DIGITAL|HIBRIDO`, stock total, stock disponible, ubicación física, portada local o remota, tamaño en MB, url digital).
2. **`PrestamoEntity`**: Registra los préstamos formales (id, relación con libro, código y nombre del lector, carrera o área de procedencia, teléfono de contacto, fecha de préstamo, fecha estimada de devolución, fecha real de entrega, estado `ACTIVO|DEVUELTO|VENCIDO`, notas).
3. **`UsuarioEntity`**: Usuarios autorizados del sistema (id, código único institucional, contraseña con hash SHA-256 local, nombre, apellidos, carrera/área, teléfono, correo electrónico real, `rol`, `activo`, `debeCambiarPassword`, `googleVinculado`).
4. **`SolicitudPrestamoEntity`**: Solicitudes de préstamo de libros físicos emitidas por estudiantes (id, usuarioId, libroId, código y nombre del alumno, carrera, teléfono, fecha de solicitud, estado `PENDIENTE|APROBADA|RECHAZADA|CANCELADA`, días solicitados, notas del alumno, fecha de respuesta, motivo de rechazo dictaminado).
5. **`MultaEntity`**: Sanciones económicas devengadas por mora (id, prestamoId, usuarioId, código del alumno, nombre, título del ejemplar comprometido, días de retraso calculados, monto total en soles, estado `PENDIENTE|PAGADA|CONDONADA`, fecha de generación, fecha de cobro/dispensa, observaciones).

#### `data.local.dao.Daos.kt`
Contiene los objetos de acceso a datos con operaciones asíncronas y reactivas (`Flow<T>`):
- **`LibroDao`**: Búsqueda reactiva por texto (`searchLibros`), filtros por formato, ordenamiento por popularidad, decremento e incremento atómico de stock físico en sala.
- **`PrestamoDao`**: Consultas relacionales `PrestamoWithLibroInfo` uniendo préstamos con títulos y portadas de libros, conteo de préstamos activos/vencidos/devueltos, y marcación de devoluciones físicas.
- **`UsuarioDao`**: Autenticación local por código o correo y contraseña, consulta de perfiles por código único, listado por rol.
- **`SolicitudPrestamoDao`**: Consultas relacionales `SolicitudWithLibroInfo`, conteo de solicitudes pendientes, actualización atómica de estado con fecha y motivo de rechazo.
- **`MultaDao`**: Listado de multas pendientes, cálculo reactivo de la sumatoria total adeudada (`sumMontoMultasPendientes`), actualización a `PAGADA` o `CONDONADA`.

#### `data.local.BibliotecaDatabase.kt`
- Hereda de `RoomDatabase`. Contiene la versión de esquema **7**.
- Utiliza `fallbackToDestructiveMigration(dropAllTables = true)` respaldada por la base PostgreSQL remota.
- Incorpora la precarga inicial `populateInitialData()` con los 7 títulos de respaldo offline (`IDs 101..107`), usuarios demo con `PasswordHasher.hash(...)`, préstamos activos y multa inicial.

#### `data.local.session.SessionManager.kt`
- Encapsula `SharedPreferences` para almacenar sesión (`KEY_USER_ID`, `KEY_USER_CODIGO`, `KEY_USER_ROL`, token JWT Bearer) y el tema visual persistente (`ThemeMode`).

#### `data.repository.BibliotecaRepository.kt`
- **Patrón Repositorio (Single Source of Truth)**.
- Expone flujos reactivos consolidados: `todosLosLibros`, `todosLosPrestamos`, `prestamosActivos`, `todasLasSolicitudes`, `multasPendientes`, `estadisticas`, `reporteInstitucional` e **`inventarioConLectores`**.
- Coordina autenticación (clásica, Google OAuth y recuperación OTP), sincronización paginada (`limit = 200`) y transacciones críticas: `solicitarPrestamo()`, `aprobarSolicitud()`, `rechazarSolicitud()`, `registrarDevolucion()`, `cobrarMulta()` y `condonarMulta()`.

---

### 2.3. Paquete de Modelos (`com.example.biblioteca.model.Models.kt`)
Define las clases de datos independientes del framework de base de datos:
- **`Libro`**: Modelo de dominio de un título bibliográfico.
- **`Prestamo`**: Modelo de dominio de un préstamo de libro con estado calculado dinámicamente según la fecha actual.
- **`Usuario`**: Modelo de dominio del usuario con su rol.
- **`SolicitudPrestamo`**: Modelo de dominio de una solicitud física.
- **`Multa`**: Modelo de dominio de una penalización económica.
- **`LibroConCirculacion`**: DTO que empareja un `Libro` con su lista de `Prestamo` físicos en poder de alumnos para el panel de inventario tipo base de datos.
- **`BibliotecaStats`**: Indicadores globales para el Dashboard.
- **`ReporteInstitucional`**: DTO consolidado con tasa de devolución, recaudación, ranking de libros y desglose por carreras.
- **Enums**: `FormatoLibro`, `EstadoPrestamo`, `RolUsuario`, `EstadoSolicitud`, `EstadoMulta`.

---

### 2.4. Paquete de Componentes UI (`com.example.biblioteca.ui.components`)
- **`CommonComponents.kt`**: `BookCoverImage` (resolución híbrida local WebP + Coil), `BookCard`, `LoanCard`, badges de estado adaptativos (`StatusAvailableBadge`, `StatusLoanedBadge`, `StatusReservedBadge`, `OverdueBadge`).
- **`NativePdfViewer.kt`**: Visor nativo de documentos PDF basado en `android.graphics.pdf.PdfRenderer` con descarga HTTP cacheada en disco (`120 MB` máx.), caché de bitmaps `LruCache`, renderizado sincronizado mediante `Mutex` y controles de zoom.

---

### 2.5. Paquete de Diálogos (`com.example.biblioteca.ui.dialogs`)
- **`SolicitarPrestamoDialog.kt`**: Diálogo para estudiantes donde se define el plazo de préstamo (3, 7, 14 días) y notas adicionales.
- **`RechazoSolicitudDialog.kt`**: Modal de administración para capturar obligatoriamente el motivo del rechazo de una solicitud.
- **`GestionMultasDialog.kt`**: Panel modal de control de multas con pestañas *Pendientes* e *Historial*, saldo total por cobrar, botón *Cobrar* y modal para *Condonar* con registro de justificación.
- **`ReportesDialog.kt`**: Presentación de métricas institucionales UNAMAD, tasa de retorno puntual, ranking Top 5 de libros más leídos y distribución porcentual por carrera.
- **`RecuperarPasswordDialog.kt`**: Diálogo de recuperación en 2 pasos (envío de código OTP de 6 dígitos al correo y confirmación con nueva contraseña).
- **`SeguridadCuentaDialogs.kt`**: Modales para cambio de contraseña y actualización del correo electrónico desde el perfil autenticado.
- **`GestionUsuariosAdminDialog.kt`**: Panel exclusivo `ADMIN` para buscar usuarios de cualquier rol, generar contraseñas temporales (`UN-XXXXXX`) y corregir correos electrónicos.
- **`Dialogs.kt`**: Contiene `DigitalViewerDialog` (alternancia entre `NativePdfViewer` y Lector de Texto Papel/Sepia/Noche + descarga local con botones fijados en el pie), `RegistroLibroDialog` y `NuevoPrestamoDialog`.

---

### 2.6. Paquete de Pantallas (`com.example.biblioteca.ui.screens`)
- **`LoginScreen.kt`**: Pantalla inicial con logotipo institucional, login por código o correo, botón **Continuar con Google**, enlace de recuperación OTP y accesos rápidos demo.
- **`RegistroEstudianteScreen.kt`**: Formulario de autoregistro con código de 8 dígitos, carrera UNAMAD y correo real; soporta modo de onboarding tras Google OAuth y manejo de navegación atrás con `BackHandler`.
- **`CatalogoScreen.kt`**: Vista del catálogo bibliográfico con barra de búsqueda reactiva, chips de filtrado rápido y listado de los 104 títulos sincronizados.
- **`GestionSolicitudesScreen.kt`**: Bandeja para el bibliotecario con pestañas *Pendientes* e *Historial*, con acciones de aprobación directa y rechazo motivado.
- **`PrestamosScreen.kt`**: Para administradores/bibliotecarios muestra todos los préstamos con advertencias de vencimiento; para estudiantes muestra *Solicitudes*, *En Préstamo* e *Historial*.
- **`PerfilEstudianteScreen.kt`**: Credencial virtual con escudo UNAMAD, métricas de préstamos, semáforo de solvencia, acceso a seguridad de cuenta (clave/correo), selector de tema visual y cierre de sesión.
- **`DashboardScreen.kt`**: Panel directivo con KPIs en vivo y accesos a inventario, reportes, multas y gestión de accesos (solo `ADMIN`).
- **`PanelInventarioDatabaseScreen.kt`**: Panel especializado tipo base de datos con registro de libros y lectores en posesión.

---

### 2.7. Paquete de Navegación (`com.example.biblioteca.ui.navigation.BibliotecaApp.kt`)
- Enrutador reactivo que escucha `currentUser` y el estado de onboarding Google desde `BibliotecaViewModel`.
- Si no hay usuario autenticado: despliega `LoginScreen` o `RegistroEstudianteScreen`.
- Si el usuario es `ESTUDIANTE`: interfaz con barra inferior de 3 pestañas (*Catálogo*, *Préstamos*, *Mi Perfil*), además de aviso de cambio obligatorio de contraseña temporal si corresponde.
- Si el usuario es `BIBLIOTECARIO` o `ADMIN`: interfaz operativa con 4 pestañas (*Catálogo*, *Solicitudes*, *Préstamos*, *Dashboard*), botón flotante para nuevo libro y controles administrativos según rol.

---

### 2.8. Paquete de Tema (`com.example.biblioteca.ui.theme`)
- **`Color.kt`**: Define la paleta dual institucional: **Tema Claro** (Verde Selva `#164E3F`, Ámbar `#D97706`) y **Modo Oscuro Obsidian** (`#0B0F17`, Slate `#121722`/`#1A2130`, acento Oro `#FBBF24` con texto `#1C1917` WCAG AAA, cero verde).
- **`Theme.kt`**: Configura `LightColorScheme` y `DarkColorScheme` con soporte adaptativo.
- **`Type.kt`**: Configuración de `Typography` de Material 3.

---

### 2.9. Paquete de ViewModel (`com.example.biblioteca.ui.viewmodel.BibliotecaViewModel.kt`)
- Administra el estado completo de la UI mediante `StateFlow` reactivos:
  - `currentUser`: Usuario actualmente autenticado.
  - `catalogoUiState`: Libros filtrados, búsqueda activa, categorías.
  - `solicitudesUiState`: Solicitudes pendientes e históricas, conteo no leído.
  - `prestamosUiState`: Préstamos activos, vencidos e históricos.
  - `inventarioConLectores`: Flujo reactivo con libros y detalle de lectores en posesión.
  - `estadisticas` y `reporteInstitucional`: Datos analíticos del Dashboard.
  - Estados de visibilidad de modales y diálogos.
- Métodos de negocio ejecutados en `viewModelScope` con `Dispatchers.IO`.

---

## 3. Catálogo de Recursos Gráficos Locales (`res/drawable/`)

| Recurso | Formato | Resolución / Tamaño | Descripción |
|---|:---:|:---:|---|
| **`logo_biblioteca.webp`** | WebP | 10.9 KB | Isotipo minimalista de libro abierto para la interfaz de bienvenida y navegación. |
| **`logo_unamad.webp`** | WebP | 99.6 KB | Escudo oficial de la Universidad Nacional Amazónica de Madre de Dios. |
| **`portada_pressman.webp`** | WebP | 30.5 KB | Portada: *Ingeniería de Software: Un Enfoque Práctico* (Roger S. Pressman). |
| **`portada_ecosistemas.webp`** | WebP | 22.5 KB | Portada: *Ecosistemas Amazónicos y Manejo Forestal* (Dr. Carlos Valdivia UNAMAD). |
| **`portada_lafore.webp`** | WebP | 24.6 KB | Portada: *Estructuras de Datos y Algoritmos en Java* (Robert Lafore). |
| **`portada_silberschatz.webp`** | WebP | 10.2 KB | Portada: *Bases de Datos: Diseño e Implementación Relacional* (Silberschatz & Korth). |
| **`portada_marquez.webp`** | WebP | 31.5 KB | Portada: *Cien Años de Soledad* (Gabriel García Márquez). |
| **`portada_biodiversidad.webp`** | WebP | 21.3 KB | Portada: *Biodiversidad y Fauna de Madre de Dios* (Fondo Editorial UNAMAD). |
| **`portada_sampieri.webp`** | WebP | 19.6 KB | Portada: *Metodología de la Investigación Científica* (Roberto Hernández Sampieri). |

---

## 4. Dependencias y Configuración de Compilación

### 4.1. Catálogo de Versiones (`gradle/libs.versions.toml`)

```toml
[versions]
agp = "9.4.1"
coreKtx = "1.19.1"
junit = "4.13.2"
junitVersion = "1.3.0"
espressoCore = "3.7.0"
lifecycleRuntimeKtx = "2.11.0"
activityCompose = "1.13.0"
kotlin = "2.2.10"
composeBom = "2026.02.01"
ksp = "2.2.10-2.0.2"
room = "2.7.2"
navigationCompose = "2.8.8"
coil = "2.7.0"
retrofit = "2.11.0"
okhttp = "4.12.0"
gson = "2.11.0"
credentials = "1.3.0"
googleid = "1.1.1"
playServicesAuth = "21.3.0"

[libraries]
# Jetpack Compose y Material 3
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }

# Persistencia Local (Room)
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }

# Red y Serialización JSON (Retrofit, OkHttp, Gson, Coil)
retrofit = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-converter-gson = { group = "com.squareup.retrofit2", name = "converter-gson", version.ref = "retrofit" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
gson = { group = "com.google.code.gson", name = "gson", version.ref = "gson" }
coil-compose = { group = "io.coil-kt", name = "coil-compose", version.ref = "coil" }

# Google OAuth (Play Services Sign-In Intent + Credential Manager + Google ID)
androidx-credentials = { group = "androidx.credentials", name = "credentials", version.ref = "credentials" }
androidx-credentials-play-services-auth = { group = "androidx.credentials", name = "credentials-play-services-auth", version.ref = "credentials" }
googleid = { group = "com.google.android.libraries.identity.googleid", name = "googleid", version.ref = "googleid" }
play-services-auth = { group = "com.google.android.gms", name = "play-services-auth", version.ref = "playServicesAuth" }

# Pruebas Unitarias y UI
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "junitVersion" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }
```

### 4.2. Especificaciones de Plataforma (`app/build.gradle.kts`)
- **Plugin de Aplicación:** `com.android.application` (AGP 9.4.1).
- **Plugin de Kotlin:** `org.jetbrains.kotlin.plugin.compose` (Kotlin 2.2.10).
- **Procesador de Anotaciones:** `com.google.devtools.ksp` (KSP 2.2.10-2.0.2).
- **Compile SDK:** 37.
- **Min SDK:** 26 (Android 8.0 Oreo — asegura compatibilidad con APIs de fecha modernas, `PdfRenderer` y Room v7).
- **Target SDK:** 37.
- **Java Compatibility:** `JavaVersion.VERSION_11`.
