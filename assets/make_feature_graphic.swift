// SPDX-License-Identifier: Apache-2.0
//
// Draws the store's feature graphic (1024×500, shown as a banner above the app's page in F-Droid
// clients): the app icon, the name and a tagline on the left, the phone mockup from
// make_mockup.swift on the right, running off the bottom edge. macOS only (AppKit, Core Text).
//
//   swift assets/make_feature_graphic.swift assets/mockup_home.png \
//     fastlane/metadata/android/en-US/images/featureGraphic.png [RobotoFlex.ttf]
//
// The font defaults to the Roboto Flex (SIL Open Font License) that ships with Android Studio.

import AppKit
import CoreText

/// Canvas size of the feature graphic, in pixels.
let canvas = CGSize(width: 1024, height: 500)

/// The phone frame inside mockup_home.png (top-left based pixels) and its corner radius, as
/// make_mockup.swift draws it: the 1080×2400 screen at (200, 200) plus a 28 px bezel.
let mockupFrame = CGRect(x: 172, y: 172, width: 1136, height: 2456)
let mockupFrameRadius: CGFloat = 137

/// Scale of the mockup and where its frame's top-left corner lands on the canvas.
let phoneScale: CGFloat = 0.36
let phoneOrigin = CGPoint(x: 548, y: 58)

/// The app icon's squircle: its size and top-left corner on the canvas.
let iconSize: CGFloat = 104
let iconOrigin = CGPoint(x: 92, y: 112)

/// Left edge and baselines of the two lines of text (top-left based).
let textX: CGFloat = 92
let titleBaseline: CGFloat = 318
let taglineBaseline: CGFloat = 368

/// The launcher icon's foreground (a squircle in a 108×108 viewport) and its color.
let iconVector = "app/src/main/res/drawable/ic_launcher_foreground.xml"

/// Builds a color from a 0xRRGGBB value.
func color(_ rgb: UInt32, alpha: CGFloat = 1) -> CGColor {
    CGColor(
        srgbRed: CGFloat((rgb >> 16) & 0xFF) / 255,
        green: CGFloat((rgb >> 8) & 0xFF) / 255,
        blue: CGFloat(rgb & 0xFF) / 255,
        alpha: alpha,
    )
}

/// Converts a top-left based y coordinate to Core Graphics' bottom-left based one.
func flippedY(_ y: CGFloat) -> CGFloat { canvas.height - y }

/// Reads the launcher icon's path ("M x,y L x,y … Z", absolute moves and lines only) and fits it
/// into a [size] square at top-left based [origin], cropping the viewport to the shape's bounds.
func iconPath(size: CGFloat, origin: CGPoint) -> CGPath {
    let xml = try! String(contentsOfFile: iconVector, encoding: .utf8)
    let data = xml.components(separatedBy: "android:pathData=\"")[1].components(separatedBy: "\"")[0]
    let numbers = data.split(whereSeparator: { !"0123456789.-".contains($0) }).compactMap { Double($0) }
    let points = stride(from: 0, to: numbers.count - 1, by: 2).map { CGPoint(x: numbers[$0], y: numbers[$0 + 1]) }
    let bounds = points.reduce(CGRect.null) { $0.union(CGRect(origin: $1, size: .zero)) }
    let scale = size / max(bounds.width, bounds.height)
    let path = CGMutablePath()
    for (index, point) in points.enumerated() {
        let mapped = CGPoint(
            x: origin.x + (point.x - bounds.minX) * scale,
            y: flippedY(origin.y + (point.y - bounds.minY) * scale),
        )
        if index == 0 { path.move(to: mapped) } else { path.addLine(to: mapped) }
    }
    path.closeSubpath()
    return path
}

/// Loads the variable font at [url] at [size] points and weight [weight] (its "wght" axis).
func font(_ url: URL, size: CGFloat, weight: CGFloat) -> CTFont {
    let descriptors = CTFontManagerCreateFontDescriptorsFromURL(url as CFURL) as! [CTFontDescriptor]
    let weightAxis = 0x7767_6874 // "wght"
    let attributes = [kCTFontVariationAttribute: [weightAxis: weight]] as CFDictionary
    let descriptor = CTFontDescriptorCreateCopyWithAttributes(descriptors[0], attributes)
    return CTFontCreateWithFontDescriptor(descriptor, size, nil)
}

/// Draws [text] in [font] and [fill] with its baseline at top-left based ([x], [baseline]).
func drawText(_ text: String, font: CTFont, fill: CGColor, x: CGFloat, baseline: CGFloat, in context: CGContext) {
    let attributed = NSAttributedString(
        string: text,
        attributes: [NSAttributedString.Key(kCTFontAttributeName as String): font, .foregroundColor: NSColor(cgColor: fill)!],
    )
    let line = CTLineCreateWithAttributedString(attributed)
    context.textPosition = CGPoint(x: x, y: flippedY(baseline))
    CTLineDraw(line, context)
}

let arguments = CommandLine.arguments
let defaultFont = "/Applications/Android Studio.app/Contents/plugins/design-tools/resources/layoutlib/data/fonts/RobotoFlex-Regular.ttf"
guard arguments.count == 3 || arguments.count == 4,
      let mockup = NSImage(contentsOfFile: arguments[1])?.cgImage(forProposedRect: nil, context: nil, hints: nil)
else {
    FileHandle.standardError.write("usage: swift make_feature_graphic.swift <mockup.png> <featureGraphic.png> [font.ttf]\n".data(using: .utf8)!)
    exit(1)
}
let fontURL = URL(fileURLWithPath: arguments.count == 4 ? arguments[3] : defaultFont)

let context = CGContext(
    data: nil, width: Int(canvas.width), height: Int(canvas.height), bitsPerComponent: 8, bytesPerRow: 0,
    space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue,
)!

// Background: the icon's lavender at the top left to the mockup's periwinkle at the bottom right.
let gradient = CGGradient(colorsSpace: nil, colors: [color(0xE3E7FF), color(0xBCC6F3)] as CFArray, locations: [0, 1])!
context.drawLinearGradient(gradient, start: CGPoint(x: 0, y: canvas.height), end: CGPoint(x: canvas.width, y: 0), options: [])

// The phone: the mockup's frame, scaled and clipped, with a soft shadow; it runs off the bottom.
let frame = CGRect(
    x: phoneOrigin.x, y: flippedY(phoneOrigin.y + mockupFrame.height * phoneScale),
    width: mockupFrame.width * phoneScale, height: mockupFrame.height * phoneScale,
)
let frameRadius = mockupFrameRadius * phoneScale
let framePath = CGPath(roundedRect: frame, cornerWidth: frameRadius, cornerHeight: frameRadius, transform: nil)
context.saveGState()
context.setShadow(offset: CGSize(width: 0, height: -10), blur: 32, color: color(0x1A237E, alpha: 0.30))
context.addPath(framePath)
context.setFillColor(color(0x1C1E25))
context.fillPath()
context.restoreGState()
context.saveGState()
context.addPath(framePath)
context.clip()
context.interpolationQuality = .high
let mockupSize = CGSize(width: CGFloat(mockup.width) * phoneScale, height: CGFloat(mockup.height) * phoneScale)
let mockupTopLeft = CGPoint(x: phoneOrigin.x - mockupFrame.minX * phoneScale, y: phoneOrigin.y - mockupFrame.minY * phoneScale)
context.draw(mockup, in: CGRect(x: mockupTopLeft.x, y: flippedY(mockupTopLeft.y + mockupSize.height), width: mockupSize.width, height: mockupSize.height))
context.restoreGState()

// The app icon's squircle, then the name and the tagline.
context.addPath(iconPath(size: iconSize, origin: iconOrigin))
context.setFillColor(color(0x2F3E9E))
context.fillPath()
drawText("Tessera", font: font(fontURL, size: 84, weight: 640), fill: color(0x1F2A78), x: textX - 4, baseline: titleBaseline, in: context)
drawText("Live tiles in Material You", font: font(fontURL, size: 32, weight: 420), fill: color(0x3B4370), x: textX, baseline: taglineBaseline, in: context)

let output = NSBitmapImageRep(cgImage: context.makeImage()!)
try! output.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: arguments[2]))
