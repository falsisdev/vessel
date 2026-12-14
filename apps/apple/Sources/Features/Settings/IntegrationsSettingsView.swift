import CoreImage.CIFilterBuiltins
import SwiftUI
#if os(macOS)
import AppKit
#else
import UIKit
#endif

struct IntegrationsSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var debrid = DebridOverview()
    @State private var trackers: [TrackerAccountModel] = []
    @State private var cloudSync = CloudSyncStatusModel()
    @State private var rdApiKey: String = ""
    @State private var torBoxApiKey: String = ""

    // Vessel Cloud Sync states (Create Key, Recovery Key, QR Pairing, Enter PIN)
    @State private var cloudRecoveryKeyInput: String = ""
    @State private var activeRecoveryKey: String? = nil
    @State private var showRecoveryKey: Bool = false
    @State private var pairingPrompt: VesselCoreBridge.CloudPairingPromptModel? = nil
    @State private var approvePinInput: String = ""
    @State private var isCloudBusy: Bool = false
    @State private var pairingPollTask: Task<Void, Never>? = nil

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 22) {
                VesselPageHeader(
                    title: i18n.t("settings.sync_integrations", fallback: "Cloud Sync, Debrid & Trackers"),
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                // MARK: - Vessel Cloud Sync (Create, QR Pair, Enter PIN, Recovery Key)
                VesselSectionCard(
                    title: "Vessel Cloud Sync (E2EE)",
                    subtitle: cloudSync.vesselCloudConnected
                        ? i18n.t("debrid.connected", fallback: "Connected")
                        : i18n.t("debrid.not_configured", fallback: "Create a sync key, pair via QR/PIN, or enter an existing key"),
                    icon: "icloud.and.arrow.up.fill",
                    palette: palette
                ) {
                    VStack(alignment: .leading, spacing: 16) {
                        VesselToggleRow(
                            title: i18n.t("sync.auto_sync", fallback: "Auto Sync"),
                            subtitle: i18n.t("sync.auto_sync_desc", fallback: "Automatically keep library, progress & plugins in sync"),
                            isOn: $cloudSync.autoSyncEnabled,
                            palette: palette
                        )
                        .onChange(of: cloudSync.autoSyncEnabled) { _, val in
                            Task { try? await appState.bridge.setCloudSyncAuto(val) }
                        }

                        Divider().overlay(palette.border.opacity(0.4))

                        // Primary Actions Row: Create Sync / Pair via QR / Sync Now / Disconnect
                        HStack(spacing: 10) {
                            if !cloudSync.vesselCloudConnected {
                                VesselPrimaryButton(
                                    title: isCloudBusy ? i18n.t("common.loading", fallback: "Creating...") : i18n.t("sync.create_key", fallback: "Create Sync"),
                                    systemImage: "plus.circle.fill",
                                    palette: palette
                                ) {
                                    Task { await createCloudKey() }
                                }
                                .disabled(isCloudBusy)
                            }

                            VesselGlassButton(
                                title: i18n.t("sync.pair_qr", fallback: "Pair via QR / PIN"),
                                systemImage: "qrcode",
                                palette: palette
                            ) {
                                Task { await startQrPairing() }
                            }
                            .disabled(isCloudBusy)

                            if cloudSync.vesselCloudConnected {
                                VesselPrimaryButton(
                                    title: i18n.t("common.refresh", fallback: "Sync Now"),
                                    systemImage: "arrow.triangle.2.circlepath",
                                    palette: palette
                                ) {
                                    Task { await syncCloudNow() }
                                }
                                .disabled(isCloudBusy)

                                VesselGlassButton(
                                    title: i18n.t("sync.show_key", fallback: "Recovery Key"),
                                    systemImage: "key.fill",
                                    palette: palette
                                ) {
                                    Task { await revealRecoveryKey() }
                                }

                                VesselGlassButton(
                                    title: i18n.t("debrid.disconnect", fallback: "Disconnect"),
                                    systemImage: "xmark",
                                    palette: palette
                                ) {
                                    Task {
                                        try? await appState.bridge.vesselCloudDisconnect()
                                        activeRecoveryKey = nil
                                        pairingPrompt = nil
                                        await reloadAll()
                                    }
                                }
                            }
                            Spacer(minLength: 0)
                        }

                        // Active Recovery Key Box
                        if let key = activeRecoveryKey, !key.isEmpty {
                            HStack(spacing: 12) {
                                Image(systemName: "key.horizontal.fill")
                                    .foregroundStyle(palette.accent)
                                Text(showRecoveryKey ? key : String(repeating: "•", count: min(32, key.count)))
                                    .font(.caption.monospaced())
                                    .foregroundStyle(palette.textPrimary)
                                    .textSelection(.enabled)
                                    .lineLimit(1)
                                Spacer()
                                VesselIconCircleButton(systemImage: showRecoveryKey ? "eye.slash" : "eye", palette: palette, size: 32) {
                                    showRecoveryKey.toggle()
                                }
                                VesselGlassButton(title: i18n.t("common.copy", fallback: "Copy"), systemImage: "doc.on.doc", palette: palette) {
                                    copyToClipboard(key)
                                    appState.showToast(i18n.t("common.copied", fallback: "Copied to clipboard"))
                                }
                            }
                            .padding(12)
                            .background(palette.bgElevated.opacity(0.75), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(palette.accent.opacity(0.4), lineWidth: 1))
                            .transition(.opacity.combined(with: .move(edge: .top)))
                        }

                        // Live QR Code + 6-digit PIN Pairing Panel
                        if let prompt = pairingPrompt {
                            HStack(spacing: 20) {
                                if let qrImg = generateQrSwiftUIImage(from: prompt.qrPayload) {
                                    qrImg
                                        .interpolation(.none)
                                        .resizable()
                                        .scaledToFit()
                                        .frame(width: 144, height: 144)
                                        .padding(10)
                                        .background(.white, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                                }

                                VStack(alignment: .leading, spacing: 8) {
                                    Text(i18n.t("sync.scan_qr_or_pin", fallback: "Scan QR or Enter PIN on Your Other Device"))
                                        .font(.subheadline.bold())
                                        .foregroundStyle(palette.textPrimary)
                                    Text(prompt.pin)
                                        .font(.system(size: 30, weight: .heavy, design: .monospaced))
                                        .tracking(4)
                                        .foregroundStyle(palette.accent)
                                        .textSelection(.enabled)
                                    HStack(spacing: 8) {
                                        ProgressView().scaleEffect(0.75).tint(palette.accent)
                                        Text(i18n.t("sync.waiting_approval", fallback: "Waiting for approval..."))
                                            .font(.caption)
                                            .foregroundStyle(palette.textMuted)
                                    }
                                    VesselGlassButton(title: i18n.t("common.cancel", fallback: "Cancel"), systemImage: "xmark", palette: palette) {
                                        pairingPollTask?.cancel()
                                        pairingPrompt = nil
                                    }
                                }
                                Spacer()
                            }
                            .padding(16)
                            .background(palette.bgElevated.opacity(0.7), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(palette.accent.opacity(0.45), lineWidth: 1))
                            .transition(.opacity.combined(with: .scale(scale: 0.97)))
                        }

                        Divider().overlay(palette.border.opacity(0.35))

                        // Approve another device's PIN code (when already connected)
                        if cloudSync.vesselCloudConnected {
                            HStack(spacing: 10) {
                                VesselTextField(
                                    placeholder: i18n.t("sync.enter_pin_placeholder", fallback: "Enter 6-digit PIN from another device to approve..."),
                                    text: $approvePinInput,
                                    icon: "number.circle",
                                    palette: palette
                                )
                                VesselPrimaryButton(title: i18n.t("sync.approve_pin", fallback: "Approve PIN"), palette: palette) {
                                    Task { await approveDevicePin() }
                                }
                                .disabled(approvePinInput.trimmingCharacters(in: .whitespaces).isEmpty || isCloudBusy)
                            }
                        }

                        // Connect via existing Recovery Key
                        HStack(spacing: 10) {
                            VesselTextField(
                                placeholder: i18n.t("sync.recovery_key_placeholder", fallback: "Paste existing Vessel Cloud Recovery Key..."),
                                text: $cloudRecoveryKeyInput,
                                icon: "lock.shield",
                                palette: palette
                            )
                            VesselPrimaryButton(title: i18n.t("sync.connect", fallback: "Connect"), palette: palette) {
                                guard !cloudRecoveryKeyInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
                                Task { await connectWithRecoveryKey() }
                            }
                            .disabled(isCloudBusy)
                        }
                    }
                    .animation(.easeInOut(duration: 0.25), value: pairingPrompt != nil)
                    .animation(.easeInOut(duration: 0.25), value: activeRecoveryKey != nil)
                }

                // MARK: - Debrid
                VesselSectionCard(title: "Debrid", icon: "bolt.fill", palette: palette) {
                    VStack(spacing: 14) {
                        HStack {
                            Text("Real-Debrid").font(.subheadline.bold()).foregroundStyle(palette.textPrimary)
                            Spacer()
                            VesselBadge(
                                text: debrid.realDebridConnected ? i18n.t("debrid.connected", fallback: "Connected") : i18n.t("debrid.not_configured", fallback: "Off"),
                                color: debrid.realDebridConnected ? palette.success : palette.textMuted
                            )
                        }
                        HStack(spacing: 10) {
                            VesselTextField(placeholder: i18n.t("debrid.api_key_placeholder", fallback: "Paste API key..."), text: $rdApiKey, isSecure: true, icon: "key.fill", palette: palette)
                            VesselPrimaryButton(title: i18n.t("settings.save_api_key", fallback: "Save"), palette: palette) {
                                guard !rdApiKey.isEmpty else { return }
                                Task {
                                    try? await appState.bridge.saveDebridApiKey(provider: "real_debrid", apiKey: rdApiKey)
                                    rdApiKey = ""
                                    await reloadAll()
                                    appState.showToast("Real-Debrid saved")
                                }
                            }
                        }

                        Divider().overlay(palette.border.opacity(0.4))

                        HStack {
                            Text("TorBox").font(.subheadline.bold()).foregroundStyle(palette.textPrimary)
                            Spacer()
                            VesselBadge(
                                text: debrid.torBoxConnected ? i18n.t("debrid.connected", fallback: "Connected") : i18n.t("debrid.not_configured", fallback: "Off"),
                                color: debrid.torBoxConnected ? palette.success : palette.textMuted
                            )
                        }
                        HStack(spacing: 10) {
                            VesselTextField(placeholder: i18n.t("debrid.api_key_placeholder", fallback: "Paste API key..."), text: $torBoxApiKey, isSecure: true, icon: "key.fill", palette: palette)
                            VesselPrimaryButton(title: i18n.t("settings.save_api_key", fallback: "Save"), palette: palette) {
                                guard !torBoxApiKey.isEmpty else { return }
                                Task {
                                    try? await appState.bridge.saveDebridApiKey(provider: "torbox", apiKey: torBoxApiKey)
                                    torBoxApiKey = ""
                                    await reloadAll()
                                    appState.showToast("TorBox saved")
                                }
                            }
                        }
                    }
                }

                // MARK: - Trackers
                VesselSectionCard(title: "Trackers", subtitle: "Simkl · Trakt · AniList · MAL · Kitsu", icon: "arrow.triangle.2.circlepath.circle.fill", palette: palette) {
                    VStack(spacing: 8) {
                        ForEach(trackers) { acc in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(acc.provider.uppercased())
                                        .font(.subheadline.bold())
                                        .foregroundStyle(palette.textPrimary)
                                    if let user = acc.username {
                                        Text(user).font(.caption).foregroundStyle(palette.textMuted)
                                    }
                                }
                                Spacer()
                                if acc.connected {
                                    VesselGlassButton(title: i18n.t("debrid.disconnect", fallback: "Disconnect"), palette: palette) {
                                        Task {
                                            try? await appState.bridge.disconnectTracker(provider: acc.provider)
                                            await reloadAll()
                                        }
                                    }
                                } else {
                                    VesselBadge(text: i18n.t("debrid.not_configured", fallback: "Not configured"), color: palette.textMuted)
                                }
                            }
                            .padding(12)
                            .background(palette.bgElevated.opacity(0.55), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 32)
            .padding(.top, 52)
            .padding(.bottom, 44)
        }
        .background(Color.clear)
        .navigationBarBackButtonHidden(true)
        .task { await reloadAll() }
        .onDisappear { pairingPollTask?.cancel() }
    }

    // MARK: - Cloud Sync Actions

    private func createCloudKey() async {
        isCloudBusy = true
        defer { isCloudBusy = false }
        do {
            let key = try await appState.bridge.vesselCloudCreateKey()
            activeRecoveryKey = key
            showRecoveryKey = true
            await reloadAll()
            appState.showToast(i18n.t("sync.key_created", fallback: "Sync key created"))
        } catch {
            appState.handleError(error)
        }
    }

    private func revealRecoveryKey() async {
        do {
            let key = try await appState.bridge.vesselCloudGetRecoveryKey()
            activeRecoveryKey = key
            showRecoveryKey = true
        } catch {
            appState.handleError(error)
        }
    }

    private func connectWithRecoveryKey() async {
        isCloudBusy = true
        defer { isCloudBusy = false }
        do {
            try await appState.bridge.vesselCloudConnectKey(cloudRecoveryKeyInput.trimmingCharacters(in: .whitespacesAndNewlines))
            cloudRecoveryKeyInput = ""
            await reloadAll()
            appState.showToast(i18n.t("sync.connected", fallback: "Vessel Cloud connected"))
        } catch {
            appState.handleError(error)
        }
    }

    private func startQrPairing() async {
        isCloudBusy = true
        defer { isCloudBusy = false }
        pairingPollTask?.cancel()
        do {
            let prompt = try await appState.bridge.vesselCloudStartPairing()
            pairingPrompt = prompt
            pairingPollTask = Task {
                for _ in 0..<90 {
                    try? await Task.sleep(nanoseconds: 2_500_000_000)
                    if Task.isCancelled { return }
                    if (try? await appState.bridge.vesselCloudPollPairing(pin: prompt.pin)) == true {
                        await MainActor.run {
                            pairingPrompt = nil
                            appState.showToast(i18n.t("sync.paired_ok", fallback: "Device paired successfully"))
                        }
                        await reloadAll()
                        return
                    }
                }
            }
        } catch {
            appState.handleError(error)
        }
    }

    private func approveDevicePin() async {
        let pin = approvePinInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !pin.isEmpty else { return }
        isCloudBusy = true
        defer { isCloudBusy = false }
        do {
            try await appState.bridge.vesselCloudApprovePairing(pin: pin)
            approvePinInput = ""
            appState.showToast(i18n.t("sync.pin_approved", fallback: "Device PIN approved"))
        } catch {
            appState.handleError(error)
        }
    }

    private func syncCloudNow() async {
        isCloudBusy = true
        defer { isCloudBusy = false }
        do {
            try await appState.bridge.vesselCloudSyncNow()
            await reloadAll()
            appState.showToast(i18n.t("sync.completed", fallback: "Cloud sync completed"))
        } catch {
            appState.handleError(error)
        }
    }

    private func reloadAll() async {
        debrid = (try? await appState.bridge.getDebridOverview()) ?? debrid
        trackers = (try? await appState.bridge.listTrackerAccounts()) ?? trackers
        cloudSync = (try? await appState.bridge.getCloudSyncStatus()) ?? cloudSync
    }

    private func generateQrSwiftUIImage(from string: String) -> Image? {
        let ctx = CIContext()
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(string.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        guard let cg = ctx.createCGImage(scaled, from: scaled.extent) else { return nil }
        #if os(macOS)
        return Image(nsImage: NSImage(cgImage: cg, size: NSSize(width: 144, height: 144)))
        #else
        return Image(uiImage: UIImage(cgImage: cg))
        #endif
    }

    private func copyToClipboard(_ text: String) {
        #if os(macOS)
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(text, forType: .string)
        #else
        UIPasteboard.general.string = text
        #endif
    }
}
