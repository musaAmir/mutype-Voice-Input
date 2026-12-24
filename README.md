# 🎤 Voice Input Assistant - Android

A modern, AI-powered voice input replacement for Android that works system-wide across all apps. Transform your voice into text using powerful AI models with a beautiful, intuitive interface.

![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white)

## ✨ Features

### 🎯 **System-Wide Voice Input**
- Replace your typing on keyboard with AI-powered voice input, increase productivity and typing speed!
- Works as the phone's voice input in apps and keyboards that ask Android for one
- Floating button on top of any app: speak, then paste the text where you want it

### 🤖 **Multiple AI Models**
- **OpenAI GPT-Transcribe**: Follows speech that mixes several languages, such as Swedish and English
- **Google Cloud Speech**: Fast and efficient processing  
- **Groq Whisper Large V3**: Super fast and efficient models.
### 🎨 **Modern UI/UX**
- Material Design 3 components
- Animated voice visualizer with 4 synchronized bars
- Real-time recording indicators
- Smooth transitions and micro-interactions
- Rounded overlay with clean, minimal design

### 🔧 **Smart Features**¬º
- **Tap-to-stop**: Touch anywhere on the animation to stop recording
- **Auto-start recording**: Configurable automatic recording when overlay opens
- **Processing feedback**: Clear visual indicators during transcription
- **Error handling**: If the connection fails, tap to send the same recording again
- **No made-up text**: A silent recording is not sent, so the model can't invent words
- **Theme support**: Multiple UI themes

### 🔒 **Privacy**
- API keys are encrypted with a key that stays on the phone, and left out of backups
- Each key is only sent to its own provider
- Recordings stay in memory and are never saved as files. Cancel throws them away unsent

## 📱 Screenshots
Main screen:
![Voice Input Assistant Screenshot 1](images/rm1.jpg)
Voice input overlay:
![Voice Input Assistant Screenshot 2](images/rm2.jpg)

## 🚀 Quick Start

### Prerequisites
- Android 7.0 (API level 24) or higher
- Microphone permission
- System overlay permission, for the floating button
- Internet connection for AI processing

### Installation

1. **Download the APK** from the [Releases](../../releases) page (currently not available, requires building yourself)
2. **Enable "Install from unknown sources"** in your device settings
3. **Install the APK** and grant required permissions
4. **Configure your AI model** in the app settings
5. **Turn on the floating button** on the main screen to use it in every app

### Setup Guide

1. **Choose your AI provider** (OpenAI, Google or Groq)
2. **Add your API key** in the settings
3. **Test the voice input** using the in-app test feature
4. **Choose the languages you speak**, or leave it on auto-detect

## 🛠️ Configuration

### Current Supported AI Models

| Provider | Model | Languages | Speed | Accuracy |
|----------|-------|-----------|-------|----------|
| OpenAI | GPT-Transcribe | 99+ | ⭐⭐⭐ | ⭐⭐⭐⭐⭐ |
| Google | Cloud Speech | 100+ | ⭐⭐⭐⭐ | ⭐⭐⭐⭐ |
| Groq| Whisper Large v3 | 85+ | ⭐⭐⭐⭐⭐  | ⭐⭐⭐⭐ |

OpenAI turns off Whisper v1, GPT-4o Transcribe and GPT-4o Mini Transcribe on
[February 26, 2027](https://developers.openai.com/api/docs/deprecations). Choose GPT-Transcribe instead.

### API Key Setup

#### OpenAI
1. Get your API key from [OpenAI Platform](https://platform.openai.com/api-keys)
2. Add it in Settings > AI Configuration > OpenAI API Key

#### Google Cloud Speech
1. Turn on the Speech-to-Text API in Google Cloud, then make an API key under APIs & Services > Credentials
2. Add it in Settings > AI Configuration > Google API Key

#### Groq
1. Get your API key from [Groq Console](https://console.groq.com/keys)
2. Add it in Settings > AI Configuration > Groq API Key


## 🏗️ Architecture

### Tech Stack
- **Language**: Kotlin
- **UI Framework**: Android Views with Material Design 3
- **Architecture**: MVVM with ViewModels and LiveData
- **Dependency Injection**: Hilt
- **Networking**: Retrofit + OkHttp
- **Audio Processing**: Android AudioRecord
- **Animations**: Custom Canvas drawing + ValueAnimator

### Key Components
- **VoiceRecognitionActivityModern**: Main overlay interface
- **AudioVisualizerView**: Custom animated voice bars
- **VoiceInputRepository**: AI model integration
- **ConfigurationManager**: Settings and preferences
- **FloatingVoiceService**: System overlay service

## 🎨 UI Components

### Voice Visualizer
- 4 synchronized animated bars
- Real-time amplitude visualization
- Smooth transitions and organic movement
- Tap-to-stop functionality


## 🔧 Development

### Building from Source

```bash
# Clone the repository
git clone https://github.com/yourusername/voice-input-assistant.git
cd voice-input-assistant

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease
```

### Tests

```bash
./gradlew testDebugUnitTest
```

They cover recording, cancelling, retrying, silence, settings and key storage, and need no phone.

### Requirements
- Android Studio Arctic Fox or newer
- JDK 11 or 17
- Android SDK 34
- Gradle 8.0+

### Project Structure
```
app/
├── src/main/
│   ├── java/com/voiceinput/assistant/
│   │   ├── ui/                 # Activities and custom views
│   │   ├── data/               # Repositories and data sources
│   │   ├── viewmodels/         # ViewModels
│   │   └── services/           # Background services
│   └── res/
│       ├── layout/             # XML layouts
│       ├── drawable/           # Vector drawables and shapes
│       └── values/             # Themes, colors, strings
```

## 🤝 Contributing

We welcome contributions! Please see our [Contributing Guidelines](CONTRIBUTING.md) for details.

### Development Setup
1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 📞 Support

- 🐛 **Bug Reports**: [Issues](../../issues)
- 💡 **Feature Requests**: [Issues](../../issues)
- 📧 **Email**: ml.amirmusa@gmail.com
- 💬 **Discussions**: [GitHub Discussions](../../discussions)

## 🔮 Roadmap

- [ ] Offline voice recognition support
- [ ] Voice commands and shortcuts
- [ ] Multi-language switching
- [ ] Voice training and personalization
- [ ] Integration with more AI providers

---

<div align="center">

**⭐ Star this repository if you find it helpful!**

</div>
