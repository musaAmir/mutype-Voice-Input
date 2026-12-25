# mutype 2.0: design

Approved in conversation on 2026-12-24. The goal is a complete, modern version of the app:
new design, more providers, a few new features, and a welcome guide that makes a new user
understand how to use it.

## What must not break

The main way in is the microphone the phone already has, in a keyboard or in an app. Android
asks for a voice app, mutype opens, listens, and hands the text back, and the caller inserts it.
This works in 1.1. Every step of the work is checked against it.

- The overlay keeps its class name, `ui.VoiceRecognitionActivityModern`, so that a phone where
  mutype is already chosen with "Always" keeps that choice.
- `applicationId`, saved settings, model ids and encrypted keys from 1.1 and from the draft stay valid.
- From the draft: audio is only in memory, Cancel sends nothing, the microphone is off when the
  overlay is gone, each key goes only to its own provider, keys are left out of backups.

## Approaches considered

1. **Keep the core from the draft, replace all screens with Compose (chosen).** The recording,
   session and key code is new and tested. The screens are what is old.
2. Restyle the XML layouts. Less work, but the overlay's states and motion stay hard to build.
3. Rewrite everything. Throws away tested fixes for no gain.

For getting text into other apps, a floating button that types through an accessibility service and
a separate voice keyboard were both considered. The user's own flow needs neither, so neither is built.
Version 2.1 changed that: see the end.

## Screens

- **Welcome**, first start only, and again from Settings. Five steps with a progress indicator, each
  with one action and a way to go on without it:
  1. What mutype does, with an animated picture of the flow.
  2. Choose a provider and paste a key. A link to where keys are made, and a check that the key works.
  3. Allow the microphone.
  4. Make mutype the voice app: which button to press in a keyboard or app, and to pick mutype and "Always".
  5. Try it: a text field and a microphone that opens the real overlay. Success ends the guide.
- **Home**: large microphone, chosen provider and languages (tap to change), recent texts, and a card
  that says what is missing if there is no key or no microphone permission.
- **Overlay**: a panel at the bottom. Starts listening at once. Sound waves that follow the voice, time,
  language chip, Cancel and Done. Then "Transcribing", then it closes. Errors say what to do, with
  "Try again" (same recording) or "Open settings".
- **History**: search, copy, share, delete one, delete all. Can be turned off.
- **Settings**: provider and model, languages, vocabulary, appearance, floating button, history, guide, about.

Appearance: system, light, dark, or black. Colors from the phone on Android 12 and later, with a palette
of our own otherwise or when turned off. English only. The app is called mutype everywhere.

## Providers

| Provider | Model id | Languages sent | Vocabulary |
|---|---|---|---|
| OpenAI | `gpt-transcribe` | `languages[]` | `keywords[]` |
| Groq | `whisper-large-v3-turbo`, `whisper-large-v3` | `language`, if exactly one | `prompt` |
| Google Cloud Speech | `latest_long` | one, required | phrase hints |
| Google Gemini | `gemini-transcribe-1` | `language_codes` | `custom_vocabulary` |
| ElevenLabs | `scribe_v3` | `language_code` + `secondary_language_codes` | `keyterms` |
| Mistral | `voxtral-mini-transcribe-3` | `language` for one, `languages` for two to five | `context_bias` |
| Deepgram | `nova-3`, `language=multi` | `language_hint` | `keyterm` |
| AssemblyAI | `universal-3-6-pro`, direct endpoint | `language_codes` | `keyterms_prompt` |
| Own server | typed by the user, OpenAI's format | `language`, if exactly one | `prompt` |

- Gemini and Google Cloud Speech are separate providers with separate keys.
- OpenAI's three models that shut down on February 26, 2027 are replaced by GPT-Transcribe when settings are read.
- An own server must use https, except on a private network address. Its key is optional.

## New features

- **Vocabulary**: words and names, one per line, sent only to providers that take them.
- **Quick language change**: a chip in the overlay and on Home. In the overlay it applies to the recording in progress.
- **History**: text, time and provider. Never audio. Kept on the phone, out of backups, at most 500 entries.

## Not in this version

Offline recognition, AI that rewrites the text, typing through an accessibility service, a keyboard of our own.

## Technical choices

- AGP 9.5, Gradle 9.9, Kotlin 2.5, Compose with Material 3, minSdk 24. Hilt goes away: it did not support
  the current Kotlin, and `AppContainer` connects the few parts there are.
- One plain request builder and answer parser per provider on OkHttp and Gson. Retrofit, Lottie, view binding
  and LiveData go away.
- History is a JSON file in the no-backup folder. A database would be a dependency for one short list.
- The classic overlay (`VoiceRecognitionActivity`) is removed, so mutype is listed once as a voice app.
- Build output and editor history that were committed by mistake are untracked, in a commit of their own.

## How it is checked

Unit tests for every provider's request and answer against a local server, settings migration, history,
vocabulary and sessions. On an emulator: first start, the guide, another app asking for speech and getting text back,
cancel, rotation, no network, denied microphone, floating button, light, dark, black, large text.
Not possible without the user: real API keys, a real voice, and updating a signed 1.1 installation.

Checked on 2026-12-24 on an Android 13 emulator with a stand-in provider and a made-up voice. Other Android
versions, real providers and a real phone remain.

## Version 2.1: a button at the keyboard

The user's microphone didn't open mutype after all, and copying and pasting was too much work. They asked for a
button that is there only while the keyboard is open, and for the text to be put in by itself.

- It replaces the floating button, and the permission to show over other apps goes away.
- An accessibility service shows it while a keyboard window is on screen, except for password fields. It can be dragged.
- Android 13 and later: the text goes in through the service's own input connection. Older: it is pasted, which leaves it
  on the clipboard. If the field is gone, the text is copied and a message says so.
- A keyboard of our own was turned down: the user would lose the one they have.
- New icon: the Greek letter mu holding a microphone.

## Version 2.2: a voice keyboard, for everyone

Google Play Protect refused to install 2.1 on the user's phone. It blocks downloaded apps that ask for the accessibility
permission, by Google's own guidance, so others can expect the same.

- The version for everyone has a voice keyboard instead: an Android input method with a microphone and no keys. This changes
  the decision in 2.1. The user keeps their keyboard, because this one gives the place back after each dictation.
- It listens as soon as someone switches to it, writes the text at the cursor, and switches back. Cancel and Back switch back
  without writing. Password fields are never listened to.
- If the text can't be written, because the field changed or a web page let go of it, it is copied. The end of the text is
  read back to know that. Android 13 and later show what was copied; before that, mutype shows a message.
- Web pages sometimes let go of the field when Android's list of keyboards closes, with any keyboard. The panel then opens
  itself again, once, and asks for a tap in the field. Seen in about half of the tries in Chrome 109.
- The button from 2.1 is only built with `-PkeyboardButton`. Its permission isn't in the ordinary app at all.

Checked on an Android 13 emulator with Gboard, a made-up voice and a stand-in provider. Not checked: Android 15 and later,
Android 8 and earlier, other keyboards, a real phone, a real voice, and whether Play Protect accepts the app.

## Version 2.3: darker

The user didn't like the colors and asked for a darker look, and still saw the old icon after updating.

- Dark is the choice from the start, in gray without a tint and with one color for what can be tapped and for the voice.
  That color is mint. Orange and the colors of the wallpaper can be chosen instead. What someone has
  already chosen is kept.
- Large areas are dark gray instead of filled with color.
- The launcher icon has a new resource name, in case the phone kept its picture of the old one. It hadn't: see 2.4.

## Version 2.4: a new icon, and a new name for the home screen

The new resource name in 2.3 didn't help: the user's phone still showed the icon from the very first version, a white
microphone on black. The cause was outside the app. An icon pack made in Samsung's Theme Park had a copy of the old icon,
and showed it everywhere, even for an APK file that wasn't installed.

- The icon is a mix of the two earlier ones: the sound bars from 2.0 on a dark tile, with the first bar longer, as in the
  Greek letter mu, and one bar in orange. The user chose it among four.
- The home screen opens `.Mutype`, another name for `MainActivity`. It was added before the cause was known, and isn't
  needed for the icon. It stays, because changing it back could make shortcuts on the home screen disappear.
- The names of the voice input screen and the voice keyboard are the same, so what was chosen with "Always" still holds.
