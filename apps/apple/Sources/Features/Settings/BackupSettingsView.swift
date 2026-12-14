import SwiftUI
import UniformTypeIdentifiers

struct BackupFileDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json, .data] }
    var text: String

    init(text: String = "{}") { self.text = text }

    init(configuration: ReadConfiguration) throws {
        if let data = configuration.file.regularFileContents,
           let str = String(data: data, encoding: .utf8) {
            self.text = str
        } else {
            self.text = "{}"
        }
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}

struct BackupSettingsView: View {
    @EnvironmentObject private var appState: VesselAppState
    @Environment(\.dismiss) private var dismiss
    let palette: VesselPalette
    let i18n: VesselI18n

    @State private var includeSecrets: Bool = false
    @State private var importMode: String = "merge"
    @State private var showExporter: Bool = false
    @State private var showImporter: Bool = false
    @State private var exportDocument: BackupFileDocument = BackupFileDocument()

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VesselPageHeader(
                    title: i18n.t("settings.backup_title", fallback: "Backup & Restore"),
                    subtitle: i18n.t("settings.backup", fallback: "Portable Backup (.backup.vessel)"),
                    showBack: true,
                    palette: palette,
                    onBack: { dismiss() }
                )

                VesselSectionCard(
                    title: i18n.t("settings.export_backup", fallback: "Export Backup"),
                    icon: "square.and.arrow.up.fill",
                    palette: palette
                ) {
                    VStack(alignment: .leading, spacing: 14) {
                        VesselToggleRow(
                            title: i18n.t("settings.backup_secrets", fallback: "Include Secrets"),
                            subtitle: i18n.t("settings.backup_secrets_desc", fallback: "Excluded by default for safe sharing"),
                            isOn: $includeSecrets,
                            palette: palette
                        )

                        VesselPrimaryButton(
                            title: i18n.t("settings.export_backup", fallback: "Export Backup"),
                            systemImage: "square.and.arrow.up",
                            palette: palette
                        ) {
                            Task {
                                do {
                                    let json = try await appState.bridge.exportBackup(includeSecrets: includeSecrets)
                                    exportDocument = BackupFileDocument(text: json)
                                    showExporter = true
                                } catch {
                                    appState.handleError(error)
                                }
                            }
                        }
                    }
                }

                VesselSectionCard(
                    title: i18n.t("common.import", fallback: "Import"),
                    icon: "square.and.arrow.down.fill",
                    palette: palette
                ) {
                    VStack(alignment: .leading, spacing: 14) {
                        Picker("", selection: $importMode) {
                            Text(i18n.t("settings.backup_merge", fallback: "Merge")).tag("merge")
                            Text(i18n.t("settings.backup_reset", fallback: "Reset & Replace")).tag("replace")
                        }
                        .pickerStyle(.segmented)
                        .frame(width: 300)

                        VesselGlassButton(
                            title: i18n.t("common.import", fallback: "Import .backup.vessel"),
                            systemImage: "folder.fill",
                            palette: palette
                        ) {
                            showImporter = true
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
        .navigationBarBackButtonHidden(true)
        .fileExporter(
            isPresented: $showExporter,
            document: exportDocument,
            contentType: .json,
            defaultFilename: "vessel.backup.vessel"
        ) { result in
            if case .success = result {
                appState.showToast(i18n.t("settings.backup_exported", fallback: "Backup exported"))
            }
        }
        .fileImporter(
            isPresented: $showImporter,
            allowedContentTypes: [.json, .data],
            allowsMultipleSelection: false
        ) { result in
            if case .success(let urls) = result, let url = urls.first {
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                if let raw = try? String(contentsOf: url, encoding: .utf8) {
                    Task {
                        do {
                            try await appState.bridge.importBackup(json: raw, mode: importMode)
                            await appState.loadInitialState()
                            appState.showToast(i18n.t("settings.backup_restored", fallback: "Backup restored"))
                        } catch {
                            appState.handleError(error)
                        }
                    }
                }
            }
        }
    }
}
