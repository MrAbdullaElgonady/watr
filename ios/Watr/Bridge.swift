import Foundation
import WebKit
import UIKit
import UniformTypeIdentifiers
import AVKit

/// الجسر بين الواجهة المشتركة (ui/app.js) والمحرّك الأصلي.
/// الواجهة بتنادي window.WatrNative بشكل متزامن زي أندرويد، فالـ shim
/// اللي بنحقنه أول ما الصفحة تفتح بيوفّر نفس الأسماء وبيبعت للـ native.
final class Bridge: NSObject, WKScriptMessageHandler, UIDocumentPickerDelegate {
    weak var web: WKWebView?
    let engine: PlayerEngine
    private var pushTimer: Timer?

    private let audioExt: Set<String> = ["mp3", "m4a", "aac", "wav", "ogg", "oga", "flac", "opus", "m4b"]
    private let videoExt: Set<String> = ["mp4", "m4v", "mov", "mkv", "webm", "avi", "ts", "3gp"]

    init(engine: PlayerEngine) {
        self.engine = engine
        super.init()
        pushTimer = Timer.scheduledTimer(withTimeInterval: 0.4, repeats: true) { [weak self] _ in
            self?.pushState()
        }
    }

    deinit { pushTimer?.invalidate() }

    // MARK: - الملفات

    private func docs() -> URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    }

    private func kind(_ name: String) -> String {
        let e = (name as NSString).pathExtension.lowercased()
        if videoExt.contains(e) { return "video" }
        if audioExt.contains(e) { return "audio" }
        return ""
    }

    private func entry(_ url: URL) -> [String: Any] {
        let attrs = (try? FileManager.default.attributesOfItem(atPath: url.path)) ?? [:]
        let size = (attrs[.size] as? NSNumber)?.intValue ?? 0
        let date = (attrs[.modificationDate] as? Date)?.timeIntervalSince1970 ?? 0
        return [
            "id": "i" + String(url.path.hashValue),
            "title": url.deletingPathExtension().lastPathComponent,
            "path": url.path,
            "folder": url.deletingLastPathComponent().lastPathComponent,
            "kind": kind(url.lastPathComponent),
            "ext": url.pathExtension.lowercased(),
            "size": size,
            "date": date * 1000,
            "dur": 0,
            "artist": "",
            "album": "",
            "url": watrURL(for: url.path)
        ]
    }

    private func mediaFiles(_ root: URL) -> [[String: Any]] {
        var out: [[String: Any]] = []
        let keys: [URLResourceKey] = [.isRegularFileKey]
        if let en = FileManager.default.enumerator(at: root, includingPropertiesForKeys: keys, options: [.skipsHiddenFiles]) {
            for case let f as URL in en where !kind(f.lastPathComponent).isEmpty {
                out.append(entry(f))
            }
        }
        out.sort { (($0["title"] as? String) ?? "") < (($1["title"] as? String) ?? "") }
        return out
    }

    private func browseObject(_ dir: URL) -> [String: Any] {
        var dirs: [[String: String]] = []
        var files: [[String: Any]] = []
        let list = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: [.isDirectoryKey], options: [.skipsHiddenFiles])) ?? []
        for f in list {
            var isDir: ObjCBool = false
            FileManager.default.fileExists(atPath: f.path, isDirectory: &isDir)
            if isDir.boolValue {
                dirs.append(["name": f.lastPathComponent, "path": f.path])
            } else if !kind(f.lastPathComponent).isEmpty {
                files.append(entry(f))
            }
        }
        dirs.sort { ($0["name"] ?? "") < ($1["name"] ?? "") }
        files.sort { (($0["title"] as? String) ?? "") < (($1["title"] as? String) ?? "") }
        return ["path": dir.path, "parent": dir.deletingLastPathComponent().path, "dirs": dirs, "files": files]
    }

    /// خريطة كل المجلدات اللي تحت مجلد وتر، عشان browse() المتزامن يلاقي بيانات جاهزة.
    private func browseMap() -> [String: String] {
        var map: [String: String] = [:]
        let root = docs()
        map[root.path] = json(browseObject(root))
        var count = 0
        if let en = FileManager.default.enumerator(at: root, includingPropertiesForKeys: [.isDirectoryKey], options: [.skipsHiddenFiles]) {
            for case let f as URL in en {
                let isDir = (try? f.resourceValues(forKeys: [.isDirectoryKey]))?.isDirectory ?? false
                if isDir {
                    map[f.path] = json(browseObject(f))
                    count += 1
                    if count > 500 { break }
                }
            }
        }
        return map
    }

    // MARK: - JSON helpers

    private func json(_ obj: Any) -> String {
        guard let d = try? JSONSerialization.data(withJSONObject: obj, options: []) else { return "{}" }
        return String(data: d, encoding: .utf8) ?? "{}"
    }

    /// يحوّل نص لأبجيكت جافاسكريبت سليم (سلسلة مقتبسة ومهرّبة).
    private func jsQuote(_ s: String) -> String {
        let clean = s.replacingOccurrences(of: "\u{2028}", with: " ").replacingOccurrences(of: "\u{2029}", with: " ")
        guard let d = try? JSONSerialization.data(withJSONObject: [clean], options: []) else { return "\"\"" }
        let arr = String(data: d, encoding: .utf8) ?? "[\"\"]"
        return String(arr.dropFirst().dropLast())
    }

    private func evaluate(_ js: String) {
        DispatchQueue.main.async { [weak self] in
            self?.web?.evaluateJavaScript(js, completionHandler: nil)
        }
    }

    private func send(_ obj: [String: Any]) {
        let text = json(obj).replacingOccurrences(of: "\u{2028}", with: " ").replacingOccurrences(of: "\u{2029}", with: " ")
        evaluate("window.WatrUI && window.WatrUI.onNative(\(jsQuote(text)))")
    }

    // MARK: - الشيم

    func shimSource() -> String {
        let root = docs()
        let seed: [String: Any] = [
            "prefs": UserDefaults.standard.string(forKey: "watr.ui") ?? "{}",
            "info": json(["version": "1.0.32", "code": "1032", "pkg": "com.elgonady.watr", "platform": "ios"]),
            "perm": json(["media": true, "notif": true, "allFiles": true]),
            "diag": json(diagObject()),
            "roots": json([["name": "مجلد وتر", "path": root.path]]),
            "docs": root.path,
            "browse": browseMap(),
            "state": "{}"
        ]
        let seedText = json(seed).replacingOccurrences(of: "\u{2028}", with: " ").replacingOccurrences(of: "\u{2029}", with: " ")
        return """
        (function () {
          window.__WATR = \(seedText);
          function post(fn, args) {
            try { window.webkit.messageHandlers.watr.postMessage({ fn: fn, args: args || [] }); } catch (e) { }
          }
          window.WatrNative = {
            prefsGet: function () { return window.__WATR.prefs || '{}'; },
            prefsSet: function (s) { window.__WATR.prefs = s; post('prefsSet', [s]); },
            info: function () { return window.__WATR.info || '{}'; },
            diag: function () { return window.__WATR.diag || '{}'; },
            permState: function () { return window.__WATR.perm || '{}'; },
            roots: function () { return window.__WATR.roots || '[]'; },
            browse: function (p) {
              var k = p || window.__WATR.docs;
              return window.__WATR.browse[k] || '{}';
            },
            scanAsync: function (deep) { post('scanAsync', [!!deep]); },
            loadQueue: function (j, i) { post('loadQueue', [j, i]); },
            play: function () { post('play'); },
            pause: function () { post('pause'); },
            stop: function () { post('stop'); },
            seek: function (ms) { post('seek', [ms]); },
            setSpeed: function (x) { post('setSpeed', [x]); },
            setSleepTimer: function (m) { post('setSleepTimer', [m]); },
            state: function () { return window.__WATR.state || '{}'; },
            haptic: function () { post('haptic'); },
            pickFolder: function () { post('pickFolder'); },
            openSettings: function () { post('openSettings'); },
            rotate: function () { post('rotate'); },
            pendingIntent: function () { return ''; },
            updCheck: function () { }, updDownload: function () { }, updInstall: function () { }
          };
          function b64d(s) {
            s = String(s || '').replace(/-/g, '+').replace(/_/g, '/');
            while (s.length % 4) { s += '='; }
            try {
              var bin = atob(s);
              var bytes = new Uint8Array(bin.length);
              for (var i = 0; i < bin.length; i++) { bytes[i] = bin.charCodeAt(i); }
              return new TextDecoder('utf-8').decode(bytes);
            } catch (e) { return ''; }
          }
          document.addEventListener('error', function (ev) {
            var t = ev.target;
            if (!t || !t.tagName || t.tagName !== 'VIDEO') { return; }
            var src = t.currentSrc || t.src || '';
            if (src.indexOf('watr://m/') !== 0 || t.__watrNative) { return; }
            t.__watrNative = true;
            post('videoNative', [b64d(src.slice(9))]);
          }, true);
        })();
        """
    }

    private func diagObject() -> [String: Any] {
        let files = mediaFiles(docs())
        let audio = files.filter { ($0["kind"] as? String) == "audio" }.count
        let video = files.filter { ($0["kind"] as? String) == "video" }.count
        return [
            "device": UIDevice.current.model,
            "sdk": UIDevice.current.systemVersion,
            "version": "1.0.32",
            "code": "1032",
            "perms": ["media": true, "notif": true, "allFiles": true],
            "counts": ["audio": audio, "video": video, "items": files.count],
            "store": ["folder": docs().path],
            "prefs": [:]
        ]
    }

    // MARK: - الواجهة جاهزة + فتح ملف من تطبيق تاني

    func webReady() {
        OpenIn.shared.attach(self)
    }

    /// ملف جاي من «افتح بـ» أو من شاشة المشاركة: بننسخه لمجلد وتر وبنشغّله.
    func handleOpen(_ url: URL) {
        let fm = FileManager.default
        let root = docs()
        let original = url.lastPathComponent.isEmpty ? "ملف" : url.lastPathComponent
        let base = (original as NSString).deletingPathExtension
        let ext = (original as NSString).pathExtension
        var dest = root.appendingPathComponent(original)
        var n = 1
        while fm.fileExists(atPath: dest.path) {
            let name = ext.isEmpty ? "\(base) \(n)" : "\(base) \(n).\(ext)"
            dest = root.appendingPathComponent(name)
            n += 1
        }
        let scoped = url.startAccessingSecurityScopedResource()
        let copied = (try? fm.copyItem(at: url, to: dest)) != nil
        if scoped { url.stopAccessingSecurityScopedResource() }
        guard copied else {
            send(["type": "perm"])
            return
        }
        let mediaKind = kind(dest.lastPathComponent)
        sendScan()
        send(["type": "intent", "uri": watrURL(for: dest.path), "mime": mediaKind == "video" ? "video/mp4" : "audio/mpeg"])
    }

    // MARK: - رسائل الواجهة

    func userContentController(_ c: WKUserContentController, didReceive m: WKScriptMessage) {
        guard let body = m.body as? [String: Any], let fn = body["fn"] as? String else { return }
        let args = body["args"] as? [Any] ?? []
        switch fn {
        case "scanAsync":
            sendScan()
        case "prefsSet":
            UserDefaults.standard.set(args.first as? String ?? "{}", forKey: "watr.ui")
        case "loadQueue":
            if let text = args.first as? String, let data = text.data(using: .utf8),
               let arr = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]] {
                let start = args.count > 1 ? (args[1] as? Int ?? 0) : 0
                engine.loadQueue(arr, start: start)
                send(["type": "track", "index": start])
                pushState()
            }
        case "play":
            engine.play(); pushState()
        case "pause":
            engine.pause(); pushState()
        case "stop":
            engine.stop(); pushState()
        case "seek":
            engine.seek(args.first as? Int ?? 0); pushState()
        case "setSpeed":
            engine.speed(Float((args.first as? NSNumber)?.floatValue ?? 1))
        case "setSleepTimer":
            engine.setSleep(minutes: (args.first as? NSNumber)?.intValue ?? 0)
        case "haptic":
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        case "pickFolder":
            importFiles()
        case "openSettings":
            if let u = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(u) }
        case "rotate":
            break
        case "videoNative":
            presentNativeVideo(args.first as? String ?? "")
        default:
            break
        }
    }

    /// خطة بديلة: لو <video> ما قدرش يعرض الملف (صيغة مش مدعومة في WebKit)
    /// بنفتحه بمشغّل آبل الأصلي بدل ما المستخدم يشوف شاشة سودة.
    private func presentNativeVideo(_ path: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self, FileManager.default.fileExists(atPath: path) else { return }
            let player = AVPlayer(url: URL(fileURLWithPath: path))
            let vc = AVPlayerViewController()
            vc.player = player
            vc.modalPresentationStyle = .fullScreen
            self.topController()?.present(vc, animated: true) { player.play() }
        }
    }

    private func sendScan() {
        let files = mediaFiles(docs())
        send(["type": "scan", "list": files])
        evaluate("window.__WATR && (window.__WATR.browse = \(jsQuote(json(browseMap())))); window.__WATR && (window.__WATR.diag = \(jsQuote(json(diagObject()))));")
    }

    private func pushState() {
        guard let web = web, web.url != nil else { return }
        let st = engine.state()
        let text = json(st).replacingOccurrences(of: "\u{2028}", with: " ").replacingOccurrences(of: "\u{2029}", with: " ")
        var evt = st
        evt["type"] = "state"
        let evtText = json(evt).replacingOccurrences(of: "\u{2028}", with: " ").replacingOccurrences(of: "\u{2029}", with: " ")
        evaluate("window.__WATR && (window.__WATR.state = \(jsQuote(text))); if (window.WatrUI) { window.WatrUI.onNative(\(jsQuote(evtText))); }")
    }

    // MARK: - استيراد ملفات

    private func importFiles() {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            var types: [UTType] = []
            if let t = UTType("public.audio") { types.append(t) }
            if let t = UTType("public.movie") { types.append(t) }
            if types.isEmpty { types = [UTType.item] }
            let picker = UIDocumentPickerViewController(forOpeningContentTypes: types, asCopy: true)
            picker.delegate = self
            picker.allowsMultipleSelection = true
            self.topController()?.present(picker, animated: true, completion: nil)
        }
    }

    private func topController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let window = scenes.flatMap { $0.windows }.first { $0.isKeyWindow } ?? scenes.first?.windows.first
        var top = window?.rootViewController
        while let p = top?.presentedViewController { top = p }
        return top
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        let fm = FileManager.default
        let root = docs()
        for u in urls {
            var name = u.lastPathComponent
            var dest = root.appendingPathComponent(name)
            var n = 1
            while fm.fileExists(atPath: dest.path) {
                let base = (name as NSString).deletingPathExtension
                let ext = (name as NSString).pathExtension
                name = ext.isEmpty ? "\(base) \(n)" : "\(base) \(n).\(ext)"
                dest = root.appendingPathComponent(name)
                n += 1
            }
            if u.startAccessingSecurityScopedResource() {
                try? fm.copyItem(at: u, to: dest)
                u.stopAccessingSecurityScopedResource()
            } else {
                try? fm.copyItem(at: u, to: dest)
            }
        }
        sendScan()
        send(["type": "perm"])
    }
}
