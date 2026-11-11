import ExpoModulesCore
import UIKit

class WheelPickerView: ExpoView, UIPickerViewDataSource, UIPickerViewDelegate {
    let pickerView = UIPickerView()
    let onValueChange = EventDispatcher()

    private var currentSelectedIndex: Int = 0

    var textColorHex: String? {
        didSet {
            pickerView.reloadAllComponents()
        }
    }

    var options: [String] = [] {
        didSet {
            pickerView.reloadAllComponents()
            updateSelectedIndex()
        }
    }

    required init(appContext: AppContext? = nil) {
        super.init(appContext: appContext)
        pickerView.dataSource = self
        pickerView.delegate = self
        pickerView.translatesAutoresizingMaskIntoConstraints = false
        addSubview(pickerView)

        NSLayoutConstraint.activate([
            pickerView.topAnchor.constraint(equalTo: topAnchor),
            pickerView.bottomAnchor.constraint(equalTo: bottomAnchor),
            pickerView.leadingAnchor.constraint(equalTo: leadingAnchor),
            pickerView.trailingAnchor.constraint(equalTo: trailingAnchor)
        ])
    }

    func setSelectedIndex(_ index: Int) {
        currentSelectedIndex = index
        updateSelectedIndex()
    }

    private func updateSelectedIndex() {
        guard !options.isEmpty && currentSelectedIndex >= 0 && currentSelectedIndex < options.count else { return }
        let middleBlock = 8192 - (8192 % options.count)
        let targetRow = middleBlock + currentSelectedIndex
        if pickerView.selectedRow(inComponent: 0) != targetRow {
            pickerView.selectRow(targetRow, inComponent: 0, animated: false)
        }
    }

    // MARK: - UIPickerViewDataSource & Delegate

    func numberOfComponents(in pickerView: UIPickerView) -> Int {
        return 1
    }

    func pickerView(_ pickerView: UIPickerView, numberOfRowsInComponent component: Int) -> Int {
        return options.isEmpty ? 0 : 16384
    }

    func pickerView(_ pickerView: UIPickerView, rowHeightForComponent component: Int) -> CGFloat {
        return 48
    }

    func pickerView(_ pickerView: UIPickerView, viewForRow row: Int, forComponent component: Int, reusing view: UIView?) -> UIView {
        let label = (view as? UILabel) ?? UILabel()
        label.textAlignment = .center
        if !options.isEmpty {
            label.text = options[row % options.count]
        }

        let selectedRow = pickerView.selectedRow(inComponent: 0)
        let primaryColor = hexStringToUIColor(hex: textColorHex) ?? UIColor(red: 0.06, green: 0.10, blue: 0.16, alpha: 1.0)
        if row == selectedRow {
            label.font = UIFont.boldSystemFont(ofSize: 24)
            label.textColor = primaryColor
        } else {
            label.font = UIFont.systemFont(ofSize: 18)
            label.textColor = primaryColor.withAlphaComponent(0.4)
        }
        return label
    }

    func pickerView(_ pickerView: UIPickerView, didSelectRow row: Int, inComponent component: Int) {
        guard !options.isEmpty else { return }
        pickerView.reloadAllComponents()
        let selectedIndex = row % options.count
        currentSelectedIndex = selectedIndex
        onValueChange(["selectedIndex": selectedIndex])
    }

    private func hexStringToUIColor(hex: String?) -> UIColor? {
        guard let hex = hex else { return nil }
        var cString: String = hex.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if cString.hasPrefix("#") {
            cString.remove(at: cString.startIndex)
        }
        if cString.count != 6 {
            return nil
        }
        var rgbValue: UInt64 = 0
        Scanner(string: cString).scanHexInt64(&rgbValue)
        return UIColor(
            red: CGFloat((rgbValue & 0xFF0000) >> 16) / 255.0,
            green: CGFloat((rgbValue & 0x00FF00) >> 8) / 255.0,
            blue: CGFloat(rgbValue & 0x0000FF) / 255.0,
            alpha: CGFloat(1.0)
        )
    }
}
