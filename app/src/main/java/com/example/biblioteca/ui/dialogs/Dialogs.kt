package com.example.biblioteca.ui.dialogs

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.biblioteca.model.FormatoLibro
import com.example.biblioteca.model.Libro
import com.example.biblioteca.ui.components.NativePdfViewer
import com.example.biblioteca.util.PdfUrlResolver

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistroLibroDialog(
    libroParaEditar: Libro?,
    onDismiss: () -> Unit,
    onGuardar: (Libro) -> Unit
) {
    var titulo by remember { mutableStateOf(libroParaEditar?.titulo ?: "") }
    var autor by remember { mutableStateOf(libroParaEditar?.autor ?: "") }
    var categoria by remember { mutableStateOf(libroParaEditar?.categoria ?: "Ingeniería de Sistemas") }
    var isbn by remember { mutableStateOf(libroParaEditar?.isbn ?: "") }
    var descripcion by remember { mutableStateOf(libroParaEditar?.descripcion ?: "") }
    var formato by remember { mutableStateOf(libroParaEditar?.formato ?: FormatoLibro.FISICO) }
    var ejemplaresTotales by remember { mutableStateOf(libroParaEditar?.ejemplaresTotales?.toString() ?: "3") }
    var ubicacion by remember { mutableStateOf(libroParaEditar?.ubicacion ?: "Estante A-01") }
    var archivoUrl by remember { mutableStateOf(libroParaEditar?.archivoUrl ?: "") }

    var errorTitulo by remember { mutableStateOf(false) }
    var errorAutor by remember { mutableStateOf(false) }

    val categoriasSugeridas = listOf(
        "Ingeniería de Sistemas",
        "Ingeniería Forestal",
        "Medio Ambiente",
        "Educación",
        "Literatura",
        "Investigación",
        "Ciencias Básicas"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (libroParaEditar == null) "Registrar Nuevo Libro" else "Editar Libro",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = titulo,
                    onValueChange = {
                        titulo = it
                        errorTitulo = it.isBlank()
                    },
                    label = { Text("Título del libro *") },
                    isError = errorTitulo,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = autor,
                    onValueChange = {
                        autor = it
                        errorAutor = it.isBlank()
                    },
                    label = { Text("Autor / Autores *") },
                    isError = errorAutor,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text(
                    text = "Categoría o Área Académica",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categoriasSugeridas.forEach { cat ->
                        FilterChip(
                            selected = categoria == cat,
                            onClick = { categoria = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = isbn,
                    onValueChange = { isbn = it },
                    label = { Text("Código ISBN") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text(
                    text = "Formato del Recurso",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FormatoLibro.values().forEach { f ->
                        FilterChip(
                            selected = formato == f,
                            onClick = { formato = f },
                            label = { Text(f.etiqueta, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (formato != FormatoLibro.DIGITAL) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = ejemplaresTotales,
                            onValueChange = { ejemplaresTotales = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Cant. Ejemplares") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = ubicacion,
                            onValueChange = { ubicacion = it },
                            label = { Text("Ubicación / Estante") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                if (formato != FormatoLibro.FISICO) {
                    OutlinedTextField(
                        value = archivoUrl,
                        onValueChange = { archivoUrl = it },
                        label = { Text("URL o Enlace al Archivo PDF") },
                        placeholder = { Text("https://repositorio.unamad.edu.pe/libro.pdf") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Sinopsis / Resumen breve") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (titulo.isBlank()) {
                        errorTitulo = true
                        return@Button
                    }
                    if (autor.isBlank()) {
                        errorAutor = true
                        return@Button
                    }

                    val cantTotales = ejemplaresTotales.toIntOrNull() ?: 1
                    val disp = if (libroParaEditar != null) {
                        // Ajustar disponibles si se cambia el total
                        val prestados = libroParaEditar.ejemplaresTotales - libroParaEditar.ejemplaresDisponibles
                        (cantTotales - prestados).coerceAtLeast(0)
                    } else {
                        cantTotales
                    }

                    val nuevoLibro = (libroParaEditar ?: Libro(
                        titulo = titulo,
                        autor = autor,
                        categoria = categoria
                    )).copy(
                        titulo = titulo.trim(),
                        autor = autor.trim(),
                        categoria = categoria.trim(),
                        isbn = isbn.trim(),
                        descripcion = descripcion.trim(),
                        formato = formato,
                        ejemplaresTotales = if (formato == FormatoLibro.DIGITAL) 1 else cantTotales,
                        ejemplaresDisponibles = if (formato == FormatoLibro.DIGITAL) 1 else disp,
                        ubicacion = if (formato == FormatoLibro.DIGITAL) "Repositorio Digital UNAMAD" else ubicacion.trim(),
                        archivoUrl = archivoUrl.trim()
                    )

                    onGuardar(nuevoLibro)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevoPrestamoDialog(
    libroPreseleccionado: Libro?,
    librosDisponibles: List<Libro>,
    onDismiss: () -> Unit,
    onRegistrar: (libroId: Long, nombreLector: String, codigoLector: String, carrera: String, telefono: String, diasPrestamo: Int, notas: String) -> Unit
) {
    var libroSeleccionado by remember {
        mutableStateOf(
            libroPreseleccionado?.takeIf {
                it.formato != FormatoLibro.DIGITAL && it.ejemplaresDisponibles > 0
            } ?: librosDisponibles.firstOrNull {
                it.formato != FormatoLibro.DIGITAL && it.ejemplaresDisponibles > 0
            }
        )
    }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var nombreLector by remember { mutableStateOf("") }
    var codigoLector by remember { mutableStateOf("") }
    var carreraOArea by remember { mutableStateOf("Ingeniería de Sistemas e Informática") }
    var telefonoLector by remember { mutableStateOf("") }
    var diasPrestamo by remember { mutableIntStateOf(7) }
    var notas by remember { mutableStateOf("") }

    var errorNombre by remember { mutableStateOf(false) }
    var errorCodigo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Registrar Préstamo de Libro",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Selector de Libro
                Text(
                    text = "Libro a prestar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = libroSeleccionado?.let { "${it.titulo} (${it.ejemplaresDisponibles} disp.)" } ?: "Seleccionar libro con stock",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        val candidatos = librosDisponibles.filter {
                            it.formato != FormatoLibro.DIGITAL && it.ejemplaresDisponibles > 0
                        }
                        if (candidatos.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No hay libros disponibles en stock") },
                                onClick = { dropdownExpanded = false }
                            )
                        } else {
                            candidatos.forEach { lib ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(text = lib.titulo, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${lib.autor} • ${lib.ejemplaresDisponibles} disp.",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        libroSeleccionado = lib
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Datos del Lector
                OutlinedTextField(
                    value = nombreLector,
                    onValueChange = {
                        nombreLector = it
                        errorNombre = it.isBlank()
                    },
                    label = { Text("Nombre del Estudiante o Docente *") },
                    isError = errorNombre,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = codigoLector,
                        onValueChange = {
                            codigoLector = it
                            errorCodigo = it.isBlank()
                        },
                        label = { Text("Código Universitario *") },
                        isError = errorCodigo,
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = telefonoLector,
                        onValueChange = { telefonoLector = it },
                        label = { Text("Teléfono") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = carreraOArea,
                    onValueChange = { carreraOArea = it },
                    label = { Text("Carrera / Escuela Profesional") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text(
                    text = "El código debe pertenecer a un estudiante registrado.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Plazo de préstamo
                Text(
                    text = "Plazo de Devolución Estimado",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(3, 7, 14).forEach { dias ->
                        FilterChip(
                            selected = diasPrestamo == dias,
                            onClick = { diasPrestamo = dias },
                            label = { Text("$dias días", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it },
                    label = { Text("Observaciones / Notas") },
                    placeholder = { Text("Ej. Presentación de tesis, estado físico del ejemplar...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (libroSeleccionado == null) return@Button
                    if (nombreLector.isBlank()) {
                        errorNombre = true
                        return@Button
                    }
                    if (codigoLector.isBlank()) {
                        errorCodigo = true
                        return@Button
                    }

                    onRegistrar(
                        libroSeleccionado!!.id,
                        nombreLector.trim(),
                        codigoLector.trim(),
                        carreraOArea.trim(),
                        telefonoLector.trim(),
                        diasPrestamo,
                        notas.trim()
                    )
                },
                enabled = libroSeleccionado != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Confirmar Préstamo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun DigitalViewerDialog(
    libro: Libro,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val cleanTitle = remember(libro.titulo) {
        libro.titulo.filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == ' ' }
            .trim()
            .replace(' ', '_')
            .ifBlank { "libro_${libro.id}" }
    }
    val fileName = "$cleanTitle.pdf"

    val downloadUrl = remember(libro.archivoUrl, libro.categoria, libro.titulo) {
        PdfUrlResolver.resolverUrlPdf(
            rawUrl = libro.archivoUrl,
            categoria = libro.categoria,
            titulo = libro.titulo
        )
    }

    fun abrirEnVisorExterno() {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(downloadUrl), "application/pdf")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            } catch (e2: Exception) {
                Toast.makeText(context, "No hay visor de PDF instalado en el dispositivo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun descargarPdf() {
        try {
            val uri = Uri.parse(downloadUrl)
            val request = DownloadManager.Request(uri)
                .setTitle(fileName)
                .setDescription("Descargando '${libro.titulo}' desde Biblioteca UNAMAD...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36")
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(context, "Iniciando descarga en segundo plano...", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            abrirEnVisorExterno()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Cabecera del Visor PDF Oficial
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar visor",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = libro.titulo,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${libro.autor} • ${libro.categoria}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = { abrirEnVisorExterno() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Abrir en visor externo",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Visor PDF nativo directo (PdfRenderer sobre archivo descargado en caché)
                NativePdfViewer(
                    pdfUrl = downloadUrl,
                    onOpenExternal = { abrirEnVisorExterno() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { descargarPdf() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Descargar PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cerrar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
