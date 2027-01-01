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
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.initialize(applicationContext)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                AppBackground {
                    FoodLensAppShell(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodLensAppShell(viewModel: MainViewModel) {
    var selectedTab by remember { mutableStateOf("home") }
    var previousTab by remember { mutableStateOf("home") }
    var selectedHistoryItem by remember { mutableStateOf<HistoryItem?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    val context = LocalContext.current

    val tabList = listOf("home", "history", "scan", "ravana", "profile")
    
    Scaffold(
        modifier = Modifier.blur(if (showExitDialog) 12.dp else 0.dp),
        containerColor = Color.Transparent,
        bottomBar = {
            NeumorphicNavShell {
                val items = listOf(
                    Triple("home", Icons.Default.Home, "Home"),
                    Triple("history", Icons.AutoMirrored.Filled.List, "Activity"),
                    Triple("scan", Icons.Default.PhotoCamera, "Scan"),
                    Triple("ravana", Icons.Default.AutoAwesome, "Ravana"),
                    Triple("profile", Icons.Default.Settings, "Profile")
                )
                
                items.forEach { (tab, icon, label) ->
                    val isSelected = selectedTab == tab
                    val animatedScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.2f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "scale"
                    )
                    val animatedColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.4f),
                        animationSpec = tween(300),
                        label = "color"
                    )
                    val animatedBgAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 0.15f else 0f,
                        animationSpec = tween(300),
                        label = "bg"
                    )

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { 
                                previousTab = selectedTab
                                selectedTab = tab 
                            }
                            .background(Color.White.copy(alpha = animatedBgAlpha))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .graphicsLayer(scaleX = animatedScale, scaleY = animatedScale),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = animatedColor,
                            modifier = Modifier.size(24.dp)
                        )
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val currentIndex = tabList.indexOf(targetState)
                    val prevIndex = tabList.indexOf(initialState)
                    if (currentIndex > prevIndex) {
                        (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut())
                    } else {
                        (slideInHorizontally { -it } + fadeIn()).togetherWith(slideOutHorizontally { it } + fadeOut())
                    }.using(SizeTransform(clip = false))
                },
                label = "screen_transition"
            ) { targetTab ->
                when (targetTab) {
                    "home" -> {
                        val historyList by viewModel.historyList.collectAsState()
                        DashboardScreen(
                            viewModel = viewModel, 
                            historyList = historyList, 
                            onHistoryClick = { selectedHistoryItem = it },
                            onScanClick = { 
                                previousTab = selectedTab
                                selectedTab = "scan" 
                            }
                        )
                    }
                    "scan" -> FoodLensScreen(viewModel)
                    "ravana" -> RavanaChatScreen(viewModel)
                    "history" -> ActivityScreen(viewModel, onHistoryClick = { selectedHistoryItem = it })
                    "profile" -> ProfileScreen(viewModel)
                }
            }
        }
    }

    if (selectedHistoryItem != null) {
        ModalBottomSheet(onDismissRequest = { selectedHistoryItem = null }, sheetState = sheetState) {
            HistoryDetailView(selectedHistoryItem!!)
        }
    }

    if (showExitDialog) {
        ExitConfirmDialog(
            onConfirm = { (context as? ComponentActivity)?.finish() },
            onDismiss = { showExitDialog = false }
        )
    }

    BackHandler(enabled = true) {
        if (selectedTab != "home") {
            selectedTab = "home"
        } else {
            showExitDialog = true
        }
    }
}

@Composable
fun ExitConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            cornerRadius = 24
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(PremiumPurple.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings, // Using Settings as a placeholder for power/exit if needed, or just stay minimal
                        contentDescription = null,
                        tint = PremiumPurple,
                        modifier = Modifier.size(32.dp)
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "Exit FoodLens?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Are you sure you want to close the app? Your fitness progress is being tracked.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PremiumPurple)
                    ) {
                        Text("Exit", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun RavanaChatScreen(viewModel: MainViewModel) {
    var selectedCategory by remember { mutableStateOf(RavanaCategory.FOOD) }
    val chatHistory by viewModel.getHistoryFlow(selectedCategory).collectAsState()
    val isTyping by viewModel.isRavanaTyping.collectAsState()
    var userText by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = "Ravana AI Health",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = Color.White,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        // Category Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RavanaCategory.entries.forEach { category ->
                val isSelected = selectedCategory == category
                AssistChip(
                    onClick = { selectedCategory = category },
                    label = { Text(category.name, fontWeight = FontWeight.Bold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isSelected) PremiumPurple else Color.White.copy(alpha = 0.1f),
                        labelColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f)
                    ),
                    border = AssistChipDefaults.assistChipBorder(borderColor = Color.Transparent, enabled = true)
                )
            }
        }

        // Chat List on Glass
        GlassBox(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(scrollState)) {
                chatHistory.forEach { msg ->
                    val isAssistant = msg.role == "assistant"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = if (isAssistant) Arrangement.Start else Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .clip(RoundedCornerShape(
                                    topStart = 16.dp, 
                                    topEnd = 16.dp, 
                                    bottomStart = if (isAssistant) 4.dp else 16.dp, 
                                    bottomEnd = if (isAssistant) 16.dp else 4.dp
                                ))
                                .background(if (isAssistant) Color.White.copy(alpha = 0.15f) else PremiumPurple)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = msg.content,
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                if (isTyping) {
                    Text(
                        "Ravana is thinking...", 
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp, 
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        // Refactored Input Field for Perfect Alignment
        GlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 32) {
            Row(
                modifier = Modifier.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Custom Input Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (userText.isEmpty()) {
                        Text("Ask anything...", color = Color.White.copy(alpha = 0.3f), fontSize = 14.sp)
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = userText,
                        onValueChange = { userText = it },
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                        modifier = Modifier.fillMaxWidth(),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White)
                    )
                }

                LiquidRavanaButton(
                    modifier = Modifier.width(130.dp),
                    onClick = {
                        if (userText.isNotBlank()) {
                            viewModel.sendRavanaMessage(selectedCategory, userText)
                            userText = ""
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun FoodLensScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val selectedBitmap by viewModel.selectedImageBitmap.collectAsState()
    val nutritionState by viewModel.nutritionState.collectAsState()
    val isOfflineMode by viewModel.isOfflineMode.collectAsState()
    val selectedVlmModel by viewModel.selectedVlmModel.collectAsState()
    val downloadedVlmModels by viewModel.downloadedVlmModels.collectAsState()
    val pendingCameraLaunch by viewModel.pendingCameraLaunch.collectAsState()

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

    // Barcode Launcher
    val scanLauncher = rememberLauncherForActivityResult(
        contract = com.journeyapps.barcodescanner.ScanContract()
    ) { result ->
        if (result.contents != null) {
            viewModel.fetchBarcodeNutrition(result.contents)
        }
    }

    // Auto-launch Camera if triggered from Dashboard
    LaunchedEffect(pendingCameraLaunch) {
        if (pendingCameraLaunch) {
            cameraLauncher.launch()
            viewModel.setPendingCameraLaunch(false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FoodLens Scanner",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = PremiumTeal
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f)),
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
                    color = Color.White.copy(alpha = 0.4f),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedButton(
                onClick = { cameraLauncher.launch() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Text("Camera", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Text("Gallery", fontSize = 12.sp)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedButton(
                    onClick = { scanLauncher.launch(com.journeyapps.barcodescanner.ScanOptions()) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Text("Barcode", fontSize = 12.sp)
                }
                Text(
                    text = "for packed food",
                    fontSize = 8.sp,
                    color = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.padding(bottom = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Online", fontSize = 12.sp, color = if (!isOfflineMode) PremiumTeal else Color.Gray)
            Switch(
                checked = isOfflineMode,
                onCheckedChange = { viewModel.toggleOfflineMode(it) },
                enabled = true,
                modifier = Modifier.padding(horizontal = 12.dp).scale(0.8f),
                colors = SwitchDefaults.colors(checkedTrackColor = PremiumPurple)
            )
            Text(text = "Offline", fontSize = 12.sp, color = if (isOfflineMode) PremiumPurple else Color.Gray)
        }
        
        val offlineStatusLabel = if (downloadedVlmModels.contains(selectedVlmModel)) {
            "Offline Mode Active • ${selectedVlmModel.shortName} (LiteRT-LM)"
        } else {
            "Offline Mode • Download ${selectedVlmModel.shortName} in Profile"
        }
        Text(
            text = if (isOfflineMode) offlineStatusLabel else "Online Mode Active • Gemini Vision",
            fontSize = 9.sp,
            color = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (selectedBitmap != null && nutritionState !is NutritionState.Loading) {
            Button(
                onClick = { viewModel.calculateNutrition() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PremiumPurple),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text("Analyze Snapshot", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (nutritionState !is NutritionState.Idle) {
            GlassBox(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    when (nutritionState) {
                        is NutritionState.Loading -> {
                            CircularProgressIndicator(color = PremiumTeal, modifier = Modifier.align(Alignment.Center))
                        }
                        is NutritionState.Success -> {
                            NutritionResultComponent(result = (nutritionState as NutritionState.Success).result, viewModel = viewModel)
                        }
                        is NutritionState.Error -> {
                            Text(text = (nutritionState as NutritionState.Error).message, color = Color.Red)
                        }
                        else -> {}
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
fun NutritionResultComponent(result: String, viewModel: MainViewModel) {
    var portionMultiplier by remember { mutableIntStateOf(1) }
    val parsed = remember(result) { NutritionParser.parse(result, applyMultiplier = false) }
    val foodName = parsed.foodName

    fun formatMacro(value: Float, multiplier: Int): String {
        val scaled = value * multiplier
        return if (scaled == 0f) "0g" else "${if (scaled % 1 == 0f) scaled.toInt().toString() else "%.1f".format(scaled)}g"
    }

    val displayCals = (parsed.calories * portionMultiplier).toInt()
    val dProt = formatMacro(parsed.protein, portionMultiplier)
    val dCarbs = formatMacro(parsed.carbs, portionMultiplier)
    val dFat = formatMacro(parsed.fats, portionMultiplier)
    val dFiber = formatMacro(parsed.fiber, portionMultiplier)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(foodName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White)
            if (result.contains("(Knowledge Overdrive")) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PremiumPurple.copy(alpha = 0.2f))
                        .border(1.dp, PremiumTeal.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .shadow(elevation = 8.dp, shape = RoundedCornerShape(8.dp), ambientColor = PremiumTeal, spotColor = PremiumTeal)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = PremiumTeal, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("OVERDRIVE", fontSize = 9.sp, fontWeight = FontWeight.Black, color = PremiumTeal, letterSpacing = 1.sp)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("CALORIES", fontSize = 10.sp, color = Color.White.copy(alpha = 0.6f))
                Text("$displayCals kcal", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color.White.copy(alpha = 0.1f), CircleShape).padding(horizontal = 12.dp, vertical = 4.dp)) {
                IconButton(onClick = { if (portionMultiplier > 1) portionMultiplier-- }, modifier = Modifier.size(32.dp)) { Text("-", color = Color.White) }
                Text("x$portionMultiplier", color = Color.White, fontWeight = FontWeight.Bold)
                IconButton(onClick = { portionMultiplier++ }, modifier = Modifier.size(32.dp)) { Text("+", color = Color.White) }
            }
        }
        
        // 4 Macro Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactMacroCard("Protein", dProt, "🥩", Color(0xFFEF5350), Modifier.weight(1f))
            CompactMacroCard("Carbs", dCarbs, "🍞", Color(0xFF66BB6A), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CompactMacroCard("Fats", dFat, "🥑", Color(0xFFFFA726), Modifier.weight(1f))
            CompactMacroCard("Fiber", dFiber, "🥗", Color(0xFFAB47BC), Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Compact Nutrition Table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
        ) {
            NutritionTableRow("Nutrient", "Amount", isHeader = true)
            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            NutritionTableRow("Calories", "$displayCals kcal")
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NutritionTableRow("Protein", dProt)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NutritionTableRow("Carbohydrates", dCarbs)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NutritionTableRow("Fats", dFat)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            NutritionTableRow("Fiber", dFiber)
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = { 
                viewModel.saveMultipliedResult(result, portionMultiplier)
            }, 
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PremiumTeal),
            shape = RoundedCornerShape(25.dp)
        ) {
            Text("SAVE TO HISTORY", fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun NutritionTableRow(label: String, value: String, isHeader: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isHeader) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (isHeader) 11.sp else 13.sp,
            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Medium,
            color = if (isHeader) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.9f)
        )
        Text(
            text = value,
            fontSize = if (isHeader) 11.sp else 13.sp,
            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.SemiBold,
            color = if (isHeader) Color.White.copy(alpha = 0.7f) else PremiumTeal
        )
    }
}

@Composable
fun CompactMacroCard(label: String, value: String, emoji: String, color: Color, modifier: Modifier) {
    Box(modifier = modifier.background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)).padding(12.dp)) {
        Column {
            Text(emoji, fontSize = 20.sp)
            Text(value, fontWeight = FontWeight.Bold, color = Color.White)
            Text(label, fontSize = 10.sp, color = color)
        }
    }
}

@Composable
fun MacroSmallCard(label: String, value: String, emoji: String, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f))) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(emoji); Text(label, color = Color.Gray, fontSize = 10.sp); Text(value, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
fun DailyMacroDashboard(date: String, items: List<HistoryItem>) {
    // Simplified stub as full logic moved to Dashboard/Activity
}

@Composable
fun MacroProgressBar(label: String, amount: Float, target: Float, unit: String, color: Color) {
    val progress = (amount / target).coerceIn(0f, 1f)
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, modifier = Modifier.weight(0.3f), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 11.sp)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(0.4f).height(6.dp).clip(CircleShape), color = color)
        Text(text = "${amount.toInt()} $unit", modifier = Modifier.weight(0.3f), textAlign = TextAlign.End, color = Color.White, fontSize = 11.sp)
    }
}
