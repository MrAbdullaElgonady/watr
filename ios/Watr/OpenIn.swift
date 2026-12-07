import Foundation
import UIKit

/// بيستقبل الملفات اللي المستخدم بيفتحها بـ«افتح بـ» أو من شاشة المشاركة،
/// ويوصلها للجسر بعد ما الواجهة تكون جاهزة.
final class OpenIn {
    static let shared = OpenIn()
    private weak var bridge: Bridge?
    private var pending: URL?

    func receive(_ url: URL) {
        if let bridge = bridge {
            bridge.handleOpen(url)
        } else {
            pending = url
        }
    }

    func attach(_ bridge: Bridge) {
        self.bridge = bridge
        if let url = pending {
            pending = nil
            bridge.handleOpen(url)
        }
    }
}
