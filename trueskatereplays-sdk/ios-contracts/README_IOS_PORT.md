# True Skate Replays iOS port blueprint

The Kotlin core in `trueskatereplays-sdk/src/main/java/com/analogy/trueskatereplays/sdk/core/` contains no Android or Firebase SDK imports. It depends only on Kotlin stdlib and `kotlinx.coroutines` (`StateFlow` / `Flow`), so the same business rules can be reused from Swift with the contracts in `True Skate ReplaysCoreContracts.swift`.

## Shared contracts (no platform APIs)

| Kotlin core | Swift contract | Notes |
| --- | --- | --- |
| `ClipItem`, `ClipComment` | `ClipItem`, `ClipComment` | Same fields, `thumbnailUrl` and `watchUrl` derived from `videoId` |
| `UserIdentity`, `AppIdentity`, `YouTubeChannelLink` | same names | App identity is deliberately separate from optional channel linking |
| `ClipFeedRepository` | `ClipFeedRepository` | Firestore + offline curated seed; `Flow` becomes `AnyPublisher` |
| `YouTubeMetadataValidator` | `YouTubeMetadataValidator` | `categoryId == "20"`, `durationSeconds <= 180`, `#True Skate ReplaysReplay` |
| `ModerationManager` | `ModerationManager` | EULA/UGC gate, 1-tap block, 3-flag auto-hide |
| `FeedStateHolder` | `FeedStateHolder` | `StateFlow<FeedUiState>` becomes `AnyPublisher<FeedUiState, Never>` |
| `AppIdentityProvider`, `YouTubeLinkProvider`, `ClipPublishingService`, `TimeProvider` | same names | Ports implemented by each platform |

## Platform adapters

| Android adapter (active) | iOS implementation | Mapping |
| --- | --- | --- |
| `AndroidClipRecorder` (MediaProjection + MediaRecorder, 720p, 30/60 FPS, mp4, 60s, trim preview) | `ReplayKitCapturePort` | `RPScreenRecorder.shared()` with `startRecording(includeMicrophoneAudio:)` and `stopRecording`; export `RPPreviewViewController` or convert the sample buffer to `.mp4` with `AVAssetWriter`; trim with `AVMutableComposition` |
| `AndroidYouTubeUploader` (OAuth `youtube.upload`, `videos.insert`, `categoryId=20`, Unlisted/Public) | `ClipPublishingService` | Obtain bearer token with `ASAuthorizationAppleIDProvider` for app identity and a Google OAuth token for the channel link, then multipart `POST` to `https://www.googleapis.com/upload/youtube/v3/videos` with identical metadata |
| `CompliantYouTubePlayer` (IFrame API `WebView`, branding and controls intact, pauses on `ON_PAUSE` / screen off) | `WebViewPlaybackPort` | `WKWebView` loading the same official IFrame player HTML; pause with `evaluateJavaScript("window.trueSkateReplaysPause()")` on `sceneWillResignActive` / `.UIScreen.didEnterBackgroundNotification` |
| `FirebaseIdentityProvider` | `AppIdentityProvider` | Sign in with Apple identity token/nonce into Firebase Auth (`OAuthProvider.apple`) |
| `GoogleYouTubeLinkManager` | `YouTubeLinkProvider` | Store only channel metadata; request the token on demand and revoke on 1 tap |

## Port steps

1. Create an iOS target that compiles the shared Kotlin core (Kotlin Multiplatform) or transliterate the small pure-Kotlin files against the Swift contracts.
2. Implement the five protocols above with the iOS frameworks listed in the mapping table.
3. Reuse the existing `firestore.rules`: Firestore security rules are platform-independent.
4. Keep YouTube IFrame branding, controls and `youtube.com` terms links visible; do not implement custom or background video playback.
