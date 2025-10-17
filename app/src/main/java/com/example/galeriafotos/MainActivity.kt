package com.example.galeriafotos

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.example.galeriafotos.ui.theme.GaleriaFotosTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GaleriaFotosTheme {
                GaleriaFotosApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GaleriaFotosApp() {
    val context = LocalContext.current
    val fotos = remember { mutableStateListOf<Foto>() }
    var selectedIndex by remember { mutableStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf<Pair<Int, Foto>?>(null) }
    var showDeleteDialog by remember { mutableStateOf<Int?>(null) }
    var tempUri by remember { mutableStateOf<Uri?>(null) }
    var tempNombre by remember { mutableStateOf("") }
    var cameraImageUri by remember { mutableStateOf<Uri?>(null) }
    var isEdit by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf(-1) }
    var editFoto by remember { mutableStateOf<Foto?>(null) }

    // Función para guardar foto en la galería pública del dispositivo
    fun savePhotoToGallery(photoUri: Uri, displayName: String): Uri? {
        return try {
            val inputStream = context.contentResolver.openInputStream(photoUri) ?: return null

            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GaleriaFotos")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

            imageUri?.let { uri ->
                resolver.openOutputStream(uri)?.use { outputStream ->
                    inputStream.copyTo(outputStream)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
            }

            inputStream.close()
            imageUri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Lanzador para tomar foto
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success: Boolean ->
        if (success && cameraImageUri != null) {
            tempUri = cameraImageUri
            showAddDialog = true
        }
    }
    val takeEditPictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success: Boolean ->
        if (success && cameraImageUri != null && editFoto != null) {
            tempUri = cameraImageUri
            showEditDialog = Pair(editIndex, editFoto!!.copy(uri = cameraImageUri.toString()))
        }
    }

    // Crear archivo para foto usando FileProvider
    fun createImageFile(): Uri? {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val storageDir = context.getExternalFilesDir("images")
        val file = File(storageDir, "JPEG_${timeStamp}.jpg")
        return try {
            file.createNewFile()
            FileProvider.getUriForFile(
                context,
                "com.example.galeriafotos.fileprovider",
                file
            )
        } catch (e: Exception) {
            null
        }
    }

    // Cargar fotos al iniciar
    LaunchedEffect(Unit) {
        val cargadas = FotoRepository.cargarFotos(context)
        val fotosValidas = cargadas.filter { foto ->
            try {
                val uri = Uri.parse(foto.uri)
                // Verificar si la URI es válida intentando abrir un stream
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            } catch (e: Exception) {
                false
            }
        }
        fotos.clear()
        fotos.addAll(fotosValidas)
        if (fotosValidas.isNotEmpty()) {
            selectedIndex = 0
        }
    }
    // Guardar fotos cada vez que cambian
    LaunchedEffect(fotos) {
        FotoRepository.guardarFotos(context, fotos)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Galería de Fotos") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                tempUri = null
                tempNombre = ""
                showAddDialog = true
            }) {
                Text("+")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Foto seleccionada
            if (fotos.isNotEmpty()) {
                val foto = fotos[selectedIndex]
                val imageUri = Uri.parse(foto.uri)
                Image(
                    painter = rememberAsyncImagePainter(imageUri),
                    contentDescription = foto.nombre,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color.LightGray),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = foto.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(8.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color.LightGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Sin fotos")
                }
            }
            HorizontalDivider()
            // Lista de fotos
            LazyColumn(modifier = Modifier.fillMaxHeight(0.8f)) {
                itemsIndexed(fotos) { idx, foto ->
                    val imageUri = Uri.parse(foto.uri)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedIndex = idx }
                            .background(
                                if (idx == selectedIndex) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else Color.Transparent
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(imageUri),
                            contentDescription = foto.nombre,
                            modifier = Modifier.size(56.dp),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(foto.nombre, Modifier.weight(1f))
                        IconButton(onClick = {
                            editIndex = idx
                            editFoto = foto
                            tempNombre = foto.nombre
                            showEditDialog = Pair(idx, foto)
                        }) {
                            Icon(painterResource(android.R.drawable.ic_menu_edit), contentDescription = "Editar")
                        }
                        IconButton(onClick = { showDeleteDialog = idx }) {
                            Icon(painterResource(android.R.drawable.ic_menu_delete), contentDescription = "Eliminar")
                        }
                    }
                }
            }
        }
        // Diálogo para agregar foto
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Agregar Foto") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = tempNombre,
                            onValueChange = { tempNombre = it },
                            label = { Text("Nombre de la foto") }
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            val uri = createImageFile()
                            if (uri != null) {
                                cameraImageUri = uri
                                takePictureLauncher.launch(uri)
                            }
                        }) {
                            Text("Tomar foto")
                        }
                        if (tempUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(tempUri),
                                contentDescription = "Previsualización",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .background(Color.LightGray),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (tempUri != null && tempNombre.isNotBlank()) {
                            // Guardar foto en la galería pública del dispositivo
                            val galleryUri = savePhotoToGallery(tempUri!!, "${tempNombre}_${System.currentTimeMillis()}.jpg")
                            if (galleryUri != null) {
                                fotos.add(Foto(tempNombre, galleryUri.toString()))
                                selectedIndex = fotos.lastIndex
                                FotoRepository.guardarFotos(context, fotos)
                                Toast.makeText(context, "Foto guardada en la galería", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Error al guardar en galería", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showAddDialog = false
                        tempUri = null
                        tempNombre = ""
                    }) { Text("Agregar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showAddDialog = false
                        tempUri = null
                        tempNombre = ""
                    }) { Text("Cancelar") }
                }
            )
        }
        // Diálogo para editar foto
        showEditDialog?.let { (idx, foto) ->
            var nombre by remember { mutableStateOf(foto.nombre) }
            AlertDialog(
                onDismissRequest = { showEditDialog = null },
                title = { Text("Editar Foto") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = nombre,
                            onValueChange = { nombre = it },
                            label = { Text("Nombre de la foto") }
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            val uri = createImageFile()
                            if (uri != null) {
                                cameraImageUri = uri
                                takeEditPictureLauncher.launch(uri)
                            }
                        }) {
                            Text("Retomar foto")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (tempUri != null) {
                            // Si se retomó la foto, guardarla en la galería
                            val galleryUri = savePhotoToGallery(tempUri!!, "${nombre}_${System.currentTimeMillis()}.jpg")
                            if (galleryUri != null) {
                                fotos[idx] = foto.copy(nombre = nombre, uri = galleryUri.toString())
                                Toast.makeText(context, "Foto guardada en la galería", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            // Solo cambiar el nombre
                            fotos[idx] = foto.copy(nombre = nombre)
                        }
                        FotoRepository.guardarFotos(context, fotos)
                        showEditDialog = null
                        tempUri = null
                    }) { Text("Guardar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showEditDialog = null
                        tempUri = null
                    }) { Text("Cancelar") }
                }
            )
        }
        // Diálogo para eliminar foto
        showDeleteDialog?.let { idx ->
            AlertDialog(
                onDismissRequest = { showDeleteDialog = null },
                title = { Text("Eliminar Foto") },
                text = { Text("¿Seguro que deseas eliminar esta foto?") },
                confirmButton = {
                    TextButton(onClick = {
                        fotos.removeAt(idx)
                        if (selectedIndex >= fotos.size) selectedIndex = fotos.lastIndex.coerceAtLeast(0)
                        FotoRepository.guardarFotos(context, fotos)
                        showDeleteDialog = null
                    }) { Text("Eliminar") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = null }) { Text("Cancelar") }
                }
            )
        }
    }
}
