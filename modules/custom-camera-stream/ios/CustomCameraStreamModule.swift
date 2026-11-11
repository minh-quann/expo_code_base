import ExpoModulesCore

public class CustomCameraStreamModule: Module {
    public func definition() -> ModuleDefinition {
        Name("CustomCameraStream")

        View(CustomCameraStreamView.self) {
            Prop("url") { (view: CustomCameraStreamView, url: String) in
                view.setUrl(url)
            }

            Prop("isMuted") { (view: CustomCameraStreamView, isMuted: Bool?) in
                view.setMuted(isMuted ?? true)
            }

            Prop("resizeMode") { (view: CustomCameraStreamView, resizeMode: String?) in
                view.setResizeMode(resizeMode ?? "cover")
            }

            Prop("paused") { (view: CustomCameraStreamView, paused: Bool?) in
                view.setPaused(paused ?? false)
            }

            Events(
                "onConnected",
                "onDisconnected",
                "onError",
                "onFirstFrameRendered",
                "onVideoDimensionsChanged"
            )
        }
    }
}
