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
import androidx.compose.material.icons.filled.Person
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
import android.util.Base64
import android.graphics.BitmapFactory
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import com.example.foodlens.MainViewModel
import com.example.foodlens.PremiumPurple
import com.example.foodlens.PremiumTeal
import com.example.foodlens.GlassBox

@Composable
fun ProfileScreen(viewModel: MainViewModel) {
    val userName by viewModel.userName.collectAsState()
    val avatarBase64 by viewModel.userAvatarBase64.collectAsState()
    var editMode by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf(userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("MY PROFILE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PremiumPurple, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 8.dp))
        Text("Settings & Intelligence", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.padding(bottom = 32.dp))

        // --- 1. Identity Glass Card ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(80.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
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

        // --- 4. Intelligence & Sync ---
        GlassBox(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Intelligence", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(16.dp))
                ToggleRow("Ravana Voice Assistant", true)
                val syncStatus by viewModel.syncStatus.collectAsState()
                Button(
                    onClick = { viewModel.syncCommunityKnowledge() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PremiumPurple),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Sync with Global Lab", fontWeight = FontWeight.Bold)
                }
                
                if (syncStatus.isNotBlank()) {
                    Text(
                        text = syncStatus,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (syncStatus.lowercase().contains("fail")) Color.Red.copy(alpha = 0.8f) else PremiumTeal,
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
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
