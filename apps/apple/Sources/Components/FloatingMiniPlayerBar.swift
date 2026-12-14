import SwiftUI

/// Persistent in-app Mini Player & Audio-Only bar that stays alive across tab/navigation switches.
struct FloatingMiniPlayerBar: View {
    @ObservedObject var player: PlayerController
    let palette: VesselPalette

    var body: some View {
        HStack(spacing: 12) {
            if player.presentationMode == .mini && player.activeEngine == .avPlayer {
                AVPlayerSurfaceView(player: player.avPlayer) { layer in
                    player.pipBridge.attach(layer: layer)
                }
                .frame(width: 92, height: 52)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .onTapGesture { player.expandToFullscreen() }
            } else {
                ZStack {
                    RoundedRectangle(cornerRadius: 8)
                        .fill(palette.accent.opacity(0.2))
                        .frame(width: 44, height: 44)
                    Image(systemName: player.isLive ? "antenna.radiowaves.left.and.right" : "waveform")
                        .foregroundStyle(palette.accent)
                }
                .onTapGesture { player.expandToFullscreen() }
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(player.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(palette.textPrimary)
                    .lineLimit(1)
                HStack(spacing: 6) {
                    if player.isLive {
                        VesselBadge(text: "LIVE", color: palette.danger)
                    } else if let sub = player.subtitle, !sub.isEmpty {
                        Text(sub)
                            .font(.caption2)
                            .foregroundStyle(palette.textMuted)
                            .lineLimit(1)
                    }
                }
            }
            .contentShape(Rectangle())
            .onTapGesture { player.expandToFullscreen() }

            Spacer()

            Button {
                player.togglePlayPause()
            } label: {
                Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                    .font(.title3)
                    .foregroundStyle(palette.textPrimary)
            }
            .buttonStyle(.plain)

            Button {
                if player.presentationMode == .mini {
                    player.minimizeToAudioBar()
                } else {
                    player.minimizeToMiniPlayer()
                }
            } label: {
                Image(systemName: player.presentationMode == .mini ? "headphones" : "rectangle.inset.bottomright.filled")
                    .font(.subheadline)
                    .foregroundStyle(palette.textMuted)
            }
            .buttonStyle(.plain)

            Button {
                player.stopAndClose()
            } label: {
                Image(systemName: "xmark")
                    .font(.subheadline.bold())
                    .foregroundStyle(palette.textMuted)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .vesselGlass(palette: palette, cornerRadius: 18, elevation: 1.4)
    }
}
