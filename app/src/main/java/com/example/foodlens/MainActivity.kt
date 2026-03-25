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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.BorderStroke

val PremiumTeal = Color(0xFF00BFA5)
val SoftIndigo = Color(0xFF5C6BC0)
val GlassWhite = Color(0xCCFFFFFF)
val VibrantCoral = Color(0xFFFF7043)
val PremiumPurple = Color(0xFF7E57C2)
val BackgroundSoft = Color(0xFFF8F9FE)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.shadow(8.dp, RoundedCornerShape(24.dp), clip = false),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = GlassWhite),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
        content = content
    )
}

val SoftGreen = Color(0xFF1B5E20) // Deep Forest Green
val SoftBlue = Color(0xFF4FC3F7)
val CardGray = Color(0xFFF9F9F9)
val HealthScoreGreen = Color(0xFFE8F5E9)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodLensAppShell(viewModel: MainViewModel) {
    var selectedTab by remember { mutableStateOf("home") }
    var selectedHistoryItem by remember { mutableStateOf<HistoryItem?>(null) }
    val sheetState = rememberModalBottomSheetState()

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
                    selected = selectedTab == "ravana",
                    onClick = { selectedTab = "ravana" },
                    icon = { Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(if(selectedTab == "ravana") SoftGreen else Color.Gray), contentAlignment = Alignment.Center) { Text("R", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) } },
                    label = { Text("Ravana") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
                NavigationBarItem(
                    selected = selectedTab == "profile",
                    onClick = { selectedTab = "profile" },
                    icon = { Icon(Icons.Default.Settings, "Settings") },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = SoftGreen, selectedTextColor = SoftGreen, indicatorColor = SoftGreen.copy(alpha = 0.2f))
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                "home" -> {
                    val historyList by viewModel.historyList.collectAsState()
                    DashboardScreen(viewModel, historyList, onHistoryClick = { selectedHistoryItem = it })
                }
                "scan" -> FoodLensScreen(viewModel)
                "ravana" -> RavanaChatScreen(viewModel)
                "history" -> {
                    ActivityScreen(viewModel, onHistoryClick = { selectedHistoryItem = it })
                }
                "profile" -> {
                    ProfileScreen(viewModel)
                }
            }
        }
    }

    // Centered Detail Sheet
    if (selectedHistoryItem != null) {
        ModalBottomSheet(onDismissRequest = { selectedHistoryItem = null }, sheetState = sheetState) {
            HistoryDetailView(selectedHistoryItem!!)
        }
    }
}

@Composable
fun RavanaChatScreen(viewModel: MainViewModel) {
    val chatHistory by viewModel.ravanaChatHistory.collectAsState()
    val isTyping by viewModel.isRavanaTyping.collectAsState()
    var userText by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Chat with Ravana", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp))
        
        Column(modifier = Modifier.weight(1f).verticalScroll(scrollState)) {
            chatHistory.forEach { msg ->
                val isAssistant = msg.role == "assistant"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (isAssistant) Arrangement.Start else Arrangement.End
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isAssistant) Color(0xFFF0F0F0) else PremiumTeal),
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Text(
                            text = msg.content,
                            modifier = Modifier.padding(12.dp),
                            color = if (isAssistant) Color.Black else Color.White
                        )
                    }
                }
            }
            if (isTyping) {
                Text("Ravana is typing...", fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 12.sp, color = Color.Gray)
            }
        }
        
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = userText,
                onValueChange = { userText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Talk to Ravana...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { 
                    viewModel.sendRavanaMessage(userText)
                    userText = ""
                },
                modifier = Modifier.background(PremiumTeal, CircleShape)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Send", tint = Color.White)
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
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FoodLens",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = PremiumTeal
            )
        }

        // Shrunk Image Placeholder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF5F5F5)),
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

        // Compact Buttons
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { cameraLauncher.launch() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Text("Take Photo", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Text("Choose Image", fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Compact Mode Toggle
        Row(
            modifier = Modifier.padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Online", fontSize = 12.sp, color = if (!isOfflineMode) PremiumTeal else Color.Gray, fontWeight = if (!isOfflineMode) FontWeight.Bold else FontWeight.Normal)
            Switch(
                checked = isOfflineMode,
                onCheckedChange = { viewModel.toggleOfflineMode(it) },
                modifier = Modifier.padding(horizontal = 8.dp).scale(0.8f)
            )
            Text(text = "Offline", fontSize = 12.sp, color = if (isOfflineMode) PremiumTeal else Color.Gray, fontWeight = if (isOfflineMode) FontWeight.Bold else FontWeight.Normal)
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

        // Results Card (Expanded & Prominent)
        if (nutritionState !is NutritionState.Idle) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    when (nutritionState) {
                        is NutritionState.Loading -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text("Nutritionist is analyzing...", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
                                ShimmerItem(height = 20.dp, widthFraction = 0.6f)
                                Spacer(modifier = Modifier.height(12.dp))
                                ShimmerItem(height = 150.dp, widthFraction = 1f)
                                Spacer(modifier = Modifier.height(12.dp))
                                ShimmerItem(height = 20.dp, widthFraction = 0.8f)
                            }
                        }
                        is NutritionState.Success -> {
                            val result = (nutritionState as NutritionState.Success).result
                            NutritionResultComponent(result = result, viewModel = viewModel)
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
fun NutritionResultComponent(result: String, viewModel: MainViewModel) {
    var portionMultiplier by remember { mutableIntStateOf(1) }
    
    val rawLines = result.split("\n").map { it.trim() }.filter { it.isNotBlank() }
    val foodNameLine = rawLines.firstOrNull { it.lowercase().startsWith("food name:") }
    val scoreLine = rawLines.firstOrNull { it.lowercase().startsWith("score:") }
    
    val foodName = foodNameLine?.substringAfter(":")?.trim()?.removeSurrounding("**")?.removeSurrounding("*")?.ifEmpty { "Mixed Meal" } ?: "Mixed Meal"
    
    var todayCals = 0
    var prot = "0g"
    var fat = "0g"
    var carbs = "0g"
    var fiber = "0g"
    val itemBreakdown = mutableListOf<Pair<String, String>>()
    
    // ... Parsing stays the same (keeping robust logic) ...
    if (result.contains("|") && result.contains("---")) {
        val tableLines = result.split("\n").map { it.trim() }.filter { it.startsWith("|") && !it.contains("---") }
        if (tableLines.size >= 2) {
            var calcCals = 0
            var calcProt = 0f
            var calcCarbs = 0f
            var calcFat = 0f
            var calcFiber = 0f
            
            tableLines.forEach { line ->
                val lowerLine = line.lowercase()
                if (!lowerLine.contains("total") && !lowerLine.contains("item")) {
                    val cells = line.split("|").filter { it.isNotBlank() }.map { it.trim() }
                    if (cells.size >= 7) {
                        val c = Regex("\\d+").find(cells[2])?.value?.toIntOrNull() ?: 0
                        val p = Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                        val cb = Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                        val f = Regex("\\d+").find(cells[5])?.value?.toFloatOrNull() ?: 0f
                        val fb = Regex("\\d+").find(cells[6])?.value?.toFloatOrNull() ?: 0f
                        calcCals += c
                        calcProt += p
                        calcCarbs += cb
                        calcFat += f
                        calcFiber += fb
                        itemBreakdown.add(cells[0] to "$c Cal")
                    } else if (cells.size >= 3) {
                         val c = Regex("\\d+").find(cells[2])?.value?.toIntOrNull() ?: 0
                         itemBreakdown.add(cells[0] to "$c Cal")
                         calcCals += c
                    }
                }
            }
            val totalRow = tableLines.find { line -> line.lowercase().contains("total") }
            if (totalRow != null) {
                val cells = totalRow.split("|").filter { it.isNotBlank() }.map { it.trim() }
                if (cells.size >= 7) {
                    todayCals = Regex("\\d+").find(cells[2])?.value?.toIntOrNull() ?: 0
                    prot = cells[3]; carbs = cells[4]; fat = cells[5]; fiber = cells[6]
                }
            }
            if (todayCals == 0 && calcCals > 0) {
                todayCals = calcCals; prot = "${calcProt.toInt()}g"; carbs = "${calcCarbs.toInt()}g"; fat = "${calcFat.toInt()}g"; fiber = "${calcFiber.toInt()}g"
            }
        }
    }

    val displayCals = (todayCals * portionMultiplier)
    val displayProt = if (prot.contains("g")) "${(Regex("\\d+").find(prot)?.value?.toFloatOrNull() ?: 0f) * portionMultiplier}g" else prot
    val displayCarbs = if (carbs.contains("g")) "${(Regex("\\d+").find(carbs)?.value?.toFloatOrNull() ?: 0f) * portionMultiplier}g" else carbs
    val displayFat = if (fat.contains("g")) "${(Regex("\\d+").find(fat)?.value?.toFloatOrNull() ?: 0f) * portionMultiplier}g" else fat
    val displayFiber = if (fiber.contains("g")) "${(Regex("\\d+").find(fiber)?.value?.toFloatOrNull() ?: 0f) * portionMultiplier}g" else fiber

    Column(modifier = Modifier.fillMaxWidth().background(
        Brush.verticalGradient(listOf(Color(0xFFEDE7F6), BackgroundSoft, Color.White))
    )) {
        // 1. Hero Header (Mesh Gradient style)
        Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(PremiumPurple.copy(alpha = 0.2f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width))
                drawCircle(Brush.radialGradient(listOf(PremiumTeal.copy(alpha = 0.15f), Color.Transparent), center = Offset(0f, size.height), radius = size.width))
            }
            
            Column(modifier = Modifier.padding(24.dp).align(Alignment.BottomStart)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = foodName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color(0xFF1A237E), modifier = Modifier.weight(1f))
                    // Multiplier Switch
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(GlassWhite, RoundedCornerShape(16.dp)).padding(4.dp)) {
                        IconButton(onClick = { if (portionMultiplier > 1) portionMultiplier-- }, modifier = Modifier.size(32.dp)) {
                            Text("-", fontWeight = FontWeight.Bold, color = PremiumPurple)
                        }
                        Text("x$portionMultiplier", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp), color = PremiumPurple, fontSize = 14.sp)
                        IconButton(onClick = { portionMultiplier++ }, modifier = Modifier.size(32.dp)) {
                            Text("+", fontWeight = FontWeight.Bold, color = PremiumPurple)
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
            // 2. Main Calories Circle Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("TOTAL CALORIES", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, letterSpacing = 2.sp)
                        Text("$displayCals", fontSize = 56.sp, fontWeight = FontWeight.Black, color = PremiumPurple)
                        Text("kcal", fontSize = 16.sp, color = Color.Gray)
                    }
                    Box(modifier = Modifier.size(80.dp).clip(CircleShape).background(PremiumPurple.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                        Text("🔥", fontSize = 40.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Elegant Macro Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CompactMacroCard("Protein", displayProt, "🥩", Color(0xFFEF5350), Modifier.weight(1f))
                CompactMacroCard("Carbs", displayCarbs, "🍞", Color(0xFF66BB6A), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CompactMacroCard("Fat", displayFat, "💧", Color(0xFFFFA726), Modifier.weight(1f))
                CompactMacroCard("Fiber", displayFiber, "🥗", Color(0xFF26A69A), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(32.dp))
            
            Text("ITEMIZED BREAKDOWN", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray, letterSpacing = 1.sp)
            Spacer(modifier = Modifier.height(12.dp))
            
            // 4. Breakdown List on Glass
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    itemBreakdown.forEachIndexed { index, pair ->
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pair.first, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            Text(pair.second, color = PremiumPurple, fontWeight = FontWeight.Bold)
                        }
                        if (index < itemBreakdown.size - 1) HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color(0xFFEEEEEE))
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
            
            // 5. Final Action
            Button(
                onClick = { 
                    val finalizedResult = """
                        Food Name: $foodName
                        Portion: x$portionMultiplier
                        | Nutrient | Amount |
                        |---|---|
                        | Total Calories | $displayCals |
                        | Protein | $displayProt |
                        | Carbohydrates | $displayCarbs |
                        | Fats | $displayFat |
                        | Fiber | $displayFiber |
                    """.trimIndent()
                    viewModel.saveMultipliedResult(finalizedResult)
                    viewModel.resetNutritionState()
                }, 
                modifier = Modifier.fillMaxWidth().height(60.dp).shadow(12.dp, RoundedCornerShape(30.dp)), 
                shape = RoundedCornerShape(30.dp), 
                colors = ButtonDefaults.buttonColors(containerColor = PremiumPurple)
            ) {
                Text("SAVE RECORD", fontWeight = FontWeight.Black, letterSpacing = 1.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun CompactMacroCard(label: String, value: String, emoji: String, color: Color, modifier: Modifier) {
    GlassCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(emoji, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
            Text(label, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MacroSmallCard(label: String, value: String, emoji: String, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF9F9F9)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(emoji, fontSize = 20.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, fontSize = 11.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color.Black)
        }
    }
}

@Composable
fun DailyMacroDashboard(date: String, items: List<HistoryItem>) {
    var totalCals = 0f
    var totalProtein = 0f
    var totalCarbs = 0f
    var totalFats = 0f
    
    items.forEach { item ->
        val lines = item.nutritionText.split("\n")
        var foundTotal = false
        lines.forEach { line ->
            val lower = line.lowercase()
            if (lower.contains("|") && lower.contains("total")) {
                val cells = line.split("|").filter { it.isNotBlank() }
                if (cells.size >= 6) {
                    totalCals += Regex("\\d+").find(cells[2])?.value?.toFloatOrNull() ?: 0f
                    totalProtein += Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                    totalCarbs += Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                    totalFats += Regex("\\d+").find(cells[5])?.value?.toFloatOrNull() ?: 0f
                    foundTotal = true
                }
            }
        }
        if (!foundTotal) {
            // Fallback: sum all rows
            lines.drop(2).forEach { line ->
                if (line.contains("|") && !line.lowercase().contains("item") && !line.lowercase().contains("---")) {
                    val cells = line.split("|").filter { it.isNotBlank() }
                    if (cells.size >= 6) {
                        totalCals += Regex("\\d+").find(cells[2])?.value?.toFloatOrNull() ?: 0f
                        totalProtein += Regex("\\d+").find(cells[3])?.value?.toFloatOrNull() ?: 0f
                        totalCarbs += Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                        totalFats += Regex("\\d+").find(cells[5])?.value?.toFloatOrNull() ?: 0f
                    }
                }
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
