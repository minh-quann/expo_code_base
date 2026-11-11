import ExpoModulesCore

public class CustomInlinePdfModule: Module {
    public func definition() -> ModuleDefinition {
        Name("CustomInlinePdf")

        View(CustomInlinePdfView.self) {
            Prop("source") { (view: CustomInlinePdfView, source: String) in
                view.sourceUrl = source
            }

            Prop("maxScale") { (view: CustomInlinePdfView, maxScale: Double?) in
                if let maxScale = maxScale {
                    view.maxScale = maxScale
                }
            }

            Events("onLoadProgress", "onLoadComplete", "onError", "onPageSingleTap")
        }
    }
}
