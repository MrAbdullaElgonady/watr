import Foundation
import WebKit
import UIKit
import AVFoundation

/// رابط الملفات جوه التطبيق: watr://m/<base64url للمسار>.
/// WebKit مش بيعرض ملفات file:// جوه وسوم <video> بشكل موثوق، فالطريقة الصح
/// إننا نخدم الملفات من scheme خاص بينا وندعم Range عشان الفيديو والسيك يشتغلوا.
func watrURL(for path: String) -> String {
    let data = Data(path.utf8).base64EncodedString()
    let safe = data
        .replacingOccurrences(of: "+", with: "-")
        .replacingOccurrences(of: "/", with: "_")
        .replacingOccurrences(of: "=", with: "")
    return "watr://m/" + safe
}

func pathFromWatr(_ url: URL) -> String? {
    var raw = url.path
    while raw.hasPrefix("/") { raw.removeFirst() }
    var t = raw
        .replacingOccurrences(of: "-", with: "+")
        .replacingOccurrences(of: "_", with: "/")
    while t.count % 4 != 0 { t += "=" }
    guard let d = Data(base64Encoded: t) else { return nil }
    return String(data: d, encoding: .utf8)
}

/// رابط مصغرة للملف: watr://t/<base64url للمسار>
func thumbURL(for path: String) -> String {
    let data = Data(path.utf8).base64EncodedString()
    let safe = data
        .replacingOccurrences(of: "+", with: "-")
        .replacingOccurrences(of: "/", with: "_")
        .replacingOccurrences(of: "=", with: "")
    return "watr://t/" + safe
}

func mimeForPath(_ path: String) -> String {
    switch (path as NSString).pathExtension.lowercased() {
    case "mp3": return "audio/mpeg"
    case "m4a", "m4b", "aac": return "audio/mp4"
    case "wav": return "audio/wav"
    case "ogg", "oga", "opus": return "audio/ogg"
    case "flac": return "audio/flac"
    case "mp4", "m4v": return "video/mp4"
    case "mov": return "video/quicktime"
    case "webm": return "video/webm"
    case "mkv": return "video/x-matroska"
    case "avi": return "video/x-msvideo"
    case "ts": return "video/mp2t"
    case "3gp": return "video/3gpp"
    default: return "application/octet-stream"
    }
}

final class FileSchemeHandler: NSObject, WKURLSchemeHandler {
    static let scheme = "watr"
    /// أقصى حجم رد واحد. WebKit بيطلب الباقي لوحده، فالذاكرة تفضل صغيرة.
    private let chunkSize = 2 * 1024 * 1024

    func webView(_ webView: WKWebView, start task: WKURLSchemeTask) {
        guard let url = task.request.url else {
            reply(task, url: nil, status: 400, body: "bad url")
            return
        }
        if url.host == "t" {
            serveThumb(task, url: url)
            return
        }
        guard let path = pathFromWatr(url) else {
            reply(task, url: url, status: 400, body: "bad url")
            return
        }
        let fm = FileManager.default
        var isDir: ObjCBool = false
        guard fm.fileExists(atPath: path, isDirectory: &isDir), !isDir.boolValue,
              let attrs = try? fm.attributesOfItem(atPath: path),
              let size = (attrs[.size] as? NSNumber)?.intValue, size > 0 else {
            reply(task, url: url, status: 404, body: "missing")
            return
        }

        var start = 0
        var end = size - 1
        var partial = false
        if let header = task.request.value(forHTTPHeaderField: "Range"),
           let bounds = parseRange(header, size: size) {
            start = bounds.0
            end = bounds.1
            partial = true
        }
        let wanted = end - start + 1
        let length = max(0, min(wanted, chunkSize))
        guard length > 0 else {
            reply(task, url: url, status: 416, body: "range")
            return
        }
        var data = Data()
        do {
            let handle = try FileHandle(forReadingFrom: URL(fileURLWithPath: path))
            defer { try? handle.close() }
            try handle.seek(toOffset: UInt64(start))
            data = handle.readData(ofLength: length)
        } catch {
            reply(task, url: url, status: 500, body: "read error")
            return
        }
        if data.isEmpty {
            reply(task, url: url, status: 500, body: "empty")
            return
        }

        let finished = start + data.count - 1
        let isPartial = partial || data.count < size
        var headers: [String: String] = [
            "Content-Type": mimeForPath(path),
            "Content-Length": String(data.count),
            "Accept-Ranges": "bytes",
            "Cache-Control": "no-store",
            "Access-Control-Allow-Origin": "*"
        ]
        if isPartial {
            headers["Content-Range"] = "bytes \(start)-\(finished)/\(size)"
        }
        guard let response = HTTPURLResponse(url: url, statusCode: isPartial ? 206 : 200, httpVersion: "HTTP/1.1", headerFields: headers) else {
            reply(task, url: url, status: 500, body: "response")
            return
        }
        task.didReceive(response)
        task.didReceive(data)
        task.didFinish()
    }

    func webView(_ webView: WKWebView, stop task: WKURLSchemeTask) {
        // الردود بتتجهز بشكل متزامن، فمفيش حاجة تتلغي.
    }

    private func parseRange(_ header: String, size: Int) -> (Int, Int)? {
        guard let rangePart = header.split(separator: "=").last else { return nil }
        let parts = rangePart.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 2 else { return nil }
        let startText = String(parts[0])
        let endText = String(parts[1])
        var start = startText.isEmpty ? 0 : (Int(startText) ?? 0)
        var end = endText.isEmpty ? size - 1 : (Int(endText) ?? size - 1)
        if start < 0 { start = 0 }
        if end >= size { end = size - 1 }
        if start > end { return nil }
        return (start, end)
    }

    // MARK: - المصغرات

    /// مصغرة من الملف نفسه: غلاف الأغنية لو موجود، أو فريم من الفيديو.
    /// بتتحفظ على القرص فمش بتتحسب كل مرة.
    private func serveThumb(_ task: WKURLSchemeTask, url: URL) {
        guard let source = pathFromWatr(url) else {
            reply(task, url: url, status: 400, body: "bad thumb url")
            return
        }
        guard FileManager.default.fileExists(atPath: source) else {
            reply(task, url: url, status: 404, body: "missing")
            return
        }
        if let cached = thumbFile(source), let data = try? Data(contentsOf: cached), !data.isEmpty {
            deliverImage(task, url: url, data: data)
            return
        }
        let asset = AVURLAsset(url: URL(fileURLWithPath: source))
        let generator = AVAssetImageGenerator(asset: asset)
        generator.appliesPreferredTrackTransform = true
        generator.maximumSize = CGSize(width: 320, height: 320)
        let time = CMTime(seconds: 1.0, preferredTimescale: 600)
        generator.generateCGImagesAsynchronously(forTimes: [NSValue(time: time)]) { [weak self] _, image, _, _, _ in
            DispatchQueue.main.async {
                guard let self = self else { return }
                guard let image = image, let data = UIImage(cgImage: image).jpegData(compressionQuality: 0.72) else {
                    self.reply(task, url: url, status: 404, body: "no thumb")
                    return
                }
                if let file = self.thumbFile(source) {
                    try? data.write(to: file, options: .atomic)
                }
                self.deliverImage(task, url: url, data: data)
            }
        }
    }

    private func thumbFile(_ source: String) -> URL? {
        let fm = FileManager.default
        guard let docs = fm.urls(for: .documentDirectory, in: .userDomainMask).first else { return nil }
        let dir = docs.appendingPathComponent(".thumbs", isDirectory: true)
        if !fm.fileExists(atPath: dir.path) {
            try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        var hash: UInt64 = 5381
        for byte in source.utf8 { hash = (hash &* 33) &+ UInt64(byte) }
        let attrs = try? fm.attributesOfItem(atPath: source)
        let stamp = Int(((attrs?[.modificationDate] as? Date)?.timeIntervalSince1970) ?? 0)
        return dir.appendingPathComponent(String(hash, radix: 16) + "-" + String(stamp) + ".jpg")
    }

    private func deliverImage(_ task: WKURLSchemeTask, url: URL, data: Data) {
        let headers: [String: String] = [
            "Content-Type": "image/jpeg",
            "Content-Length": String(data.count),
            "Cache-Control": "max-age=604800",
            "Access-Control-Allow-Origin": "*"
        ]
        guard let response = HTTPURLResponse(url: url, statusCode: 200, httpVersion: "HTTP/1.1", headerFields: headers) else {
            reply(task, url: url, status: 500, body: "image response")
            return
        }
        task.didReceive(response)
        task.didReceive(data)
        task.didFinish()
    }

    private func reply(_ task: WKURLSchemeTask, url: URL?, status: Int, body: String) {
        let data = Data(body.utf8)
        let headers = ["Content-Type": "text/plain; charset=utf-8", "Content-Length": String(data.count), "Access-Control-Allow-Origin": "*"]
        let response = HTTPURLResponse(url: url ?? URL(string: "watr://m/")!, statusCode: status, httpVersion: "HTTP/1.1", headerFields: headers)
        if let response = response { task.didReceive(response) }
        task.didReceive(data)
        task.didFinish()
    }
}
