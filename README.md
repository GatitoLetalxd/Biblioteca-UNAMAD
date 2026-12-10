# Sistema Integral de Biblioteca Central — UNAMAD
### Universidad Nacional Amazónica de Madre de Dios

![Android](https://img.shields.io/badge/Android-Kotlin%202.2-green.svg?logo=android&logoColor=white)
![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%7C%20Material%203-blue.svg?logo=jetpackcompose&logoColor=white)
![Theme](https://img.shields.io/badge/Theme-Glassmorphism%20Light%20%7C%20Dark%20v2.0-emerald.svg)
![Backend](https://img.shields.io/badge/Backend-Node.js%2020%20%7C%20TypeScript-informational.svg?logo=nodedotjs&logoColor=white)
![Database](https://img.shields.io/badge/Database-PostgreSQL%2016%20%7C%20Room%20v7-blue.svg?logo=postgresql&logoColor=white)
![ORM](https://img.shields.io/badge/ORM-Prisma%205-2D3748.svg?logo=prisma&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)

Monorepo institucional de alto rendimiento que integra la **aplicación móvil nativa Android**, el **backend API REST en Node.js/TypeScript**, persistencia relacional en **PostgreSQL**, base de datos local **Room v7 (Offline-First)** y un **catálogo productivo de 104 títulos (103 libros completos en PDF verificados)** clasificados por facultades y disciplinas académicas.

---

## 1. Novedades y Sistema Visual Glassmorphism (v2.0.0)

### Tema del Sistema por Defecto y Paleta Dual (Cero Amarillo)
- **Conmutador de Tema Persistente:** Sigue por defecto el tema del sistema operativo (`ThemeMode.SYSTEM`) alineado con `values/themes.xml` y `values-night/themes.xml`, y permite alternar entre **Sistema**, **Claro** y **Oscuro** manteniendo la preferencia en `SharedPreferences` (`SessionManager`) incluso tras cerrar sesión.
- **Paleta Oscura Glassmorphism (Cero Tonos Amarillos — WCAG AAA):**
  - Fondo y Superficies: Azul Nocturno (`#070B14`) y Slate Glass (`#0E1525` / `#151F33`).
  - Acento Primario: Verde Menta (`#34D399`, texto `#04261E`).
  - Acentos Complementarios: Azul Cielo (`#60A5FA`) y Lavanda Académico (`#A78BFA`).
  - Tipografía: Blanco Nocturno (`#F1F5F9`, ratio > 16:1) y Slate 400 (`#94A3B8`) en estricto cumplimiento **WCAG AAA**.
- **Tema Claro Institucional:** Combina fondos Aurora (`#F3F7F6`) y tarjetas vítreas con Verde UNAMAD (`#0F5C48`), Azul Cerúleo (`#0284C7`) y Lavanda (`#6366F1`).

### Identidad Visual, Logo Vectorial Adaptable y UX
- **Cero Emojis:** Iconografía vectorial uniforme de **Material 3** (`Icons.Default.*` y `Icons.AutoMirrored.*`) en toda la interfaz.
- **Logo Vectorial Cambiable Claro/Oscuro (`BibliotecaBrandLogo`):** Emblema minimalista de libro abierto + hoja amazónica con variantes vectoriales dedicadas (`logo_biblioteca_light.xml` y `logo_biblioteca_dark.xml`), más nuevo ícono adaptativo y monocromático Android 13+.
- **Componentes Glass y Dock Flotante:** `GlassComponents.kt` (`AuroraAppBackground`, `GlassCard`, `ImageHeroBanner`), fondos WebP en `drawable-nodpi/` y barras del sistema optimizadas sobre Login/Registro.
- **Cierre de Sesión Seguro:** Centralizado exclusivamente en la sección de **Mi Perfil / Carnet** con modal de confirmación emergente.

---

## 2. Estructura del Monorepo

```text
Biblioteca-UNAMAD/
├── app/                        # Aplicación Móvil Android (Jetpack Compose + Clean Architecture + Room v7)
│   ├── build/outputs/apk/      # APK compilado v2.0.0 (versionCode = 2) para instalación directa
│   ├── build/reports/          # Reportes HTML de pruebas unitarias (11/11 JUnit 4) y calidad
│   ├── src/main/java/com/example/biblioteca/
│   │   ├── MainActivity.kt     # Actividad principal y observador de tema visual
│   │   ├── model/              # Modelos de dominio inmutables y Enums
│   │   ├── util/               # GoogleAuthHelper, PasswordHasher (SHA-256) y PdfUrlResolver
│   │   ├── data/
│   │   │   ├── local/          # Base de datos SQLite Room v7, DAOs, Entidades y SessionManager
│   │   │   ├── remote/         # Retrofit API REST Client y DTOs de sincronización
│   │   │   └── repository/     # Repositorio centralizado (Single Source of Truth)
│   │   └── ui/
│   │       ├── theme/          # Sistema de diseño, tokens M3 y paleta Glassmorphism Claro/Oscuro
│   │       ├── navigation/     # Scaffold principal, barra superior, rememberSaveable y dock flotante
│   │       ├── viewmodel/      # Gestión reactiva de estados con StateFlow y Corrutinas
│   │       ├── screens/        # Pantallas: Catálogo, Préstamos, Solicitudes, Dashboard, Perfil, Login, Registro
│   │       ├── dialogs/        # Modales: Visor PDF Nativo, Recuperar OTP, Seguridad, Admin Accesos, Multas, Reportes
│   │       └── components/     # GlassComponents, CommonComponents y NativePdfViewer (PdfRenderer + zoom)
│   └── src/main/res/           # Recursos visuales, WebP optimizados y vectores adaptativos
├── backend/                    # Servidor Backend API REST (Node.js + TypeScript + Express + Prisma + PostgreSQL)
│   ├── src/                    # Controladores, Servicios, Middlewares, Rutas y mailer OTP (SMTP)
│   ├── prisma/                 # Esquema relacional (6 modelos), catálogo JSON y seeds SQL
│   ├── storage/libros/         # Almacén estático de archivos completos en PDF
│   ├── API.md                  # Especificación técnica exhaustiva de endpoints REST
│   └── README.md               # Guía de despliegue en servidor VPS con PM2, Nginx y SSL
├── GUIA_EXPOSICION_PROYECTO.md # Guía estructurada para la defensa y exposición técnica
├── requerimientos.md           # Especificación de Requerimientos de Software (ERS) completa
├── estructura.md               # Mapeo de archivos y recursos
└── arquitectura.md             # Arquitectura de software, modelo de datos y diagramas
```

---

## 3. Capacidades y Roles del Sistema (RBAC)

El sistema implementa **Control de Acceso Basado en Roles** con 3 perfiles diferenciados:

1. **ESTUDIANTE:**
   - Autoregistro público con código universitario oficial de 8 dígitos, carrera UNAMAD y **correo electrónico real único** (sin restricción de dominio institucional), o acceso/registro guiado mediante **Google OAuth 2.0**.
   - Recuperación autónoma de contraseña mediante **código OTP de 6 dígitos** enviado por correo electrónico (SMTP) y gestión propia de clave/correo desde su perfil.
   - Búsqueda en catálogo con filtros avanzados (categoría, formato, disponibilidad y ordenamiento) sobre los 104 títulos paginados.
   - Solicitud de préstamos de libros físicos (3, 7 o 14 días) con seguimiento en tiempo real.
   - Carnet Digital de Lector con semáforo de solvencia y deuda acumulada.
   - **Visor PDF Nativo (`NativePdfViewer` con `PdfRenderer`)** con apertura directa en modal, caché local en disco, controles de zoom y descarga directa.
   - Selector de apariencia visual Claro / Oscuro con persistencia.
   - **Candado de Solvencia:** Bloqueo preventivo de nuevas solicitudes en caso de multas pendientes o préstamos vencidos.

2. **BIBLIOTECARIO:**
   - Bandeja de evaluación de solicitudes: Aprobación (descuento automático de inventario) o Rechazo justificado.
   - Control de circulación y devoluciones físicas con confirmación háptica (`SwipeToDismissBox`).
   - **Cálculo Automático de Mora:** Generación de multas automáticas a razón de S/. 1.50 por día de retraso.
   - Ventanilla de finanzas para cobro de multas o condonación documentada.
   - Auditoría de inventario físico y listado de lectores con ejemplares en custodia.

3. **ADMINISTRADOR:**
   - Superusuario directivo con todas las facultades de sala.
   - Panel de Control institucional con métricas analíticas en tiempo real.
   - Generador y exportador de Reportes de Circulación y Rendimiento Bibliotecario.
   - Gestión de personal bibliotecario, búsqueda global de cuentas, emisión de **contraseñas temporales** con cambio obligatorio y corrección de correos en ventanilla.

---

## 4. Requisitos del Sistema (Resumen Ejecutivo)

El sistema ha sido implementado satisfaciendo los requerimientos definidos en la [Especificación de Requerimientos de Software (ERS)](./requerimientos.md):

### 4.1. Requisitos Funcionales (RF)

| Código | Requisito | Descripción |
|---|---|---|
| **RF-01** | **Autenticación, OAuth, OTP y RBAC** | Autoregistro con código de 8 dígitos y correo real único, inicio de sesión (código/correo o Google OAuth 2.0 compatible con HyperOS), recuperación OTP vía SMTP, restablecimiento temporal asistido por Admin, JWT (7 días) y control estricto por rol (`ESTUDIANTE`, `BIBLIOTECARIO`, `ADMIN`). |
| **RF-02** | **Catálogo y Visor PDF Nativo** | Búsqueda por título, autor, ISBN o categoría, filtros de formato/disponibilidad, sincronización multipágina completa (104 títulos / 103 PDFs verificados), apertura directa en visor nativo `PdfRenderer` con caché local, zoom y descarga directa. |
| **RF-03** | **Solicitudes y Candado de Solvencia** | Emisión de solicitudes de préstamo físico (3, 7 o 14 días), aprobación/rechazo documentado en ventanilla y bloqueo preventivo automático si el alumno registra multas o préstamos vencidos. |
| **RF-04** | **Préstamos y Devoluciones** | Registro de préstamos directos en mostrador, devolución física con restitución inmediata de inventario disponible y seguimiento de estados (`ACTIVO`, `DEVUELTO`, `VENCIDO`). |
| **RF-05** | **Cálculo y Gestión de Multas** | Detección y cómputo automático de mora institucional por días de retraso, consulta de solvencia en carnet digital y registro de cobro o condonación documentada en ventanilla. |
| **RF-06** | **Inventario en Vivo y Reportes** | Panel de inventario con identificación de lectores que custodian libros, dashboard de KPIs en tiempo real y exportación de reportes institucionales de circulación. |

### 4.2. Requisitos No Funcionales (RNF)

| Código | Categoría | Especificación |
|---|---|---|
| **RNF-01** | **Arquitectura Offline-First** | Persistencia local mediante SQLite Room Database v7 sincronizada de forma reactiva con el backend, garantizando consulta de catálogo, carnet y préstamos sin conexión activa. |
| **RNF-02** | **Rendimiento y Optimización** | Carga asíncrona de portadas en formato WebP con doble caché (memoria y disco vía Coil), renderizado PDF nativo cacheado y consumo backend menor a 150 MB de RAM. |
| **RNF-03** | **Seguridad y Cifrado** | Conexiones protegidas sobre HTTPS/TLS con certificados SSL, contraseñas cifradas mediante `bcrypt` (factor de costo 10), tokens OTP SHA-256 temporales (15 min), tokens JWT firmados y prevención de SQL Injection mediante Prisma ORM. |
| **RNF-04** | **Diseño y Accesibilidad (WCAG AAA)** | Interfaz Glassmorphism en Jetpack Compose con tema `ThemeMode.SYSTEM` por defecto, modo Claro y Oscuro (sin tonos amarillos), logo vectorial adaptable y ratios > 16:1. |
| **RNF-05** | **Mantenibilidad y Calidad** | Arquitectura limpia desacoplada (MVVM + Repositorios en Android, Capas de Rutas-Controladores-Servicios en backend), tipado estricto con Kotlin y TypeScript, y suite de 11 pruebas unitarias automatizadas (100 % aprobadas). |

---

## 5. Puesta en Marcha Rápida

### 5.1. Servidor Backend API (Desarrollo Local)
```bash
cd backend

# 1. Instalar dependencias
npm install

# 2. Configurar variables de entorno
cp .env.example .env

# 3. Generar cliente Prisma, migrar y sembrar datos de prueba
npx prisma generate
npx prisma migrate dev --name init
npx prisma db seed

# 4. Iniciar servidor en modo desarrollo
npm run dev
# -> API operativa en http://localhost:3000/api/v1
```

### 5.2. Aplicación Móvil Android
1. Abrir el directorio raíz en **Android Studio Ladybug (o versión superior)**.
2. *(Opcional para Google OAuth)* Definir `GOOGLE_WEB_CLIENT_ID=<tu_id_cliente_web.apps.googleusercontent.com>` en `local.properties` y en `backend/.env` junto con las credenciales `SMTP_*` (ver `backend/.env.example`).
3. Sincronizar dependencias mediante Gradle (`Sync Project with Gradle Files`).
4. Compilar y ejecutar en emulador o dispositivo físico (Android 8.0+ / API 26+):
```powershell
# Verificación de compilación por terminal
.\gradlew.bat assembleDebug
```

---

## 6. Credenciales Iniciales de Prueba (Seed)

| Rol | Código | Contraseña | Usuario | Estado Inicial |
|---|:---:|:---:|---|---|
| **ADMIN** | `ADMIN-01` | `admin123` | Ronald Vásquez (Dirección) | Superusuario institucional |
| **BIBLIOTECARIO** | `BIBLIO-01` | `biblio123` | Carlos Gutiérrez (Ventanilla) | Operador de sala y circulación |
| **ESTUDIANTE 1** | `20230451` | `alumno123` | Jhordy Pérez (Sistemas) | Cuenta solvente (al día) |
| **ESTUDIANTE 2** | `20220120` | `alumno123` | Lucía Mendoza (Forestal) | Multa pendiente (Insolvente) |

---

## 7. Recursos para Exposición y Documentación Técnica

- **[Guía para Exposición y Defensa Técnica](./GUIA_EXPOSICION_PROYECTO.md)** *(Arquitectura, diagrama de flujo, respuestas a preguntas del jurado y guion de presentación).*
- [Especificación de Requerimientos de Software (ERS)](./requerimientos.md)
- [Mapeo de Estructura de Paquetes y Recursos](./estructura.md)
- [Arquitectura de Software y Modelo de Datos](./arquitectura.md)
- [Documentación Exhaustiva de la API REST (`API.md`)](./backend/API.md)
- [Guía de Despliegue en Servidor VPS Linux](./backend/README.md)

---
**Universidad Nacional Amazónica de Madre de Dios (UNAMAD)**  
*Vicerrectorado Académico — Dirección de Biblioteca Central*  
Puerto Maldonado, Madre de Dios, Perú.
