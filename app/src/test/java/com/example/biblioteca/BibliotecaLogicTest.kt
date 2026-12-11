package com.example.biblioteca

import com.example.biblioteca.data.local.entity.LibroEntity
import com.example.biblioteca.data.local.entity.PrestamoEntity
import com.example.biblioteca.data.local.entity.UsuarioEntity
import com.example.biblioteca.data.remote.RealtimeEventClient
import com.example.biblioteca.data.remote.RealtimeScope
import com.example.biblioteca.data.repository.BibliotecaRepository
import com.example.biblioteca.util.PasswordHasher
import com.example.biblioteca.util.PdfUrlResolver
import com.example.biblioteca.model.BibliotecaStats
import com.example.biblioteca.model.EstadoPrestamo
import com.example.biblioteca.model.FormatoLibro
import com.example.biblioteca.model.Libro
import com.example.biblioteca.model.Prestamo
import com.example.biblioteca.model.RolUsuario
import com.example.biblioteca.model.Usuario
import com.example.biblioteca.ui.viewmodel.unaccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BibliotecaLogicTest {

    @Test
    fun testLibroEntityMapping() {
        val domain = Libro(
            id = 1,
            titulo = "Inteligencia Artificial Moderna",
            autor = "Stuart Russell & Peter Norvig",
            categoria = "Ciencias de la Computación",
            isbn = "978-0136042594",
            descripcion = "Texto clásico de IA",
            formato = FormatoLibro.HIBRIDO,
            ejemplaresTotales = 5,
            ejemplaresDisponibles = 4,
            ubicacion = "Estante B-04"
        )

        val entity = LibroEntity.fromDomain(domain)
        assertEquals(domain.titulo, entity.titulo)
        assertEquals(domain.formato.name, entity.formato)
        assertEquals(domain.ejemplaresDisponibles, entity.ejemplaresDisponibles)

        val mappedBack = entity.toDomain()
        assertEquals(domain.titulo, mappedBack.titulo)
        assertEquals(FormatoLibro.HIBRIDO, mappedBack.formato)
        assertEquals(5, mappedBack.ejemplaresTotales)
    }

    @Test
    fun testPrestamoEstadoCalculado() {
        val now = System.currentTimeMillis()
        val dayMillis = 24L * 60 * 60 * 1000

        // Préstamo activo dentro del plazo
        val prestamoAlDia = Prestamo(
            id = 1,
            libroId = 1,
            nombreLector = "Jhordy Pérez",
            codigoLector = "2023-04510",
            fechaPrestamo = now - (2 * dayMillis),
            fechaDevolucionEstimada = now + (5 * dayMillis),
            estado = EstadoPrestamo.ACTIVO
        )
        assertEquals(EstadoPrestamo.ACTIVO, prestamoAlDia.estado)

        // Préstamo que ya superó la fecha límite
        val fechaVencida = now - (1 * dayMillis)
        val prestamoVencido = Prestamo(
            id = 2,
            libroId = 1,
            nombreLector = "Lucía Mendoza",
            codigoLector = "2022-01205",
            fechaPrestamo = now - (10 * dayMillis),
            fechaDevolucionEstimada = fechaVencida,
            estado = if (now > fechaVencida) EstadoPrestamo.VENCIDO else EstadoPrestamo.ACTIVO
        )
        assertEquals(EstadoPrestamo.VENCIDO, prestamoVencido.estado)

        // Préstamo marcado como devuelto
        val prestamoDevuelto = Prestamo(
            id = 3,
            libroId = 1,
            nombreLector = "Carlos Ruiz",
            codigoLector = "2021-00999",
            fechaPrestamo = now - (15 * dayMillis),
            fechaDevolucionEstimada = now - (8 * dayMillis),
            fechaDevolucionReal = now - (7 * dayMillis),
            estado = EstadoPrestamo.DEVUELTO
        )
        assertEquals(EstadoPrestamo.DEVUELTO, prestamoDevuelto.estado)
        assertNotNull(prestamoDevuelto.fechaDevolucionReal)
    }

    @Test
    fun testCalculoEstadisticas() {
        val libros = listOf(
            Libro(
                id = 1,
                titulo = "Libro Físico 1",
                autor = "Autor A",
                categoria = "Sistemas",
                formato = FormatoLibro.FISICO,
                ejemplaresTotales = 5,
                ejemplaresDisponibles = 3
            ),
            Libro(
                id = 2,
                titulo = "Libro Digital 1",
                autor = "Autor B",
                categoria = "Forestal",
                formato = FormatoLibro.DIGITAL,
                ejemplaresTotales = 1,
                ejemplaresDisponibles = 1
            ),
            Libro(
                id = 3,
                titulo = "Libro Híbrido 1",
                autor = "Autor C",
                categoria = "Sistemas",
                formato = FormatoLibro.HIBRIDO,
                ejemplaresTotales = 2,
                ejemplaresDisponibles = 1
            )
        )

        val totalTitulos = libros.size
        val totalEjemplaresFisicos = libros.filter { it.formato != FormatoLibro.DIGITAL }.sumOf { it.ejemplaresTotales }
        val totalDisponiblesFisicos = libros.filter { it.formato != FormatoLibro.DIGITAL }.sumOf { it.ejemplaresDisponibles }
        val totalLibrosDigitales = libros.count { it.formato == FormatoLibro.DIGITAL || it.formato == FormatoLibro.HIBRIDO }

        assertEquals(3, totalTitulos)
        assertEquals(7, totalEjemplaresFisicos)
        assertEquals(4, totalDisponiblesFisicos)
        assertEquals(2, totalLibrosDigitales)
    }

    @Test
    fun testFiltroBusquedaLibros() {
        val libros = listOf(
            Libro(id = 1, titulo = "Ecosistemas Amazónicos", autor = "Valdivia", categoria = "Forestal"),
            Libro(id = 2, titulo = "Estructuras de Datos", autor = "Lafore", categoria = "Sistemas"),
            Libro(id = 3, titulo = "Ingeniería de Software", autor = "Pressman", categoria = "Sistemas")
        )

        val query = "amazon".unaccent()
        val filtrados = libros.filter {
            it.titulo.unaccent().contains(query, ignoreCase = true) ||
            it.autor.unaccent().contains(query, ignoreCase = true) ||
            it.categoria.unaccent().contains(query, ignoreCase = true)
        }

        assertEquals(1, filtrados.size)
        assertEquals("Ecosistemas Amazónicos", filtrados.first().titulo)
    }

    @Test
    fun testPasswordHasherHashAndVerify() {
        val hashed = PasswordHasher.hash("alumno123")
        assertTrue(hashed.startsWith("sha256:"))
        assertFalse(hashed == "alumno123")
        assertTrue(PasswordHasher.verify("alumno123", hashed))
        assertFalse(PasswordHasher.verify("incorrecta", hashed))
        assertTrue(PasswordHasher.verify("legacy", "legacy"))
        assertFalse(PasswordHasher.verify("x", ""))
    }

    @Test
    fun testPdfUrlResolverSaneamiento() {
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/test.pdf",
            PdfUrlResolver.resolverUrlPdf("/storage/libros/test.pdf")
        )
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/77_ing_Patrones_de_diseo.pdf",
            PdfUrlResolver.resolverUrlPdf("01_lit_Prohibido_Enamorarse.pdf", "Ingeniería de Sistemas", "")
        )
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/94_amb_La_Red_Oculta_de_la_Vida.pdf",
            PdfUrlResolver.resolverUrlPdf("/storage/libros/02_lit_Entre_Visillos_Carmen_Martin_Gaite.pdf", "Ingeniería Forestal", "Ecosistemas")
        )
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/01_lit_Prohibido_Enamorarse.pdf",
            PdfUrlResolver.resolverUrlPdf("/storage/libros/01_lit_Prohibido_Enamorarse.pdf", "Literatura y Filosofía", "Prohibido Enamorarse")
        )
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/02_lit_Entre_Visillos_Carmen_Martin_Gaite.pdf",
            PdfUrlResolver.resolverUrlPdf("/storage/libros/02_lit_Entre_Visillos_Carmen_Martin_Gaite.pdf", "Literatura y Filosofía", "Entre Visillos Carmen Martin Gaite")
        )
        assertEquals(
            "https://biblioteca.moondev.online/storage/libros/03_lit_El_Extranjero_Albert_Camus.pdf",
            PdfUrlResolver.resolverUrlPdf("/storage/libros/03_lit_El_Extranjero_Albert_Camus.pdf", "Literatura y Filosofía", "El Extranjero Albert Camus")
        )
    }

    @Test
    fun testResolverPortadaLocal() {
        assertEquals("portada_pressman", BibliotecaRepository.resolverPortadaLocal("978-607-15-0314-5", "Ingeniería de Software"))
        assertEquals("portada_marquez", BibliotecaRepository.resolverPortadaLocal("", "Cien Años de Soledad"))
        assertEquals("", BibliotecaRepository.resolverPortadaLocal("978-UNA-0001", "Prohibido Enamorarse"))
    }

    @Test
    fun testUsuarioEntitySeguridadMapping() {
        val original = Usuario(
            id = 42L,
            codigo = "2024100999",
            password = "",
            nombre = "Rafael",
            apellidos = "Montufar",
            carreraOArea = "Ingeniería de Sistemas e Informática",
            telefono = "987654321",
            email = "rmontufarm@unamad.edu.pe",
            rol = RolUsuario.ESTUDIANTE,
            activo = true,
            debeCambiarPassword = true,
            googleVinculado = true,
            fechaRegistro = 1700000000000L
        )

        val entity = UsuarioEntity.fromDomain(original)
        val roundTrip = entity.toDomain()

        assertEquals(original.id, roundTrip.id)
        assertEquals(original.codigo, roundTrip.codigo)
        assertEquals("rmontufarm@unamad.edu.pe", roundTrip.email)
        assertEquals(RolUsuario.ESTUDIANTE, roundTrip.rol)
        assertEquals(true, roundTrip.debeCambiarPassword)
        assertEquals(true, roundTrip.googleVinculado)
        assertEquals(original.fechaRegistro, roundTrip.fechaRegistro)
    }

    @Test
    fun testRolesPermisosAdminBibliotecarioEstudiante() {
        val admin = Usuario(id = 1, codigo = "ADMIN-01", nombre = "Ronald", apellidos = "Vásquez", rol = RolUsuario.ADMIN)
        val biblio = Usuario(id = 2, codigo = "BIBLIO-01", nombre = "Carlos", apellidos = "Gutiérrez", rol = RolUsuario.BIBLIOTECARIO)
        val estudiante = Usuario(id = 3, codigo = "20230451", nombre = "Jhordy", apellidos = "Pérez", rol = RolUsuario.ESTUDIANTE)

        assertTrue(admin.esAdmin)
        assertTrue(admin.esBibliotecario)
        assertFalse(admin.esEstudiante)

        assertFalse(biblio.esAdmin)
        assertTrue(biblio.esBibliotecario)
        assertFalse(biblio.esEstudiante)

        assertFalse(estudiante.esAdmin)
        assertFalse(estudiante.esBibliotecario)
        assertTrue(estudiante.esEstudiante)
    }

    @Test
    fun testFiltroCandidatosPrestamoFisicoExcluyeDigitales() {
        val libros = listOf(
            Libro(id = 1, titulo = "Solo Digital", autor = "A", categoria = "Sistemas", formato = FormatoLibro.DIGITAL, ejemplaresTotales = 1, ejemplaresDisponibles = 1),
            Libro(id = 2, titulo = "Físico Agotado", autor = "B", categoria = "Sistemas", formato = FormatoLibro.FISICO, ejemplaresTotales = 2, ejemplaresDisponibles = 0),
            Libro(id = 3, titulo = "Físico Disponible", autor = "C", categoria = "Sistemas", formato = FormatoLibro.FISICO, ejemplaresTotales = 3, ejemplaresDisponibles = 2),
            Libro(id = 4, titulo = "Híbrido Disponible", autor = "D", categoria = "Forestal", formato = FormatoLibro.HIBRIDO, ejemplaresTotales = 4, ejemplaresDisponibles = 1),
            Libro(id = 5, titulo = "Híbrido Agotado", autor = "E", categoria = "Forestal", formato = FormatoLibro.HIBRIDO, ejemplaresTotales = 2, ejemplaresDisponibles = 0)
        )

        val candidatos = libros.filter { it.formato != FormatoLibro.DIGITAL && it.ejemplaresDisponibles > 0 }
        assertEquals(listOf(3L, 4L), candidatos.map { it.id })
    }

    @Test
    fun testParseSseRealtimeEventValidAndInvalid() {
        val ev1 = RealtimeEventClient.parseEventData("""{"scope":"solicitudes","action":"created","entityId":42}""")
        assertNotNull(ev1)
        assertEquals(RealtimeScope.SOLICITUDES, ev1!!.scope)
        assertEquals("created", ev1.action)
        assertEquals(42, ev1.entityId)

        val ev2 = RealtimeEventClient.parseEventData("""{"scope":"LIBROS","extraField":true}""")
        assertNotNull(ev2)
        assertEquals(RealtimeScope.LIBROS, ev2!!.scope)
        assertEquals("sync", ev2.action)
        assertNull(ev2.entityId)

        assertNull(RealtimeEventClient.parseEventData(""))
        assertNull(RealtimeEventClient.parseEventData("not-json"))
        assertNull(RealtimeEventClient.parseEventData("""{"scope":"desconocido"}"""))
    }

    @Test
    fun testRealtimeReconnectBackoffCap() {
        assertEquals(2_000L, RealtimeEventClient.calculateBackoffMs(-1))
        assertEquals(2_000L, RealtimeEventClient.calculateBackoffMs(0))
        assertEquals(4_000L, RealtimeEventClient.calculateBackoffMs(1))
        assertEquals(8_000L, RealtimeEventClient.calculateBackoffMs(2))
        assertEquals(15_000L, RealtimeEventClient.calculateBackoffMs(3))
        assertEquals(30_000L, RealtimeEventClient.calculateBackoffMs(4))
        assertEquals(30_000L, RealtimeEventClient.calculateBackoffMs(12))
    }
}
