# Sounds and their sources

Scribblands ships no recordings and no samples. Every sound, and the music, is original: it is
synthesised from sine tones, glides and filtered noise by this project's own code
([`SoundSynth.kt`](app/src/main/java/com/genoma/territoryconqueror/audio/SoundSynth.kt)) the first
time the app starts, and kept as WAV files in the app's cache. Nothing is licensed from anyone else.

| Sound | When you hear it | Source |
|---|---|---|
| `POP` | You capture land: deeper and louder for bigger captures. Also when you tap your character on the home screen | Original, `SoundSynth.kt` |
| `CAPTURE` | The chime under the pop. Louder and brighter for bigger captures | Original, `SoundSynth.kt` |
| `TRAIL_START` | You leave your land | Original, `SoundSynth.kt` |
| `TRAIL_COMPLETE` | Your line makes it home; also a draw, and the effects volume slider | Original, `SoundSynth.kt` |
| `TRAIL_BROKEN` | You run into your own line | Original, `SoundSynth.kt` |
| `SPLAT` | Someone is taken out and bursts into paint. Deeper when it is you | Original, `SoundSynth.kt` |
| `ELIMINATION` | The falling tone under the splat | Original, `SoundSynth.kt` |
| `COUNTDOWN`, `GO` | 3, 2, 1, GO | Original, `SoundSynth.kt` |
| `DANGER` | A heartbeat while a rival is close to your line. Louder and higher the closer they are | Original, `SoundSynth.kt` |
| `TICK` | Each of the last 10 seconds. The last three are higher | Original, `SoundSynth.kt` |
| `VICTORY`, `DEFEAT` | The result; `VICTORY` also when you unlock something | Original, `SoundSynth.kt` |
| `COIN` | A coin lands in your wallet | Original, `SoundSynth.kt` |
| `CLICK` | Buttons | Original, `SoundSynth.kt` |
| Music | A calm 16-second loop | Original, `SoundSynth.kt` (`generateMusicLoop`) |

When you add a sound, add it here. If one ever comes from outside, note its author, where it was
found and its licence, and keep the licence text in `app/src/main/assets/licenses`.
