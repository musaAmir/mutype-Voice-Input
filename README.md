<img src="images/icon.png" width="96" alt="The mutype icon: a voice in four bars, shaped like the Greek letter mu">

# mutype

Talk instead of typing on Android. Tap the microphone in your keyboard or app, speak, and the text lands where you were writing. You choose who turns the speech into text, with your own API key.

<p>
  <img src="images/guide.png" width="24%" alt="The welcome guide: Talk instead of typing">
  <img src="images/keyboard.png" width="24%" alt="The voice keyboard listening below a text field, in the place of the ordinary keyboard">
  <img src="images/overlay.png" width="24%" alt="The panel that listens, with sound waves, language, Cancel and Done">
  <img src="images/home.png" width="24%" alt="The home screen with a large Dictate button and recent texts">
</p>

## What it does

- **Opens from the microphone you already have.** mutype is a voice input app for Android, so keyboards and apps that ask Android for one open it, and it gives the text back to them.
- **Nine ways to turn speech into text.** Groq, OpenAI, Google Gemini, ElevenLabs, Mistral, Deepgram, AssemblyAI, Google Cloud Speech, or your own server.
- **Several languages.** Choose the ones you speak, or change language in the middle of a recording.
- **Vocabulary.** Names and words that are often misspelled are sent along as a hint.
- **History.** Search, copy and share earlier texts. Only text, only on the phone, and you can turn it off.
- **A voice keyboard.** For keyboards that don't open other voice apps. Switch to it and speak. It writes the text where the cursor is, and your own keyboard comes back.
- **Dark from the start.** Light, black, or the same as the phone if you prefer. In mint, orange, or the phone's own colors on Android 12 and later.

## Get started

1. Open the [latest version](https://github.com/musaAmir/mutype-Voice-Input/releases/latest) on your phone and download the file that ends in `.apk`.
2. Open the file. Android may ask you to allow your browser or file manager to install apps.

It needs Android 7.0 or later. You can also [build it yourself](#build-it).

A guide takes you through the rest the first time you open mutype:

1. Choose a provider and paste a key. The app checks that it works.
2. Allow the microphone.
3. Make mutype your voice app: pick mutype in Android's list, then **Always**.
4. Try it.

Then tap the microphone in your keyboard, speak, and tap **Done**. Tapping outside the panel also means done. **Cancel** or Back throws the recording away without sending it.

**Does your keyboard open mutype?** The keyboard has to let another app listen. Some do, such as SwiftKey. Others, such as Gboard, use their own voice typing. Use the voice keyboard with those.

### The voice keyboard

Turn it on under **Voice keyboard** on the home screen. Then, in any app:

1. Tap a text field, so that your keyboard opens.
2. Tap the small keyboard icon at the bottom of the screen, and choose mutype. It listens at once.
3. Tap **Done**. The text is written, and your own keyboard comes back.

If the icon is missing, many keyboards let you hold down the space bar or the globe key instead.

Android warns that a keyboard may collect all the text you type. It says so about every keyboard. This one has no keys, so there is no typing to collect. It doesn't listen in password fields.

Web pages sometimes let go of the text field when you switch keyboard. mutype then asks you to tap the field again. If you don't, the text is copied so that you can paste it.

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
- The voice keyboard is off until you turn it on. It looks at the character on each side of the cursor to get the spaces right, and at the last few before it to check that the text arrived. They are never saved or sent.

## Updating

From 2.0, the voice keyboard replaces the floating button, and mutype no longer needs to be allowed over other apps.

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

### The button at the keyboard

An extra that isn't in the app unless you ask for it. A mutype button shows up when the keyboard does, and writes the text where the cursor is, with no keyboard to switch:

```bash
./gradlew installDebug -PkeyboardButton
```

It needs Android's accessibility permission, the only way for an app to notice another app's keyboard and write in its fields. Google Play Protect [blocks apps with that permission](https://developers.google.com/android/play-protect/warning-dev-guidance?hl=en) when they are installed from a downloaded file, so don't share this version as a download. If Android says **Restricted setting** when you turn it on: open the app info for mutype, tap the three dots, and choose **Allow restricted settings**.

### Where things are

The app is written in Kotlin with Jetpack Compose. Everything is under `app/src/main/java/com/voiceinput/assistant/`:

| Folder | What it holds |
|---|---|
| `ui/` | The screens. `VoiceRecognitionActivityModern` is the panel that Android opens. |
| `data/network/` | One request and answer format per provider, in `SpeechApi.kt` |
| `data/audio/` | The microphone and the WAV format |
| `data/repository/` | Settings, encrypted keys, and one dictation from start to text |
| `data/history/` | The saved texts |
| `services/` | The voice keyboard, and the button at the keyboard |

To add a provider, add it to `Provider` and `AIModel` in `data/model/VoiceInputConfig.kt`, describe its request in `SpeechApi.kt`, and add a test in `SpeechApiTest.kt`.

## Contributing

Bug reports and ideas are welcome in [Issues](../../issues). For a code change, make a branch, run the tests, and open a pull request.

Email: ml.amirmusa@gmail.com

## License

[MIT](LICENSE)
