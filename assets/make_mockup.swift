// SPDX-License-Identifier: Apache-2.0
//
// Puts a 1080×2400 phone screenshot into a phone frame on Tessera's lavender background, for the
// README's top image. macOS only (AppKit); no other tools needed.
//
//   swift assets/make_mockup.swift fastlane/metadata/android/en-US/images/phoneScreenshots/1_home.png assets/mockup_home.png

import AppKit

/// Canvas size of the mockup, in pixels.
let canvas = CGSize(width: 1480, height: 2800)

/// The screen inside the frame, in top-left based pixels; it takes the screenshot at full size.
let screen = CGRect(x: 200, y: 200, width: 1080, height: 2400)

/// Width of the frame around the screen.
let bezel: CGFloat = 28

/// Corner radius of the screen; the frame's outer corners follow it at [bezel] distance.
let screenRadius: CGFloat = 109

/// Center and radius of the punch-hole camera, top-left based.
let camera = (center: CGPoint(x: 740, y: 252), radius: CGFloat(17))

/// Builds a color from a 0xRRGGBB value.
func color(_ rgb: UInt32, alpha: CGFloat = 1) -> CGColor {
    CGColor(
        srgbRed: CGFloat((rgb >> 16) & 0xFF) / 255,
        green: CGFloat((rgb >> 8) & 0xFF) / 255,
        blue: CGFloat(rgb & 0xFF) / 255,
        alpha: alpha,
    )
}

/// Converts a top-left based rectangle to Core Graphics' bottom-left based coordinates.
func flipped(_ rect: CGRect) -> CGRect {
    CGRect(x: rect.minX, y: canvas.height - rect.maxY, width: rect.width, height: rect.height)
}

let arguments = CommandLine.arguments
guard arguments.count == 3,
      let source = NSImage(contentsOfFile: arguments[1])?.cgImage(forProposedRect: nil, context: nil, hints: nil)
else {
    FileHandle.standardError.write("usage: swift make_mockup.swift <screenshot.png> <mockup.png>\n".data(using: .utf8)!)
    exit(1)
}

let context = CGContext(
    data: nil, width: Int(canvas.width), height: Int(canvas.height), bitsPerComponent: 8, bytesPerRow: 0,
    space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue,
)!

// Background: light lavender at the top to a deeper periwinkle at the bottom.
let gradient = CGGradient(colorsSpace: nil, colors: [color(0xE8ECFF), color(0xB7C2F3)] as CFArray, locations: [0, 1])!
context.drawLinearGradient(gradient, start: CGPoint(x: 0, y: canvas.height), end: .zero, options: [])

// Frame with a soft indigo shadow that falls slightly downwards.
let frame = flipped(screen.insetBy(dx: -bezel, dy: -bezel))
let framePath = CGPath(roundedRect: frame, cornerWidth: screenRadius + bezel, cornerHeight: screenRadius + bezel, transform: nil)
context.saveGState()
context.setShadow(offset: CGSize(width: 0, height: -24), blur: 70, color: color(0x1A237E, alpha: 0.35))
context.addPath(framePath)
context.setFillColor(color(0x1C1E25))
context.fillPath()
context.restoreGState()

// A lighter rim on the frame's edge.
let rimWidth: CGFloat = 3
let rim = frame.insetBy(dx: rimWidth / 2, dy: rimWidth / 2)
let rimRadius = screenRadius + bezel - rimWidth / 2
context.addPath(CGPath(roundedRect: rim, cornerWidth: rimRadius, cornerHeight: rimRadius, transform: nil))
context.setStrokeColor(color(0x4A4E5A))
context.setLineWidth(rimWidth)
context.strokePath()

// The screenshot, clipped to the screen's rounded corners.
context.saveGState()
context.addPath(CGPath(roundedRect: flipped(screen), cornerWidth: screenRadius, cornerHeight: screenRadius, transform: nil))
context.clip()
context.interpolationQuality = .high
context.draw(source, in: flipped(screen))
context.restoreGState()

// Punch-hole camera.
let hole = CGRect(
    x: camera.center.x - camera.radius, y: camera.center.y - camera.radius,
    width: camera.radius * 2, height: camera.radius * 2,
)
context.setFillColor(color(0x040405))
context.fillEllipse(in: flipped(hole))

let output = NSBitmapImageRep(cgImage: context.makeImage()!)
try! output.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: arguments[2]))
