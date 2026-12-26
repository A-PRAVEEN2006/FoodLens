package com.example.foodlens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import com.example.foodlens.MainViewModel
import com.example.foodlens.PremiumPurple
import com.example.foodlens.PremiumTeal
import com.example.foodlens.GlassBox

@Composable
fun ProfileScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    val selectedVlmModel by viewModel.selectedVlmModel.collectAsState()
    val downloadedVlmModels by viewModel.downloadedVlmModels.collectAsState()
    val vlmDownloadState by viewModel.vlmDownloadState.collectAsState()
    val storedHfToken by viewModel.hfToken.collectAsState()
    var editMode by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf(userName) }
    var hfTokenInput by remember(storedHfToken) { mutableStateOf(storedHfToken) }
    var showTokenField by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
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
            viewModel.saveUserAvatar(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("MY PROFILE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
        Text("Profile Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.padding(bottom = 32.dp))

        // --- 1. Identity Glass Card ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable { avatarPickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBase64.isNotBlank()) {
                        val bytes = Base64.decode(avatarBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) Image(bitmap = bitmap.asImageBitmap(), "Profile", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Icon(Icons.Default.Person, null, modifier = Modifier.size(40.dp), tint = Color.White.copy(alpha = 0.4f))
                    }
                }
                
                Spacer(modifier = Modifier.width(20.dp))
                
                if (editMode) {
                    Column {
                        OutlinedTextField(
                            value = inputName,
                            onValueChange = { inputName = it },
                            label = { Text("Your Name", color = Color.White.copy(alpha = 0.5f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = PremiumPurple,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row {
                            TextButton(onClick = { viewModel.saveUserName(inputName); editMode = false }) { Text("Save", color = PremiumTeal) }
                            TextButton(onClick = { editMode = false }) { Text("Cancel", color = Color.White.copy(alpha = 0.5f)) }
                        }
                    }
                } else {
                    Column {
                        Text(userName.ifBlank { "Guest User" }, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                        Text("Tap photo to change", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        TextButton(onClick = { inputName = userName; editMode = true }, contentPadding = PaddingValues(0.dp)) { Text("Edit Name", fontSize = 12.sp, color = PremiumPurple) }
                    }
                }
            }
        }

        // --- 3. Health Goals Editor ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Health Goals", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                GoalRow("Daily Calories", "2000 kcal")
            }
        }

        // --- 4. Offline AI Models (On-Device VLM) ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Offline AI Models (VLM)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Choose a downloadable Hugging Face model for offline food analysis & Ravana Chat.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                OfflineVlmModel.entries.forEach { model ->
                    val isSelected = selectedVlmModel == model
                    val isDownloaded = downloadedVlmModels.contains(model)
                    val dlState = vlmDownloadState
                    val isDownloading = dlState is VlmDownloadState.Downloading && dlState.model == model
                    val errorMsg = (dlState as? VlmDownloadState.Error)?.takeIf { it.model == model }?.message

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) PremiumPurple.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
                            .clickable { viewModel.selectVlmModel(model) }
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { viewModel.selectVlmModel(model) },
                                colors = RadioButtonDefaults.colors(selectedColor = PremiumTeal, unselectedColor = Color.White.copy(alpha = 0.4f))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(model.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                    if (isDownloaded) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Downloaded", tint = PremiumTeal, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(model.subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f))
                            }
                        }

                        if (isDownloading) {
                            val downloading = dlState as VlmDownloadState.Downloading
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { downloading.progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = PremiumTeal,
                                trackColor = Color.White.copy(alpha = 0.12f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${formatGb(downloading.downloadedBytes)} / ${formatGb(downloading.totalBytes)} (${(downloading.progress * 100).toInt()}%)",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                                TextButton(onClick = { viewModel.cancelVlmDownload() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                    Text("Cancel", fontSize = 12.sp, color = Color.Red.copy(alpha = 0.85f))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isDownloaded) {
                                    Text("Ready offline", fontSize = 11.sp, color = PremiumTeal, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                    IconButton(onClick = { viewModel.deleteVlmModel(model) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete model", tint = Color.Red.copy(alpha = 0.75f))
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            viewModel.selectVlmModel(model)
                                            if (model.requiresHfToken && storedHfToken.isBlank()) {
                                                showTokenField = true
                                            }
                                            viewModel.downloadVlmModel(model, hfTokenInput.ifBlank { null })
                                        }
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = PremiumTeal, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Download", color = PremiumTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg,
                                fontSize = 11.sp,
                                color = Color(0xFFFF8A80),
                                modifier = Modifier.padding(top = 4.dp, start = 8.dp, end = 8.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                TextButton(
                    onClick = { showTokenField = !showTokenField },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        if (showTokenField) "Hide Hugging Face Token" else "Set Hugging Face Token (required for Gemma 3n)",
                        fontSize = 12.sp,
                        color = PremiumPurple
                    )
                }

                if (showTokenField) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = hfTokenInput,
                        onValueChange = { hfTokenInput = it },
                        label = { Text("hf_... Access Token", color = Color.White.copy(alpha = 0.5f)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = PremiumPurple,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { viewModel.saveHfToken(hfTokenInput) }) {
                            Text("Save Token", color = PremiumTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }


        // --- 5. About & Maintenance ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("About FoodLens", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                FeatureItem("🤖 Ravana AI", "Conversational coaching & 4-thread memory")
                FeatureItem("🔍 Food Scanner", "Precision side-dish macro analysis")
                FeatureItem("📸 Snap Gallery", "Visual history of your nutrition journey")
                FeatureItem("📊 Analytics", "Aggregate reports & macro distribution")
                FeatureItem("🎨 Glassmorphism", "Premium translucent UI design")
                
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(12.dp))
                
                TextButton(onClick = { viewModel.clearAllHistory() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth()) {
                    Text("Clear All History", fontWeight = FontWeight.Bold)
                }
                
                TextButton(onClick = { viewModel.resetProfile() }, colors = ButtonDefaults.textButtonColors(contentColor = Color.Red.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth()) {
                    Text("Reset Profile & Settings", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Text("Version 2.0.0 • Ravana Glass Edition", fontSize = 11.sp, color = Color.White.copy(alpha = 0.3f))
            }
        }
    }
}

@Composable
fun GoalRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Color.White.copy(alpha = 0.6f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PremiumTeal)
    }
}

@Composable
fun ToggleRow(label: String, initialValue: Boolean) {
    var checked by remember { mutableStateOf(initialValue) }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = Color.White.copy(alpha = 0.8f))
        Switch(checked = checked, onCheckedChange = { checked = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PremiumPurple))
    }
}

@Composable
fun FeatureItem(title: String, desc: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
        Text(desc, fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
    }
}

private fun formatGb(bytes: Long): String {
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    return String.format(java.util.Locale.US, "%.2f GB", gb)
}
