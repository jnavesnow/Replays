import Foundation
import Combine

enum FeedTab: String, CaseIterable {
    case trending, recent, curatedHighlights
}

struct ClipComment: Identifiable, Codable {
    let id: String
    let clipId: String
    let authorId: String
    let authorName: String
    let text: String
    let createdAtMillis: Int64
}

struct ClipItem: Identifiable, Codable {
    let id: String
    let creatorId: String
    let creatorName: String
    let title: String
    let videoId: String
    let durationSeconds: Int
    var categoryId: String = "20"
    var tags: [String] = []
    var likeCount: Int = 0
    var commentCount: Int = 0
    var flagCount: Int = 0
    var postedAtMillis: Int64 = 0
    var isCurated: Bool = false
    var hidden: Bool = false

    var thumbnailUrl: String { "https://i.ytimg.com/vi/\(videoId)/hqdefault.jpg" }
    var watchUrl: String { "https://www.youtube.com/watch?v=\(videoId)" }
}

enum AppAuthProvider: String, Codable {
    case firebase, apple, local
}

struct AppIdentity: Codable {
    let uid: String
    var displayName: String?
    var provider: AppAuthProvider = .firebase
    var isAnonymous: Bool = true
}

struct YouTubeChannelLink: Codable {
    let channelId: String
    var channelTitle: String?
    var linkedAtMillis: Int64 = 0
    var scope: String = "https://www.googleapis.com/auth/youtube.upload"
}

struct UserIdentity: Codable {
    let appIdentity: AppIdentity
    var youtubeLink: YouTubeChannelLink?

    var canUploadToYouTube: Bool { youtubeLink != nil }
}

struct ValidationResult {
    let valid: Bool
    let reasons: [String]
}

struct ModerationDecision {
    let hidden: Bool
    let flagCount: Int
}

struct ModerationSnapshot {
    var acceptedTermsVersion: Int?
    var blockedCreatorIds: Set<String> = []
    var flagCounts: [String: Int] = [:]
    var hiddenClipIds: Set<String> = []
}

protocol ClipFeedRepository {
    func refresh() async -> Result<Void, Error>
    func submit(_ draft: ClipDraft) async -> ClipItem
    func like(clipId: String, delta: Int) async
    func addComment(clipId: String, authorId: String, authorName: String, text: String) async -> ClipComment
    func flag(clipId: String, reporterId: String) async -> ModerationDecision
    func observe(tab: FeedTab) -> AnyPublisher<[ClipItem], Never>
}

struct ClipDraft {
    let creatorId: String
    let creatorName: String
    let title: String
    let videoId: String
    let durationSeconds: Int
    var categoryId: String = "20"
    var tags: [String] = ["#trueSkateReplaysReplay"]
}

protocol YouTubeMetadataValidator {
    func validate(categoryId: String, durationSeconds: Int, tags: [String]) -> ValidationResult
}

protocol ModerationManager {
    var currentTermsVersion: Int { get }
    var snapshot: AnyPublisher<ModerationSnapshot, Never> { get }
    func hasAcceptedTerms() -> Bool
    func acceptTerms()
    func blockCreator(_ creatorId: String)
    func unblockCreator(_ creatorId: String)
    func flagClip(_ clipId: String, reporterId: String) -> ModerationDecision
    func isVisible(_ clip: ClipItem) -> Bool
}

struct FeedUiState {
    var tab: FeedTab = .trending
    var clips: [ClipItem] = []
    var blockedCreators: Set<String> = []
    var termsAccepted: Bool = false
    var isRefreshing: Bool = false
    var message: String?
}

protocol FeedStateHolder {
    var state: AnyPublisher<FeedUiState, Never> { get }
    func selectTab(_ tab: FeedTab)
    func refresh() async
}

protocol AppIdentityProvider {
    func observeIdentity() -> AnyPublisher<UserIdentity, Never>
    func ensureSignedIn() async -> UserIdentity
    func signInWithApple(identityToken: String, nonce: String) async -> UserIdentity
    func signOut() async -> UserIdentity
}

protocol YouTubeLinkProvider {
    func observeLink() -> AnyPublisher<YouTubeChannelLink?, Never>
    func currentAccessToken() async -> String?
    func revoke() async
}

enum YouTubePrivacy: String {
    case unlisted, `public`
}

struct ClipPublishRequest {
    let filePath: String
    let title: String
    let durationSeconds: Int
    var privacy: YouTubePrivacy = .unlisted
    var categoryId: String = "20"
    var tags: [String] = ["#trueSkateReplaysReplay"]
}

enum PublishOutcome {
    case success(videoId: String, url: String)
    case failure(String)
}

protocol ClipPublishingService {
    func publish(_ request: ClipPublishRequest) async -> PublishOutcome
}

protocol ReplayKitCapturePort {
    func requestCapture() async -> Result<URL, Error>
    func startRecording() async -> Result<Void, Error>
    func stopRecording() async -> Result<URL, Error>
    func trim(source: URL, startMs: Int64, endMs: Int64) async -> Result<URL, Error>
}

protocol WebViewPlaybackPort {
    func load(videoId: String)
    func pause()
    func setScreenOffHandler(_ handler: @escaping () -> Void)
}
