package com.example.foodlens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.initialize(applicationContext)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FoodLensScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodLensScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val selectedBitmap by viewModel.selectedImageBitmap.collectAsState()
    val nutritionState by viewModel.nutritionState.collectAsState()
    val isOfflineMode by viewModel.isOfflineMode.collectAsState()
    val historyList by viewModel.historyList.collectAsState()
    var showHistorySheet by remember { mutableStateOf(false) }

    // Gallery Launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, it)
                ImageDecoder.decodeBitmap(source)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, it)
            }
            // Ensure bitmap is mutable/compatible for compression if needed
            viewModel.setImageBitmap(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        }
    }

    // Camera Launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        bitmap?.let {
            viewModel.setImageBitmap(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FoodLens",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { showHistorySheet = true }) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = "History")
            }
        }

        // Image Placeholder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.LightGray),
            contentAlignment = Alignment.Center
        ) {
            if (selectedBitmap != null) {
                Image(
                    bitmap = selectedBitmap!!.asImageBitmap(),
                    contentDescription = "Selected Food",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "No Image Selected",
                    color = Color.DarkGray,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(onClick = { cameraLauncher.launch() }) {
                Text("Take Photo")
            }
            Button(onClick = { galleryLauncher.launch("image/*") }) {
                Text("Choose Image")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Mode Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Online", fontWeight = if (!isOfflineMode) FontWeight.Bold else FontWeight.Normal)
            Switch(
                checked = isOfflineMode,
                onCheckedChange = { viewModel.toggleOfflineMode(it) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Text(text = "Offline", fontWeight = if (isOfflineMode) FontWeight.Bold else FontWeight.Normal)
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Calculate Button
        if (selectedBitmap != null && nutritionState !is NutritionState.Loading) {
            FloatingActionButton(
                onClick = { viewModel.calculateNutrition() },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Default.AddCircle, contentDescription = "Calculate")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Calculate Nutrition")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Results Card
        if (nutritionState !is NutritionState.Idle) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopStart
                ) {
                    when (nutritionState) {
                        is NutritionState.Loading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
                            ) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Analyzing food...")
                            }
                        }
                        is NutritionState.Success -> {
                            val result = (nutritionState as NutritionState.Success).result
                            NutritionResultComponent(result = result)
                        }
                        is NutritionState.Error -> {
                            val error = (nutritionState as NutritionState.Error).message
                            Text(
                                text = "Error: $error",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> {}
                    }
                }
            }
        }

        if (showHistorySheet) {
            ModalBottomSheet(
                onDismissRequest = { showHistorySheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "Nutrition History",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    if (historyList.isEmpty()) {
                        Text("No past meals analyzed yet.")
                        Spacer(modifier = Modifier.height(32.dp))
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(historyList) { item ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(text = item.dateString, fontWeight = FontWeight.Bold)
                                            Text(text = item.mode, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = item.nutritionText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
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
}

@Composable
fun NutritionResultComponent(result: String) {
    var foodName: String? = null
    var remainingText = result

    // Extract Food Name if it exists (from Nvidia "Food Name:" or Offline "Class:")
    val rawLines = result.split("\n").map { it.trim() }.filter { it.isNotBlank() }
    val foodNameLine = rawLines.firstOrNull { it.lowercase().startsWith("food name:") || it.lowercase().startsWith("class:") }
    
    if (foodNameLine != null) {
        foodName = foodNameLine.substringAfter(":").trim().removeSurrounding("**").removeSurrounding("*")
        // Clean up offline headers
        remainingText = rawLines.filter { 
            it != foodNameLine && !it.lowercase().contains("offline prediction") && !it.contains("----") 
        }.joinToString("\n")
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (foodName != null) {
            Text(
                text = foodName!!.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp).align(Alignment.CenterHorizontally)
            )
        }

        var parsedTable = false
        if (remainingText.contains("|") && remainingText.contains("---")) {
            val lines = remainingText.split("\n").map { it.trim() }.filter { it.isNotBlank() && it.startsWith("|") }
            if (lines.size >= 3) {
                val headers = lines[0].split("|").map { it.trim().removeSurrounding("**").removeSurrounding("*") }.filter { it.isNotBlank() }
                val dataRows = lines.drop(2).map { row -> row.split("|").map { it.trim().removeSurrounding("**").removeSurrounding("*") }.filter { it.isNotBlank() } }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                ) {
                    // Header Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(12.dp)
                    ) {
                        headers.forEach { header ->
                            Text(
                                text = header,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // Data Rows
                    dataRows.forEachIndexed { index, rowColumns ->
                        val bgColor = if (index % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                                .padding(12.dp)
                        ) {
                            rowColumns.forEach { col ->
                                Text(
                                    text = col,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 1.dp)
                    }
                }
                parsedTable = true
            }
        }

        if (!parsedTable && remainingText.isNotBlank()) {
            // Fallback text if no table
            Text(
                text = remainingText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
