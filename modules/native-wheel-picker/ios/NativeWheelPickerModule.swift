import ExpoModulesCore

public class NativeWheelPickerModule: Module {
    public func definition() -> ModuleDefinition {
        Name("NativeWheelPicker")

        View(WheelPickerView.self) {
            Prop("options") { (view: WheelPickerView, options: [String]) in
                view.options = options
            }

            Prop("selectedIndex") { (view: WheelPickerView, index: Int) in
                view.setSelectedIndex(index)
            }

            Prop("textColor") { (view: WheelPickerView, color: String?) in
                view.textColorHex = color
            }

            Events("onValueChange")
        }
    }
}
