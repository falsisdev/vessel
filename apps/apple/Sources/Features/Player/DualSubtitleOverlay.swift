import Foundation

struct SubtitleCue: Identifiable, Equatable {
    let id = UUID()
    let startTime: TimeInterval
    let endTime: TimeInterval
    let text: String
}

/// Parses SRT and WebVTT external subtitles for Vessel's Dual Subtitle overlay.
enum SubtitleParser {
    static func parse(_ raw: String) -> [SubtitleCue] {
        let normalized = raw
            .replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\r", with: "\n")
        let blocks = normalized.components(separatedBy: "\n\n")
        var cues: [SubtitleCue] = []

        for block in blocks {
            let lines = block.split(separator: "\n", omittingEmptySubsequences: false).map(String.init)
            guard let arrowIdx = lines.firstIndex(where: { $0.contains("-->") }) else { continue }
            let timeParts = lines[arrowIdx].components(separatedBy: "-->")
            guard timeParts.count == 2,
                  let start = parseTimestamp(timeParts[0]),
                  let end = parseTimestamp(timeParts[1].components(separatedBy: " ").first ?? timeParts[1]) else {
                continue
            }
            let body = lines[(arrowIdx + 1)...]
                .joined(separator: "\n")
                .replacingOccurrences(of: #"<[^>]+>"#, with: "", options: .regularExpression)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !body.isEmpty {
                cues.append(SubtitleCue(startTime: start, endTime: end, text: body))
            }
        }
        return cues.sorted { $0.startTime < $1.startTime }
    }

    static func activeText(in cues: [SubtitleCue], at time: TimeInterval) -> String? {
        // Binary search or linear scan for cue matching time
        var low = 0
        var high = cues.count - 1
        while low <= high {
            let mid = (low + high) / 2
            let c = cues[mid]
            if time < c.startTime {
                high = mid - 1
            } else if time > c.endTime {
                low = mid + 1
            } else {
                return c.text
            }
        }
        return nil
    }

    private static func parseTimestamp(_ raw: String) -> TimeInterval? {
        let cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: ",", with: ".")
        let parts = cleaned.split(separator: ":").compactMap { Double($0) }
        switch parts.count {
        case 3:
            return parts[0] * 3600 + parts[1] * 60 + parts[2]
        case 2:
            return parts[0] * 60 + parts[1]
        default:
            return nil
        }
    }
}
