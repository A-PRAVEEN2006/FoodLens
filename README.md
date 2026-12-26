# FoodLens

FoodLens is a high-performance Android application designed for automated nutritional tracking and dietary analysis. Powered by advanced machine learning models, the application enables users to instantly identify food items and retrieve comprehensive nutritional data including macros and micro-nutrients.

## Features

- **Automated Food Recognition**: Utilizes TensorFlow Lite and MediaPipe Vision for high-accuracy food identification.
- **Nutritional Decryption**: Provides detailed caloric and metabolic breakdown for a wide variety of food items.
- **Barcode Integration**: Integrated ZXing engine for scanning packaged food items.
- **Secure Data Management**: Employs Android Security Crypto for protecting user health data.
- **Offline Capabilities**: Optimized on-device processing for immediate recognition feedback.
- **Dynamic Dashboard**: Built with Jetpack Compose for a seamless and responsive health tracking experience.

## Technical Specification

- **Development Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Machine Learning**: TensorFlow Lite & MediaPipe Vision
- **API Communication**: Retrofit2 & OkHttp3
- **Image Loading**: Coil
- **Security**: Android Security Crypto library
- **Persistence & Tasks**: Android WorkManager
- **Minimum SDK**: Android 7.0 (API 24)
- **Target SDK**: Android 14 (API 34)

## Getting Started

### Prerequisites

- Android Studio or newer.
- JDK 21.
- A Google Gemini API Key (`GEMINI_API_KEY`) for advanced nutritional analysis.


### Build Instructions

1. Clone the repository.
2. Create a `local.properties` file in the root directory.
3. Add your Gemini API key:
   ```properties
   GEMINI_API_KEY="your_api_key_here"
   ```

4. Build the project:
   ```bash
   ./gradlew assembleDebug
   ```

---
© 2026 PRIME X Health Technology Division. All rights reserved.
