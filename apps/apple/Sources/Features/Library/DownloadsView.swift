import SwiftUI

struct DownloadsView: View {
    @EnvironmentObject private var appState: VesselAppState
    let palette: VesselPalette
    let i18n: VesselI18n

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                HStack {
                    VesselPageHeader(
                        title: i18n.t("downloads.title", fallback: "Downloads"),
                        palette: palette
                    )
                    VesselIconCircleButton(systemImage: "arrow.clockwise", palette: palette) {
                        Task { await appState.refreshDownloads() }
                    }
                }

                if appState.downloads.isEmpty {
                    VesselEmptyStateView(
                        icon: "arrow.down.circle",
                        title: i18n.t("downloads.emptyTitle", fallback: "No Offline Downloads"),
                        subtitle: i18n.t("downloads.emptySubtitle", fallback: "Downloaded movies, episodes, and HLS streams will appear here for offline playback."),
                        palette: palette
                    )
                    .padding(.top, 40)
                } else {
                    LazyVStack(spacing: 12) {
                        ForEach(appState.downloads) { item in
                            HStack(spacing: 14) {
                                VStack(alignment: .leading, spacing: 6) {
                                    HStack {
                                        Text(item.title)
                                            .font(.subheadline.weight(.bold))
                                            .foregroundStyle(palette.textPrimary)
                                            .lineLimit(1)
                                        Spacer()
                                        VesselBadge(text: item.status.uppercased(), color: statusColor(item.status))
                                    }
                                    if let sub = item.subtitle {
                                        Text(sub)
                                            .font(.caption)
                                            .foregroundStyle(palette.textMuted)
                                            .lineLimit(1)
                                    }
                                    ProgressView(value: item.progress)
                                        .tint(item.status == "failed" ? palette.danger : palette.accent)
                                }

                                HStack(spacing: 8) {
                                    if item.status == "completed", let localPath = item.localPath {
                                        VesselIconCircleButton(systemImage: "play.fill", palette: palette, active: true) {
                                            let url = URL(fileURLWithPath: localPath).absoluteString
                                            let candidate = StreamCandidate(url: url, label: item.title, format: "mp4")
                                            Task {
                                                await appState.playerController.play(
                                                    candidate: candidate,
                                                    allCandidates: [candidate],
                                                    title: item.title,
                                                    subtitle: item.subtitle,
                                                    media: nil,
                                                    episodeNativeId: nil,
                                                    seasonNumber: nil,
                                                    episodeNumber: nil,
                                                    resumePositionMs: 0,
                                                    bridge: appState.bridge
                                                )
                                            }
                                        }
                                    } else if item.status == "downloading" {
                                        VesselIconCircleButton(systemImage: "pause.fill", palette: palette) {
                                            Task {
                                                try? await appState.bridge.pauseDownload(id: item.id)
                                                await appState.refreshDownloads()
                                            }
                                        }
                                    } else if item.status == "paused" || item.status == "failed" {
                                        VesselIconCircleButton(systemImage: "play.fill", palette: palette) {
                                            Task {
                                                try? await appState.bridge.resumeDownload(id: item.id)
                                                await appState.refreshDownloads()
                                            }
                                        }
                                    }

                                    VesselIconCircleButton(systemImage: "trash", palette: palette) {
                                        Task {
                                            try? await appState.bridge.deleteDownload(id: item.id)
                                            await appState.refreshDownloads()
                                        }
                                    }
                                }
                            }
                            .padding(16)
                            .vesselCardSurface(palette: palette, cornerRadius: 16)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 28)
            .padding(.top, 38)
            .padding(.bottom, 36)
        }
        .background(Color.clear)
        .task { await appState.refreshDownloads() }
    }

    private func statusColor(_ status: String) -> Color {
        switch status {
        case "completed": return palette.success
        case "failed": return palette.danger
        case "paused": return palette.warning
        default: return palette.accent
        }
    }
}
