# Security Policy

## Security Architecture

- **Offline-First Design:** Core habits, streaks, Revive Coins, notes, exceptions, local tasks, Stats, Wrapped, and daily history logs stay exclusively on-device in a local Room database with no developer backend servers.
- **Optional BYO Gemini Key Storage:** Any optional Gemini API key entered by the user is stored locally using Android's secure storage and is excluded from manual backup exports by default.
- **Biometric & Recents Protection:** Supports on-device `BiometricPrompt` / device credential App Lock with configurable timeout and optional `FLAG_SECURE` to hide previews in the app switcher.
- **No Trackers or Ads:** Zero third-party analytics or advertising SDKs.

## Reporting a Vulnerability

If you discover a security vulnerability, **please do not open a public GitHub issue** with exploit details. Instead:

1. Use **GitHub Security Advisories** (**Security → Advisories → Report a vulnerability** on `nobrocoding/HabitGrid`), or
2. Contact the maintainer directly via GitHub (`@nobrocoding`).

Please include:
- A clear description of the issue and steps to reproduce it
- The affected HabitGrid version and Android version/device

We aim to acknowledge reports within **72 hours** and release a fix as soon as possible.
