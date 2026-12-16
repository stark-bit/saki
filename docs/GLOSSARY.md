# Glossary

The names used for Saki's features, keys and screens. UI text, the README, code comments and
commit messages use these terms. When a name changes, change it here first, then in
`app/src/main/res/values/strings.xml`.

The app was called Chato up to version 1.10. Don't use the old name.

- **UI label**: what the user sees, from `strings.xml`. "a11y" marks the label TalkBack reads out for an icon key.
- **Code**: the class, view ID or constant.
- **Avoid**: names that have been used before and shouldn't come back.

## Backends and models

| Term | Meaning | UI label | Code | Stored as | Avoid |
|---|---|---|---|---|---|
| **Backend** | Where speech is turned into text: one of the three below. | "Transcription backend" | `Backends`, `Transcriber` | `backend_type` + `local_engine` | engine, mode |
| **Parakeet** | NVIDIA Parakeet TDT 0.6B v2, int8 ONNX, runs on the phone. The recommended backend. | "Parakeet (recommended)" | `Backends.PARAKEET`, `ParakeetRecognizer` | `backend_type=local`, `local_engine=parakeet` | experimental |
| **Whisper small** | OpenAI Whisper small, int8 ONNX, runs on the phone. | "Whisper small" | `Backends.WHISPER`, `WhisperModel` | `backend_type=local`, `local_engine=whisper` | Whisper+ (the upstream app) |
| **Server** | Any OpenAI-compatible `/v1/audio/transcriptions` server, including self-hosted ones. | "OpenAI-compatible server" | `Backends.REMOTE`, `ServerTranscriber` | `backend_type=openai`, `openai_endpoint`, `openai_api_key`, `openai_model` | cloud, remote, OpenAI API |
| **On the phone** | Parakeet or Whisper small, as opposed to the server. | "On this phone" | `BACKEND_LOCAL` | `backend_type=local` | local (in UI text), on device, offline |
| **Model download** | The in-app download of Parakeet or Whisper small, checked against SHA-256 and resumable. | "Download Parakeet?" | `ModelInstaller`, `ModelDownloader` | | install (except for the zip option) |

Short model names inside sentences, e.g. "Loading Parakeet…": `model_parakeet` ("Parakeet") and
`model_whisper` ("Whisper small").

## Keyboard

The keyboard (`KeyboardService`) has a **top row** and a **bottom row**.

| Term | Meaning | UI label | Code | Stored as | Avoid |
|---|---|---|---|---|---|
| **Top row** | Punctuation, status text, pause other audio key, cloud key, settings. Can be collapsed. | a11y "Show or hide top row" (collapse key) | `layout_toolbar`, `btnToolbarToggle` | `imeToolbarExpanded` | toolbar (in UI text) |
| **Status text** | Messages shown in the keyboard (target, "Loading Parakeet…", errors) without changing its height. | | `tv_status_inline`, `tv_status` | | |
| **Pause other audio key** | When on, other apps' audio (music, videos) pauses while recording so the mic doesn't pick it up; most apps resume afterwards. Lit while on. Left of the cloud key. | a11y "Pause other audio" | `btnPauseAudio`, `OtherAudioPauser` | `imePauseOtherAudio` | mute key |
| **Cloud key** | Switches between the server and the backend on the phone. Lit while the server is in use. | a11y "Switch backend" | `btnBackend` | `backend_type` | backend toggle, remote toggle |
| **Mic** | Hold to record (hold mode), or tap to start and stop (auto mode). | a11y "Record" | `btnRecord` | | record button |
| **Send target key** | Cycles the send target: cursor → endpoint 1 → endpoint 2. Lit, with a 1/2 badge, while an endpoint is selected. | a11y "Send target" | `btnSendTarget`, `tvSendTargetBadge` | `imeSendTarget` (0 = cursor) | send button, POST button |
| **Auto key** | Turns auto mode on and off. Shows `A`. | a11y "Auto mode" | `btnModeAuto` | `imeModeAuto` | |
| **Switch keyboard key** | Returns to your other keyboard. | a11y "Switch keyboard" | `btnKeyboard` | | exit |
| **Cursor drag** | Drag on the space key to move the cursor: sideways by characters, up and down by lines. A tap still types a space. | a11y "Space" | `btnSpace`, `CursorDrag` | | trackpad, swipe space |
| **Bullet key** | Starts a `- ` line. | a11y "New bullet point" | `btnBullet` | | |
| **Delete key** | A tap deletes the word before the cursor, or a single space, dot, comma or other symbol. Hold to keep deleting, faster the longer you hold: at top speed each repeat deletes 2 words, then 3 after another half second. | a11y "Delete" | `btnDel`, `TextEdits.deleteLength`, `DeleteRepeat` | | backspace |

## Recording and sending

| Term | Meaning | UI label | Code | Stored as | Avoid |
|---|---|---|---|---|---|
| **Hold mode** | Records while the mic is held; sends audio in 30 s chunks. The default. | | `modeAuto == false` | | normal mode, push-to-talk |
| **Auto mode** | Tap to start, tap again to stop; pauses don't end it. Sends audio in 8 s chunks. Keeps the screen on while recording. | "Auto mode" | `modeAuto` | `imeModeAuto` | automatic mode |
| **Chunk** | A piece of a recording that is transcribed on its own, while you keep talking. | | `Recorder.setChunkMs` | | segment |
| **Send target** | Where dictated text goes: the cursor, or an endpoint. | "Typing at cursor", "Sending to *name*" | `sendTarget`, `SendSession` | `imeSendTarget` | |
| **Endpoint** | A URL that dictated text is POSTed to. There are two: endpoint 1 and endpoint 2. | "Endpoint 1", "Send to endpoint" (Settings section) | `EndpointSender` | `endpoint1_*`, `endpoint2_*` | webhook, server (that's the backend) |
| **Body template** | The POST body, with `{{text}}`, `{{text_raw}}`, `{{timestamp}}` and `{{name}}` placeholders. | "Body template" | `EndpointSender` | `endpointN_body` | payload |
| **Quick record** | Records up to 30 s without the keyboard, then sends the text to an endpoint: the widget's own, or the one chosen in Settings for the assistant gesture. Started and stopped by the quick record widget or the digital assistant gesture. A notification shows while it runs. | "Quick record" | `QuickRecordService`, `QuickRecordActivity` | `quickRecordEndpoint` (1 or 2) | voice memo, background recording |
| **Quick record widget** | A home screen widget with one mic button that starts and stops quick record for one endpoint, chosen when it's placed. Shows the endpoint's number and name; lit while recording for it. Place one per endpoint. | "Quick record" | `QuickRecordWidgetProvider`, `QuickRecordWidgetConfigActivity` | `quickRecordWidget_<id>` | |
| **Voice input send** | An app calling system voice input asks Saki to POST the text to an endpoint as well: the one chosen in Settings for quick record. The results say where it went, or why it failed. The send button in the FUTO Keyboard (Saki) fork uses it. | "Sent to *name*" | `EndpointRequest` (`SEND_TO_ENDPOINT` extra) | `quickRecordEndpoint` | |
| **Digital assistant** | Saki chosen as Android's default digital assistant app, so the assistant gesture (e.g. holding the power button) starts and stops quick record. | "Use as digital assistant" | `QuickRecordActivity` (`ACTION_ASSIST`) | | assistant mode |
| **Dictionary** | A list of entries, each replacing a spoken word or phrase with what should be written, e.g. "dash" with "-". Applied to every transcription before it is typed or sent. Ignores case and matches whole words; the longer entry wins. | "Dictionary" | `backend.Dictionary`, `prefs.DictionaryEntry` | `dictionary` (JSON) | replacements, autocorrect |
| **Settings backup** | A JSON file with every setting and the dictionary, including the server API key and endpoint headers. Leaves out models, widget endpoints and the star prompt. | "Export settings", "Import settings" | `Prefs.exportSettings`, `Prefs.importSettings` | | config file, profile |

"Server" always means the transcription backend. "Endpoint" always means a send target URL.
The server's address is the **Server URL**, never "endpoint URL", even though its pref key is
`openai_endpoint`.

## Screens

| Term | Meaning | UI label | Code | Avoid |
|---|---|---|---|---|
| **Test screen** | Pick a backend, record, see the text and the time taken. Opens from the launcher and from Settings. | "Test transcription" (Settings row) | `TestScreenActivity`, `activity_main.xml` | main screen |
| **Setup screen** | Opens when a model on the phone is needed but missing. Offers the model download or the server. | "Set up Saki" | `SetupActivity`, `activity_download.xml` | download screen |
| **Settings** | Backend, server, endpoints, quick record, voice input silence, Bluetooth, and the rows that open the dictionary screen and the backup screen. | "Settings" | `SettingsActivity` | preferences |
| **Dictionary screen** | Add, edit and delete dictionary entries, as spoken/written pairs. Saves as you type. Opens from Settings. | "Dictionary" | `DictionaryActivity`, `activity_dictionary.xml` | word list |
| **Backup screen** | Exports the settings and dictionary to a settings backup, or imports one, replacing them. Opens from Settings. | "Back up settings" | `BackupActivity`, `activity_backup.xml` | sync |
| **Device check screen** | Debug builds only: a text field that `make device-check` types into. | "Device check field" | `DeviceCheckActivity` (in `src/debug`) | test app |
| **Device check emulator** | A headless Android emulator on this machine that `make device-check` can drive instead of the phone. Started by `make emulator`, stopped by `make emulator-stop`. | | `saki-check` (virtual device), `emulator-5554` | virtual phone, AVD |
| **System voice input** | Saki as Android's speech recognizer for other apps. When an app's mic button opens it, a dialog starts listening straight away and returns the text to the app when you pause or tap the mic. How long a pause ends it is set by *Minimum silence for voice input* in Settings, stored as `silenceDurationMs`. | | `VoiceInputService`, `VoiceInputActivity` | |

## Names Android stores

Android remembers the keyboard, system voice input, the launcher icon, the digital assistant and placed widgets by
class name. Those names are aliases or empty classes in `dev.starkbit.saki`, so code can move without turning them
off. `make release` records them in `config/released-components.txt`, and `make check` fails if one disappears.

## Code names that don't match the terms

Kept to avoid churn, and so stored settings keep working:

- `backend_type=openai` and the `openai_*` keys mean the server, whatever software runs it.
- `activity_main.xml` is the test screen; `activity_download.xml` is the setup screen.
