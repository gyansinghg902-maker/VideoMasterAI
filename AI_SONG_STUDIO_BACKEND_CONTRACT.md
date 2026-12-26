# AI Song Studio — Backend Provider Contract & Security Review

**Important**: `payment-backend/server.js`, `firestore.rules`, `backend/`, `app/google-services.json`, and Razorpay plans were **intentionally left untouched** during Android implementation.

## Existing Backend Audit Findings
- **Video generation**: `payment-backend/server.js` uses **`bytedance/seedance-1-pro`** via Replicate — video only. It **cannot** generate songs or music.
- **Music library**: `GET /api/music/tracks` queries **Jamendo** royalty-free catalog search — **not** AI song generation.
- **Missing endpoint**: `/api/ai/song/*` is **not yet deployed**. Until implemented with real server-side provider credentials, the Android client honestly reports `Provider Not Configured`, disables fake success states, and charges **0 credits**.

## Required REST Endpoints (Firebase Bearer ID Token Required)

### 1. `GET /api/ai/song/config`
Returns provider status and server-controlled credit cost:
```json
{
  "configured": true,
  "providerName": "Google Lyria / Replicate MusicGen / ElevenLabs Music",
  "creditCost": 2,
  "maxDurationSec": 180,
  "supportedFormats": ["mp3", "wav"],
  "supportedLanguages": ["hi", "en", "bgc", "pa", "ur", "bho", "mr", "ta", "te", "gu", "bn", "raj"],
  "supportsCancel": true,
  "supportsVocals": true,
  "message": "Connected to server AI music provider."
}
```

### 2. `POST /api/ai/song/generate`
Headers: `Authorization: Bearer <firebase_id_token>`, `Idempotency-Key: <clientRequestId>`
Body:
```json
{
  "clientRequestId": "uuid",
  "title": "My Original Track",
  "mode": "text_to_song | lyrics_to_song | instrumental | ai_bg_music | custom_music",
  "prompt": "Upbeat original melody...",
  "lyrics": "",
  "language": "hi",
  "multilingual": false,
  "genre": "bollywood_original",
  "mood": "romantic",
  "vocalType": "male | female | duet | none",
  "bpm": 110,
  "durationSec": 60,
  "format": "mp3 | wav",
  "instruments": ["tabla", "piano"],
  "originalitySafeguard": true
}
```
Server behavior:
1. Validate Firebase ID token & check idempotency key in Firestore (`ai_song_jobs/{clientRequestId}`).
2. Atomically reserve credit cost (`AI_SONG_CREDIT_COST`) using a Firestore transaction (matching existing `reserveCredit` in `payment-backend/server.js`; owner `gyansinghg902@gmail.com` / UID `1EJ2bv2NlShQFagvjwqKQvKLLKp1` = 0 cost).
3. Forward request to configured server-only provider adapter (`process.env.AI_SONG_PROVIDER`).
4. On submission error, immediately release reservation (0 credits charged).

### 3. `GET /api/ai/song/status/:jobId`
Poll provider status. Only inside a Firestore transaction when transitioning to `succeeded` AND returning a valid `audioUrl` should the server finalize credit deduction (`charged: true`). On `failed` or `cancelled`, release pending reservation (`creditsCharged: 0`).

### 4. `POST /api/ai/song/cancel/:jobId`
Verify caller owns `:jobId`, request provider cancellation if supported, release pending credit reservation, and mark `cancelled`.

## Candidate Server-Only Providers & Environment Variables
Never put any provider key in Android code or `google-services.json`. Store on backend host (e.g., Render) only:
- `AI_SONG_PROVIDER` = `lyria` | `replicate_music` | `elevenlabs_music`
- `AI_SONG_CREDIT_COST` = integer (e.g., `2`)
- Provider credential (one of):
  - `GEMINI_API_KEY` (for Google Lyria music generation, where available/enabled)
  - `REPLICATE_API_TOKEN` + `REPLICATE_MUSIC_MODEL` (e.g., MusicGen / MiniMax Music)
  - `ELEVENLABS_API_KEY` (for ElevenLabs Music API, where licensed)

## Security Review Checklist
- Enforce `auth` middleware (Firebase Admin `verifyIdToken`) on all 4 endpoints.
- Enforce caller ownership (`job.uid === req.user.uid`) on `/status/:jobId` and `/cancel/:jobId`.
- Enforce idempotency on `clientRequestId` to prevent duplicate credit deductions or double charges.
- Validate `durationSec`, `bpm`, `prompt` length, and reject copyrighted song imitation / unauthorized voice-cloning prompts.
- Validate provider output URLs use HTTPS before returning them to the Android app.


## Upgraded Vocal, Duet & Hindi Song Generation Contract (Client Ready)

The Android AI Song Studio client now sends the following additional fields to `POST /api/ai/song/generate`:

```json
{
  "vocalType": "male | female | duet | none",
  "maleVocalStyle": "male_romantic | male_powerful_bollywood | male_deep_ghazal | male_punjabi_folk | male_haryanvi_desi | male_rap_hiphop | male_classical | male_devotional",
  "femaleVocalStyle": "female_melodic | female_soulful_bollywood | female_emotional | female_classical | female_energetic_pop | female_punjabi_folk | female_devotional | female_soft_lofi",
  "duetStructure": "alternating_verses | call_and_response | male_lead_female_harmony | female_lead_male_harmony | combined_chorus_heavy",
  "vocalDirection": "Human-readable male/female/duet & alternating verse/chorus direction",
  "arrangement": "full_bollywood_orchestra | acoustic_unplugged | modern_pop_electro | desi_dhol_dj | classical_semi_classical | cinematic_epic | lofi_chill | devotional_temple",
  "autoGenerateLyrics": true,
  "hindiPronunciationHint": true
}
```

### Additional Server Endpoint: `POST /api/ai/song/lyrics`
Requires `Authorization: Bearer <firebase_id_token>`. Generates original song lyrics in the requested language (`hi`, `en`, `bgc`, `pa`, etc.) with `[Verse 1 - Male Vocal]`, `[Verse 2 - Female Vocal]`, and `[Chorus - Male & Female Duet]` section markers when `vocalType === "duet"`.

Response:
```json
{ "lyrics": "[Verse 1 - Male Vocal]\n...", "providerName": "Server AI Lyrics" }
```

### Audit Gap Found in `payment-backend/aiSongRoutes.js` (Protected — Left Untouched)
- Line 45 currently sets `VOCAL_SUPPORTED_LANGUAGES = ["en", "zh"]`, so native Hindi (`hi`), Haryanvi (`bgc`), and Punjabi (`pa`) singing requires updating the live server adapter to a Hindi-capable singing vocal provider (and passing `vocalDirection`, `maleVocalStyle`, `femaleVocalStyle`, `duetStructure`, and `arrangement` into the provider request).
- `/api/ai/song/lyrics` is not yet mounted in `payment-backend/aiSongRoutes.js`. The Android client honestly reports unavailable when it receives HTTP `404`/`501`/`503` and charges `0` credits.
