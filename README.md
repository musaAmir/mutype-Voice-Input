<img src="images/icon.png" width="96" alt="The mutype icon: the Greek letter mu holding a microphone">

# mutype

Talk instead of typing on Android. Tap the microphone in your keyboard or app, speak, and the text lands where you were writing. You choose who turns the speech into text, with your own API key.

<p>
  <img src="images/guide.png" width="24%" alt="The welcome guide: Talk instead of typing">
  <img src="images/button.png" width="24%" alt="The mutype button just above an open keyboard">
  <img src="images/overlay.png" width="24%" alt="The panel that listens, with sound waves, language, Cancel and Done">
  <img src="images/home.png" width="24%" alt="The home screen with a large Dictate button and recent texts">
</p>

## What it does

- **Opens from the microphone you already have.** mutype is a voice input app for Android, so keyboards and apps that ask Android for one open it, and it gives the text back to them.
- **Nine ways to turn speech into text.** Groq, OpenAI, Google Gemini, ElevenLabs, Mistral, Deepgram, AssemblyAI, Google Cloud Speech, or your own server.
- **Several languages.** Choose the ones you speak, or change language in the middle of a recording.
- **Vocabulary.** Names and words that are often misspelled are sent along as a hint.
- **History.** Search, copy and share earlier texts. Only text, only on the phone, and you can turn it off.
- **A button at the keyboard.** For keyboards that don't open other voice apps. It shows up when the keyboard does, writes the text where the cursor is, and goes away with the keyboard.
- **Light, dark or black**, in the phone's own colors on Android 12 and later.

## Get started

There is no ready-made download yet, so [build the app](#build-it) first. It needs Android 7.0 or later.

A guide takes you through the rest the first time you open mutype:

1. Choose a provider and paste a key. The app checks that it works.
2. Allow the microphone.
3. Make mutype your voice app: pick mutype in Android's list, then **Always**.
4. Try it.

Then tap the microphone in your keyboard, speak, and tap **Done**. Tapping outside the panel also means done. **Cancel** or Back throws the recording away without sending it.

**Does your keyboard open mutype?** The keyboard has to let another app listen. Some do, such as SwiftKey. Others, such as Gboard, use their own voice typing. Turn on the button at the keyboard with those.

### The button at the keyboard

Turn it on under **Button at the keyboard** on the home screen. You can drag it, for example on top of the keyboard's own microphone.

It uses Android's accessibility permission, the only way for an app to notice another app's keyboard and write in its fields. Android warns that such an app can see and control the screen. mutype uses it to see that the keyboard is open, find the field you are in, and write there. The button doesn't show up for passwords.

If mutype is gray in the list, or Android says **Restricted setting**: open the app info for mutype, tap the three dots, and choose **Allow restricted settings**. Android 13 and later do this with apps that don't come from an app store. In Android 17, Advanced Protection turns off this permission for all apps that aren't accessibility tools, and the button can't be used.

## Providers

| Provider | Model | Languages at once | Longest recording | Get a key |
|---|---|---|---|---|
| Groq | Whisper Large v3 Turbo, Whisper Large v3 | One, or auto-detect | 10 min | [console.groq.com](https://console.groq.com/keys) |
| OpenAI | GPT-Transcribe | Several | 10 min | [platform.openai.com](https://platform.openai.com/api-keys) |
| Google Gemini | Gemini Transcribe 1 | Several | 6 min | [aistudio.google.com](https://aistudio.google.com/apikey) |
| ElevenLabs | Scribe v3 | Several | 10 min | [elevenlabs.io](https://elevenlabs.io/app/settings/api-keys) |
| Mistral | Voxtral Mini Transcribe 3 | Up to five | 10 min | [console.mistral.ai](https://console.mistral.ai/api-keys) |
| Deepgram | Nova-3 | Several | 10 min | [console.deepgram.com](https://console.deepgram.com/) |
| AssemblyAI | Universal-3.6 Pro | Several | 10 min | [assemblyai.com](https://www.assemblyai.com/dashboard/api-keys) |
| Google Cloud Speech | Speech-to-Text | One | 55 s | [console.cloud.google.com](https://console.cloud.google.com/apis/credentials) |
| Your own server | Any that speaks OpenAI's format | One, or auto-detect | 10 min | Only if your server needs one |

You pay the provider directly, by its own prices. ElevenLabs charges extra when vocabulary is sent.

Your own server needs an `https` address, unless it is on your own network, such as `http://192.168.1.5:8000`.

## Privacy

- mutype has no server, no account and no tracking.
- The microphone is on only while the panel says Listening.
- A recording is kept in memory, sent to the provider you chose, and then forgotten. It is never saved as a file. The provider's own terms say what happens to it there.
- A silent recording isn't sent, so the model can't invent words.
- API keys are encrypted with a key that stays on the phone. Each one is sent only to its own provider.
- Keys and history are left out of backups.
- The button at the keyboard is off until you turn it on. What it sees on the screen is never saved or sent.

## Updating

From 2.0, the button at the keyboard replaces the floating button. Turn it on once, and mutype no longer needs to be allowed over other apps.

From 1.1, your key, model, language and theme are kept if you install over the old app. Android only allows that if both are signed with the same key. Otherwise you have to uninstall the old one first, and its settings are lost. Android may ask once more which app to use for voice input: pick mutype and **Always**. OpenAI's older models [stop working on February 26, 2027](https://developers.openai.com/api/docs/deprecations), so they are replaced by GPT-Transcribe.

## Build it

You need JDK 17 and the Android SDK.

```bash
git clone https://github.com/musaAmir/mutype-Voice-Input.git
cd mutype-Voice-Input
./gradlew installDebug
```

`installDebug` puts the app on a phone that is connected with USB debugging. Add `-PtrialApp` to install it beside the one you have, as "mutype trial".

```bash
./gradlew testDebugUnitTest
```

The tests need no phone and no API keys. They check what is sent to every provider, recording, cancelling, retrying, settings, history and key storage.

### Where things are

The app is written in Kotlin with Jetpack Compose. Everything is under `app/src/main/java/com/voiceinput/assistant/`:

| Folder | What it holds |
|---|---|
| `ui/` | The screens. `VoiceRecognitionActivityModern` is the panel that Android opens. |
| `data/network/` | One request and answer format per provider, in `SpeechApi.kt` |
| `data/audio/` | The microphone and the WAV format |
| `data/repository/` | Settings, encrypted keys, and one dictation from start to text |
| `data/history/` | The saved texts |
| `services/` | The button at the keyboard |

To add a provider, add it to `Provider` and `AIModel` in `data/model/VoiceInputConfig.kt`, describe its request in `SpeechApi.kt`, and add a test in `SpeechApiTest.kt`.

## Contributing

Bug reports and ideas are welcome in [Issues](../../issues). For a code change, make a branch, run the tests, and open a pull request.

Email: ml.amirmusa@gmail.com

## License

[MIT](LICENSE)
