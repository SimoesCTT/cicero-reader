# Cicero — the orator reads your books aloud

![Cicero](docs/cover.png)

Marcus Tullius Cicero was Rome's greatest orator. This Cicero reads your
books to you: import an EPUB, PDF or text file on your Android phone, press
play, and listen chapter by chapter. Your books never leave your phone.
No account, no cloud, no subscription trap to start.

**Download:** [Cicero 1.3.0 APK](https://github.com/SimoesCTT/cicero-reader/releases/latest)
**Page:** https://simoesctt.github.io/cicero-reader/

## Rust inside

Cicero is Rust. The Android app carries a **Rust core through JNI/NDK**
(`core/`, built with cargo-ndk for arm64, armv7 and x86_64): chapter
splitting, narration chunking, minutes estimate and Pro unlock verification
run in Rust on your phone. Kotlin is only the shell for import, voices and
play/pause. The desktop companion is a std-only Rust CLI. No Python.

## What it does

- Import **EPUB, PDF or plain text** books from your phone
- Chapter list with narration minutes, open any chapter
- **Play / pause / resume / stop**, previous and next chapter
- Automatic next chapter, position remembered between sessions
- **Voices**: 53 real Cicero narrator voices synthesised on your phone -
  every voice in the picker genuinely sounds different. The phone's system
  voice is never used.
- **Speed** control from 0.5x to 1.5x
- Fully on-device narration; after a one-time 132 MB voice-pack download
  on first use, it works offline, in a plane, in a tunnel

## Voices

**Default narrator: The Orator** - a deep, epic male preset in the spirit of
the great screen orators of the classical epic era, slowed and lowered for
gravitas. An original preset, not a clone of any actor.

53 voices in the picker plus The Orator: 20 American English, 8 British
English, 5 Japanese, 8 Mandarin Chinese, 2 Spanish, 1 French, 4 Hindi,
2 Italian and 3 Brazilian Portuguese. Each is a distinct speaker in the
Cicero voice model running on-device (ONNX int8). Heart (grade A) and Bella
(A-) are the finest female voices; Emma leads the British voices. Hear
samples of the main voices at https://simoesctt.github.io/cicero-model/

Narration text support is English and Chinese; the other voices speak with
their own timbre and accent.

## Free and Pro

- **Free:** 20 minutes of narration every day.
- **Cicero Pro — US$9/month:** unlimited narration, whole-book chapter
  batch, and **audio export** (chapter audio files for your audiobook shelf).

**Subscribe to Cicero Pro (US$9/month):** [Stripe checkout](https://buy.stripe.com/14AdR21Ujf8t7ZL1rlbbG0z) or [Payhip](https://payhip.com/b/EV8B5). Your monthly unlock code is emailed after payment.

## Desktop companion (Rust)

```bash
cargo install --path .
cicero plan book.txt        # chapters and narration minutes
cicero narrate book.txt 3   # read chapter 3 via system speech engine
cicero unlock CCyyyymm-XXXX-XXXX-XXXX
cicero status
```

The Android app is the primary product; the Rust CLI prepares books and
shares the same Pro unlock.

## Honest limits

- First use downloads the 132 MB Cicero voice pack (checksum-verified);
  after that, narration is fully offline.
- PDF import extracts embedded text; scanned-image PDFs have no text to read.
  EPUB and text files work best.
- Audio export writes WAV chapter files (long chapters as part files).

## Licence

Cicero wrapper: Source-Available Licence 1.0 (see LICENSE). Individual use
is open; Linux distributions may not package or redistribute without prior
written permission. Third-party notices are in ATTRIBUTION.md.

Built by Americo Simoes (OLYSSIPO). Support: amexsimoes@gmail.com
