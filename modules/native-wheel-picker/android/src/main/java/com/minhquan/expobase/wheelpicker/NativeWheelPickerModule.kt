package com.minhquan.expobase.wheelpicker

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class NativeWheelPickerModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("NativeWheelPicker")

        View(WheelPickerView::class) {
            Prop("options") { view: WheelPickerView, options: List<String> ->
                view.setOptions(options)
            }

            Prop("selectedIndex") { view: WheelPickerView, index: Int ->
                view.setSelectedIndex(index)
            }

            Prop("textColor") { view: WheelPickerView, colorStr: String ->
                view.setTextColor(colorStr)
            }

            Events("onValueChange")
        }
    }
}
