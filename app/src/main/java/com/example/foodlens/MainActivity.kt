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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip

val SoftGreen = Color(0xFF66BB6A)
val SoftBlue = Color(0xFF4FC3F7)
val CardGray = Color(0xFFF5F5F5)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.initialize(applicationContext)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                FoodLensAppShell(viewModel)
            }
        }
    }
}

@Composable
fun FoodLensAppShell(viewModel: MainViewModel) {
    var selectedTab by remember { mutableStateOf("home") }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == "home",
                    onClick = { selectedTab = "home" },
                    icon = { Icon(Icons.Default.Home, "Home") },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
                NavigationBarItem(
                    selected = selectedTab == "history",
                    onClick = { selectedTab = "history" },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, "Activity") },
                    label = { Text("Activity") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
                
                // Prominent Circular Camera Scan Button
                NavigationBarItem(
                    selected = selectedTab == "scan",
                    onClick = { selectedTab = "scan" },
                    icon = { 
                        Box(
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(SoftGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, "Scan", tint = Color.White) 
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
                )

                NavigationBarItem(
                    selected = selectedTab == "reports",
                    onClick = { selectedTab = "reports" },
                    icon = { Icon(Icons.Default.Info, "Reports") },
                    label = { Text("Reports") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
                NavigationBarItem(
                    selected = selectedTab == "profile",
                    onClick = { selectedTab = "profile" },
                    icon = { Icon(Icons.Default.Person, "Profile") },
                    label = { Text("Profile") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                "home" -> {
                    val historyList by viewModel.historyList.collectAsState()
                    DashboardScreen(viewModel, historyList)
                }
                "scan" -> FoodLensScreen(viewModel)
                "history" -> {
                    val historyList by viewModel.historyList.collectAsState()
                    ActivityScreen(historyList)
                }
                "reports" -> {
                    ReportsScreen()
                }
                "profile" -> {
                    ProfileScreen(viewModel)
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
        }

        // Image Placeholder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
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
    }
}

@Composable
fun NutritionResultComponent(result: String) {
    var foodName: String? = null
    var remainingText = result

    // Extract Headers
    val rawLines = result.split("\n").map { it.trim() }.filter { it.isNotBlank() }
    val foodNameLine = rawLines.firstOrNull { it.lowercase().startsWith("food name:") || it.lowercase().startsWith("class:") }
    val tagsLine = rawLines.firstOrNull { it.lowercase().startsWith("tags:") }
    
    var tagsList: List<String> = emptyList()
    if (tagsLine != null) {
        tagsList = tagsLine.substringAfter(":").split(",").map { it.trim().removeSurrounding("**").removeSurrounding("*") }.filter { it.isNotEmpty() }
    }
    if (foodNameLine != null) {
        foodName = foodNameLine.substringAfter(":").trim().removeSurrounding("**").removeSurrounding("*")
    }
    
    // Clean up
    remainingText = rawLines.filter { 
        it != foodNameLine && it != tagsLine && !it.lowercase().contains("offline prediction") && !it.contains("----") 
    }.joinToString("\n")

    var portionMultiplier by remember { mutableFloatStateOf(1f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (foodName != null) {
            Text(
                text = foodName.uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally)
            )
        }

        if (tagsList.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.Center
            ) {
                tagsList.forEach { tag ->
                    AssistChip(
                        onClick = { },
                        label = { Text(tag) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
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
                    // Portion Adjuster Strip
                    Row(
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Portion Multiplier:", fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { if (portionMultiplier > 0.25f) portionMultiplier -= 0.25f }, 
                                modifier = Modifier.size(36.dp), 
                                contentPadding = PaddingValues(0.dp)
                            ) { Text("-") }
                            
                            val multText = if (portionMultiplier % 1.0f == 0.0f) portionMultiplier.toInt().toString() else "%.2f".format(portionMultiplier)
                            Text(
                                text = "x$multText",
                                modifier = Modifier.width(64.dp),
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            
                            OutlinedButton(
                                onClick = { portionMultiplier += 0.25f }, 
                                modifier = Modifier.size(36.dp), 
                                contentPadding = PaddingValues(0.dp)
                            ) { Text("+") }
                        }
                    }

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
                                var displayCol = col
                                if (portionMultiplier != 1f) {
                                    displayCol = displayCol.replace(Regex("\\d+(?:\\.\\d+)?")) { matchResult ->
                                        val floatNum = matchResult.value.toFloatOrNull()
                                        if (floatNum != null) {
                                            val newNum = floatNum * portionMultiplier
                                            if (newNum % 1.0 == 0.0) newNum.toInt().toString() else "%.1f".format(newNum)
                                        } else matchResult.value
                                    }
                                }
                                Text(
                                    text = displayCol,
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
            Text(
                text = remainingText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun DailyMacroDashboard(date: String, items: List<NutritionHistoryItem>) {
    var totalCals = 0f
    var totalProtein = 0f
    var totalCarbs = 0f
    var totalFats = 0f
    
    items.forEach { item ->
        val lines = item.nutritionText.split("\n")
        lines.forEach { line ->
            val lower = line.lowercase()
            if (lower.contains("|")) {
                val match = Regex("(\\d+(?:\\.\\d+)?)\\s*(kcal|g|mg)", RegexOption.IGNORE_CASE).find(line.split("|").filter { it.isNotBlank() }.lastOrNull() ?: "")
                val num = match?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
                if (lower.contains("calories")) totalCals += num
                else if (lower.contains("protein")) totalProtein += num
                else if (lower.contains("carbohydrates") || lower.contains("carbs")) totalCarbs += num
                else if (lower.contains("fats")) totalFats += num
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), 
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Summary for $date", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
            
            MacroProgressBar("Calories", totalCals, 2000f, "kcal", Color(0xFFE53935))
            MacroProgressBar("Protein", totalProtein, 60f, "g", Color(0xFF1E88E5))
            MacroProgressBar("Carbs", totalCarbs, 250f, "g", Color(0xFF43A047))
            MacroProgressBar("Fats", totalFats, 65f, "g", Color(0xFFFDD835))
        }
    }
}

@Composable
fun MacroProgressBar(label: String, amount: Float, target: Float, unit: String, color: Color) {
    val progress = (amount / target).coerceIn(0f, 1f)
    val targetInt = target.toInt()
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, modifier = Modifier.weight(0.3f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(0.4f).height(8.dp).clip(RoundedCornerShape(4.dp)), color = color, trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
        Text(text = "${amount.toInt()}/$targetInt $unit", modifier = Modifier.weight(0.3f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
    }
}
