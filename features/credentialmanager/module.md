# Module credentialmanager

Feature module for the Android Credential Manager provider (passkeys only, Android 14 and later). It holds the matching
of a request to the selected account's local passkeys, the provider service `PassboltCredentialProviderService`, the
begin phase decisions in `PasskeyBeginPhaseResolver`, the sheet entries built by `PasskeyEntriesBuilder` and the
`CredentialManagerActivity` their pending intents open. The WebAuthn core lives in `core/webauthn`.

`CallerVerifier` decides after the tap whether a caller may act for a relying party id: a privileged browser always
may, a native app only on a `MATCHED` Digital Asset Links verdict from `services/assetlinks`. The begin phase never
calls it.
