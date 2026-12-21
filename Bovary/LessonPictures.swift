import SwiftUI
import UIKit

/// Where the pictures of the lessons come from. A picture shipped with the app
/// is read from the app; any other is fetched once from the storage, kept on
/// the device, and read from there afterwards.
enum LessonPictures {
    private static let base = URL(string: "https://ybufanypeamzxnsqsvzf.supabase.co/storage/v1/object/public/lessons/")!
    private static let memory = NSCache<NSString, UIImage>()

    private static let folder: URL = {
        let caches = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        let folder = caches.appendingPathComponent("LessonPictures", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }()

    /// A name is a file name of ours: letters, digits, "_" and "-", nothing that walks a path.
    private static func safe(_ name: String) -> Bool {
        !name.isEmpty && name.unicodeScalars.allSatisfy {
            ($0.isASCII && CharacterSet.alphanumerics.contains($0)) || $0 == "_" || $0 == "-"
        }
    }

    private static func file(_ name: String) -> URL {
        folder.appendingPathComponent(name + ".jpg")
    }

    /// The picture if it is already on the device, without waiting.
    static func ready(_ name: String) -> UIImage? {
        guard safe(name) else { return nil }
        if let kept = memory.object(forKey: name as NSString) { return kept }
        if let shipped = UIImage(named: name) { return shipped }
        if let data = try? Data(contentsOf: file(name)), let image = UIImage(data: data) {
            memory.setObject(image, forKey: name as NSString)
            return image
        }
        return nil
    }

    /// The picture, fetched and kept if the device does not have it yet.
    static func load(_ name: String) async -> UIImage? {
        if let image = ready(name) { return image }
        guard safe(name) else { return nil }
        do {
            let (data, response) = try await URLSession.shared.data(from: base.appendingPathComponent(name + ".jpg"))
            guard (response as? HTTPURLResponse)?.statusCode == 200, let image = UIImage(data: data) else { return nil }
            try? data.write(to: file(name), options: .atomic)
            memory.setObject(image, forKey: name as NSString)
            return image
        } catch {
            return nil
        }
    }

    /// Fetches the pictures of a lesson ahead, so they are there when it is read.
    /// Fetches pictures ahead of the moment they are shown, so none is waited for.
    static func warm(_ names: [String]) {
        let missing = names.filter { ready($0) == nil }
        guard !missing.isEmpty else { return }
        Task.detached(priority: .userInitiated) {
            await withTaskGroup(of: Void.self) { group in
                for name in missing { group.addTask { _ = await load(name) } }
            }
        }
    }

    static func prepare(_ lesson: Lesson) {
        let names = lesson.steps.compactMap(\.asset).filter { ready($0) == nil }
        guard !names.isEmpty else { return }
        Task.detached(priority: .utility) {
            for name in names { _ = await load(name) }
        }
    }
}

/// A picture of a lesson: there at once when the device has it, otherwise a
/// quiet ground until it arrives. `fill` covers the frame, as on a feed card;
/// otherwise the picture is shown whole.
struct LessonPicture: View {
    let name: String
    var fill = false
    @State private var image: UIImage?

    init(name: String, fill: Bool = false) {
        self.name = name
        self.fill = fill
        _image = State(initialValue: LessonPictures.ready(name))
    }

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .aspectRatio(contentMode: fill ? .fill : .fit)
            } else if fill {
                Color.black
            } else {
                Color.black.opacity(0.06)
                    .aspectRatio(4 / 3, contentMode: .fit)
            }
        }
        .task(id: name) {
            if image == nil { image = await LessonPictures.load(name) }
        }
    }
}
