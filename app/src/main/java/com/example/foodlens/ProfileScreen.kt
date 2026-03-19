package com.example.foodlens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ProfileScreen(viewModel: MainViewModel) {
    val userName by viewModel.userName.collectAsState()
    val weight by viewModel.weightKg.collectAsState()
    val height by viewModel.heightCm.collectAsState()

    var editMode by remember { mutableStateOf(false) }
    var inputName by remember { mutableStateOf(userName) }
    var inputWeight by remember { mutableStateOf(weight.toString()) }
    var inputHeight by remember { mutableStateOf(height.toString()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Settings & Profile", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 24.dp, top = 24.dp))
        
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                    Icon(Icons.Default.Person, contentDescription = "Profile", modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Biological Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                
                if (editMode) {
                    OutlinedTextField(value = inputName, onValueChange = { inputName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    OutlinedTextField(value = inputWeight, onValueChange = { inputWeight = it }, label = { Text("Weight (kg)") }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    OutlinedTextField(value = inputHeight, onValueChange = { inputHeight = it }, label = { Text("Height (cm)") }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editMode = false }) { Text("Cancel") }
                        Button(onClick = {
                            viewModel.saveUserName(inputName)
                            viewModel.saveProfileMetrics(inputWeight.toFloatOrNull() ?: 70f, inputHeight.toFloatOrNull() ?: 170f)
                            editMode = false
                        }) { Text("Save") }
                    }
                } else {
                    Text("Name: $userName", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                    Text("Weight: ${weight} kg", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                    Text("Height: ${height} cm", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 16.dp))
                    val bmi = if (height > 0) weight / ((height / 100) * (height / 100)) else 0f
                    Text("Current BMI: %.1f".format(bmi), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 16.dp))
                    
                    Button(onClick = { 
                        inputName = userName
                        inputWeight = weight.toString()
                        inputHeight = height.toString()
                        editMode = true 
                    }) { Text("Edit Profile") }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("About Application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                Text("FoodLens AI Edition", style = MaterialTheme.typography.bodyMedium)
                Text("Version 1.0.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
