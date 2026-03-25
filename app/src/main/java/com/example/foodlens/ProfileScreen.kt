package com.example.foodlens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.util.Base64

@Composable
fun ProfileScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    val historyList by viewModel.historyList.collectAsState()

    var editMode by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf(userName) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, it)
                ImageDecoder.decodeBitmap(source)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, it)
            }
            viewModel.saveUserAvatar(bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, true))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.Start).padding(top = 24.dp, bottom = 16.dp))
        
        // --- 1. Macro Reports Integration ---
        var totalCarbs = 0f
        var totalProtein = 0f
        var totalFats = 0f
        historyList.forEach { item ->
            val lines = item.nutritionText.split("\n")
            val totalLine = lines.find { it.lowercase().contains("**total**") || it.lowercase().contains("| total |") }
            if (totalLine != null) {
                val cells = totalLine.split("|").map { it.trim().removeSurrounding("**") }
                if (cells.size >= 7) {
                    totalProtein += Regex("\\d+").find(cells[4])?.value?.toFloatOrNull() ?: 0f
                    totalCarbs += Regex("\\d+").find(cells[5])?.value?.toFloatOrNull() ?: 0f
                    totalFats += Regex("\\d+").find(cells[6])?.value?.toFloatOrNull() ?: 0f
                }
            }
        }
        val totalMacros = totalCarbs + totalProtein + totalFats
        
        if (totalMacros > 0f) {
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Overall Macro Distribution", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                        val cA = (totalCarbs / totalMacros) * 360f
                        val pA = (totalProtein / totalMacros) * 360f
                        val fA = (totalFats / totalMacros) * 360f
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(Color(0xFF43A047), -90f, cA, true, size = androidx.compose.ui.geometry.Size(size.width, size.height))
                            drawArc(Color(0xFF1E88E5), -90f + cA, pA, true, size = androidx.compose.ui.geometry.Size(size.width, size.height))
                            drawArc(Color(0xFFFDD835), -90f + cA + pA, fA, true, size = androidx.compose.ui.geometry.Size(size.width, size.height))
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MacroLabel("Carbs", Color(0xFF43A047))
                        MacroLabel("Protein", Color(0xFF1E88E5))
                        MacroLabel("Fats", Color(0xFFFDD835))
                    }
                }
            }
        }

        // --- 2. User Profile Card ---
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SoftGreen.copy(alpha=0.05f))
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(70.dp).clip(CircleShape).background(Color.White).clickable { galleryLauncher.launch("image/*") }, contentAlignment = Alignment.Center) {
                    if (avatarBase64.isNotBlank()) {
                         val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                         val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                         if (bitmap != null) Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                         Icon(Icons.Default.Person, contentDescription = null, tint = SoftGreen)
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (editMode) {
                        OutlinedTextField(value = inputName, onValueChange = { inputName = it }, label = { Text("Name") }, singleLine = true)
                        Row {
                            TextButton(onClick = { editMode = false }) { Text("Cancel") }
                            TextButton(onClick = { viewModel.saveUserName(inputName.trim()); editMode = false }) { Text("Save") }
                        }
                    } else {
                        Text(userName.ifBlank { "Guest User" }, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Tap photo to change", fontSize = 11.sp, color = Color.Gray)
                        TextButton(onClick = { inputName = userName; editMode = true }, contentPadding = PaddingValues(0.dp)) { Text("Edit Name", fontSize = 12.sp) }
                    }
                }
            }
        }

        // --- 3. Health Goals Editor ---
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0F0F0))) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Health Goals", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(16.dp))
                GoalRow("Daily Calories", "2000 kcal")
                GoalRow("Water Intake", "8 Glasses")
                GoalRow("Step Target", "10,000 steps")
            }
        }

        // --- 4. Intelligence & Sync ---
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0F0F0))) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Intelligence", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(16.dp))
                ToggleRow("Ravana Voice Assistant", true)
                ToggleRow("Smart Meal Recognition", true)
                ToggleRow("Auto-Sync Wearables", false)
            }
        }

        // --- 5. About & Maintenance ---
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0F0F0))) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("About FoodLens", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                FeatureItem("🤖 Ravana AI", "Conversational coaching & health tips")
                FeatureItem("🔍 Food Scanner", "Precision side-dish macro analysis")
                FeatureItem("💧 Trackers", "Interactive Water & Step monitoring")
                FeatureItem("📸 Snap Gallery", "Visual history of your nutrition journey")
                FeatureItem("📊 Analytics", "Aggregate reports & macro distribution")
                FeatureItem("🎨 Premium UI", "Forest Green high-contrast design")
                
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color(0xFFF0F0F0))
                Spacer(modifier = Modifier.height(12.dp))
                
                TextButton(onClick = { viewModel.clearAllHistory() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
                    Text("Clear All History", fontWeight = FontWeight.Bold)
                }
                
                TextButton(onClick = { viewModel.resetProfile() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
                    Text("Reset Profile & Settings", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Text("Version 1.2.5 • Premium Edition", fontSize = 11.sp, color = Color.LightGray)
            }
        }
    }
}

@Composable
fun GoalRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Color.Gray)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PremiumTeal)
    }
}

@Composable
fun ToggleRow(label: String, initialValue: Boolean) {
    var checked by remember { mutableStateOf(initialValue) }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Color.DarkGray)
        Switch(checked = checked, onCheckedChange = { checked = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PremiumTeal))
    }
}

@Composable
fun MacroLabel(name: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(name, fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
fun FeatureItem(title: String, desc: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(desc, fontSize = 12.sp, color = Color.Gray)
    }
}
