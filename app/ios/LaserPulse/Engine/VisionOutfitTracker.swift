import Foundation
import Vision
import CoreVideo
import ImageIO
import UIKit

/// محرك Vision المحلي على iOS لرصد الأشخاص الحقيقيين (الجسم والرأس) واستخراج بصمة الملابس والوجه بدقة،
/// بالإضافة لاكتشاف الحجب خلف الحواجز المادية القريبة مثل الجدار أو الأثاث.
enum VisionOutfitTracker {

    struct NormalizedRegion {
        let left: Float
        let top: Float
        let right: Float
        let bottom: Float
    }

    static func cgOrientation(for deviceOrientation: UIInterfaceOrientation, isFrontCamera: Bool) -> CGImagePropertyOrientation {
        switch deviceOrientation {
        case .landscapeLeft:
            return isFrontCamera ? .downMirrored : .down
        case .landscapeRight:
            return isFrontCamera ? .upMirrored : .up
        case .portraitUpsideDown:
            return isFrontCamera ? .rightMirrored : .left
        default:
            return isFrontCamera ? .leftMirrored : .right
        }
    }

    /// يحلل إطار الكاميرا (ARKit أو AVCapture) ويرجع نتيجة قفل الشخص + بصمة الملابس (مع الوجه اختيارياً).
    static func analyzeFrame(
        pixelBuffer: CVPixelBuffer,
        orientation: CGImagePropertyOrientation,
        includeFace: Bool = true,
        isCaptureModal: Bool = false
    ) -> (sight: PersonSightResult, poseLocked: Bool) {
        let handler = VNImageRequestHandler(cvPixelBuffer: pixelBuffer, orientation: orientation, options: [:])
        let request = VNDetectHumanBodyPoseRequest()
        try? handler.perform([request])

        let observations = request.results ?? []
        let centerBlocked = isCenterPatchUniformObstruction(pixelBuffer: pixelBuffer, orientation: orientation)

        if let bestObs = selectClosestCenterPerson(observations) {
            let sight = evaluateBodyPose(
                obs: bestObs,
                pixelBuffer: pixelBuffer,
                orientation: orientation,
                includeFace: includeFace,
                centerUniformBlocked: centerBlocked
            )
            return (sight, true)
        }

        // في نافذة التصوير المسبق (خصوصاً وضع الملابس فقط عن قرب) نأخذ عينة من إطار الملابس المركزي
        if isCaptureModal {
            let fallbackTorso = includeFace
                ? NormalizedRegion(left: 0.32, top: 0.50, right: 0.68, bottom: 0.86)
                : NormalizedRegion(left: 0.24, top: 0.22, right: 0.76, bottom: 0.80)
            let fallbackHead = NormalizedRegion(left: 0.36, top: 0.14, right: 0.64, bottom: 0.44)
            let sig = extractSignature(
                pixelBuffer: pixelBuffer,
                orientation: orientation,
                headRegion: fallbackHead,
                torsoRegion: fallbackTorso,
                includeFace: includeFace
            )
            let result = PersonSightResult(
                status: .noTarget,
                hasBox: false,
                visibilityScore: 0,
                liveOutfitSigCompact: sig?.toCompactString() ?? ""
            )
            return (result, false)
        }

        return (PersonSightResult(status: .noTarget), false)
    }

    private static func selectClosestCenterPerson(_ observations: [VNHumanBodyPoseObservation]) -> VNHumanBodyPoseObservation? {
        guard !observations.isEmpty else { return nil }
        return observations.min { a, b in
            distToCenter(a) < distToCenter(b)
        }
    }

    private static func distToCenter(_ obs: VNHumanBodyPoseObservation) -> Float {
        let pts = (try? obs.recognizedPoints(.torso)) ?? [:]
        let valid = pts.values.filter { $0.confidence >= 0.25 }
        guard !valid.isEmpty else { return 999 }
        let cx = Float(valid.map { $0.location.x }.reduce(0, +)) / Float(valid.count)
        let cy = Float(valid.map { 1.0 - $0.location.y }.reduce(0, +)) / Float(valid.count)
        let dx = cx - 0.5
        let dy = cy - 0.5
        return dx * dx + dy * dy
    }

    private static func evaluateBodyPose(
        obs: VNHumanBodyPoseObservation,
        pixelBuffer: CVPixelBuffer,
        orientation: CGImagePropertyOrientation,
        includeFace: Bool,
        centerUniformBlocked: Bool
    ) -> PersonSightResult {
        func pt(_ joint: VNHumanBodyPoseObservation.JointName, minConf: Float = 0.28) -> (x: Float, y: Float, conf: Float)? {
            guard let p = try? obs.recognizedPoint(joint), p.confidence >= minConf else { return nil }
            // تحويل إحداثيات Vision (أسفل-يسار) إلى SwiftUI المعيارية (أعلى-يسار)
            let nx = min(1, max(0, Float(p.location.x)))
            let ny = min(1, max(0, Float(1.0 - p.location.y)))
            return (nx, ny, p.confidence)
        }

        let nose = pt(.nose, minConf: 0.24)
        let neck = pt(.neck, minConf: 0.24)
        let lSh = pt(.leftShoulder, minConf: 0.28)
        let rSh = pt(.rightShoulder, minConf: 0.28)
        let lHip = pt(.leftHip, minConf: 0.22)
        let rHip = pt(.rightHip, minConf: 0.22)

        let upperPoints = [nose, neck, lSh, rSh, lHip, rHip].compactMap { $0 }
        guard !upperPoints.isEmpty else { return PersonSightResult(status: .noTarget) }

        let headVis = max(nose?.conf ?? 0, neck?.conf ?? 0)
        let shoulderConfs = [lSh?.conf, rSh?.conf].compactMap { $0 }
        let shoulderVis: Float = shoulderConfs.isEmpty ? 0 : (shoulderConfs.reduce(0, +) / Float(shoulderConfs.count))
        let hipConfs = [lHip?.conf, rHip?.conf].compactMap { $0 }
        let hipVis: Float = hipConfs.isEmpty ? 0 : (hipConfs.reduce(0, +) / Float(hipConfs.count))

        let shoulderWidth: Float
        if let l = lSh, let r = rSh {
            shoulderWidth = max(0.08, abs(l.x - r.x))
        } else {
            shoulderWidth = 0.14
        }

        let minX = max(0, (upperPoints.map { $0.x }.min() ?? 0.35) - shoulderWidth * 0.32)
        let maxX = min(1, (upperPoints.map { $0.x }.max() ?? 0.65) + shoulderWidth * 0.32)
        let headTopY = max(0, (nose?.y ?? neck?.y ?? upperPoints.map { $0.y }.min() ?? 0.25) - shoulderWidth * 0.55)
        let shYs = [lSh?.y, rSh?.y, neck?.y].compactMap { $0 }
        let shoulderY = shYs.isEmpty ? min(1, headTopY + shoulderWidth * 0.85) : (shYs.reduce(0, +) / Float(shYs.count))
        let hipYs = [lHip?.y, rHip?.y].compactMap { $0 }
        let bodyBottomY = min(1, max(shoulderY, hipYs.max() ?? (shoulderY + shoulderWidth * 1.45)))

        let centerX = ([lSh?.x, rSh?.x, neck?.x, nose?.x].compactMap { $0 }.reduce(0, +)) / Float(max(1, [lSh?.x, rSh?.x, neck?.x, nose?.x].compactMap { $0 }.count))
        let torsoHalfW = min(0.22, max(0.05, shoulderWidth * 0.30))
        let torsoTop = min(0.90, max(0.05, shoulderY + shoulderWidth * 0.14))
        let torsoBottom = min(0.98, max(min(0.96, torsoTop + 0.06), min(bodyBottomY, shoulderY + shoulderWidth * 1.15)))
        let torsoRegion = NormalizedRegion(
            left: max(0.02, centerX - torsoHalfW),
            top: torsoTop,
            right: min(0.98, centerX + torsoHalfW),
            bottom: torsoBottom
        )

        let headCx = nose?.x ?? neck?.x ?? centerX
        let headCy = nose?.y ?? max(0.08, shoulderY - shoulderWidth * 0.55)
        let headHalf = min(0.16, max(0.04, shoulderWidth * 0.32))
        let headRegion = NormalizedRegion(
            left: max(0.02, headCx - headHalf),
            top: max(0.02, headCy - headHalf * 0.95),
            right: min(0.98, headCx + headHalf),
            bottom: min(0.96, headCy + headHalf * 0.90)
        )

        let liveSig = extractSignature(
            pixelBuffer: pixelBuffer,
            orientation: orientation,
            headRegion: headRegion,
            torsoRegion: torsoRegion,
            includeFace: includeFace
        )?.toCompactString() ?? ""

        let rx: Float = 0.5
        let ry: Float = 0.5
        let padX = min(0.08, max(0.03, shoulderWidth * 0.25))
        let inHoriz = rx >= (minX - padX) && rx <= (maxX + padX)
        let inHead = inHoriz && ry >= (headTopY - 0.04) && ry <= (shoulderY - 0.01)
        let inTorso = inHoriz && ry >= (shoulderY - 0.03) && ry <= (bodyBottomY + 0.05)

        if centerUniformBlocked && (inHead || inTorso || headVis >= 0.45) {
            return PersonSightResult(
                status: .blockedCover,
                boxLeftNorm: minX, boxTopNorm: headTopY, boxRightNorm: maxX, boxBottomNorm: bodyBottomY,
                hasBox: true, isHeadshot: false, visibilityScore: shoulderVis, liveOutfitSigCompact: liveSig
            )
        }

        if inHead {
            let clear = headVis >= 0.45
            return PersonSightResult(
                status: clear ? .headLocked : .blockedCover,
                boxLeftNorm: minX, boxTopNorm: headTopY, boxRightNorm: maxX, boxBottomNorm: bodyBottomY,
                hasBox: true, isHeadshot: clear, visibilityScore: headVis, liveOutfitSigCompact: liveSig
            )
        }

        if inTorso {
            let clear = shoulderVis >= 0.42 && (hipVis >= 0.25 || ry <= shoulderY + shoulderWidth * 0.95)
            return PersonSightResult(
                status: clear ? .bodyLocked : .blockedCover,
                boxLeftNorm: minX, boxTopNorm: headTopY, boxRightNorm: maxX, boxBottomNorm: bodyBottomY,
                hasBox: true, isHeadshot: false, visibilityScore: shoulderVis, liveOutfitSigCompact: liveSig
            )
        }

        return PersonSightResult(
            status: .noTarget,
            boxLeftNorm: minX, boxTopNorm: headTopY, boxRightNorm: maxX, boxBottomNorm: bodyBottomY,
            hasBox: headVis >= 0.45 || shoulderVis >= 0.45,
            isHeadshot: false,
            visibilityScore: max(headVis, shoulderVis),
            liveOutfitSigCompact: liveSig
        )
    }

    static func extractSignature(
        pixelBuffer: CVPixelBuffer,
        orientation: CGImagePropertyOrientation,
        headRegion: NormalizedRegion,
        torsoRegion: NormalizedRegion,
        includeFace: Bool
    ) -> OutfitSignature? {
        CVPixelBufferLockBaseAddress(pixelBuffer, .readOnly)
        defer { CVPixelBufferUnlockBaseAddress(pixelBuffer, .readOnly) }

        let planeCount = CVPixelBufferGetPlaneCount(pixelBuffer)
        guard planeCount >= 2 else { return nil }
        guard let yBase = CVPixelBufferGetBaseAddressOfPlane(pixelBuffer, 0)?.assumingMemoryBound(to: UInt8.self),
              let uvBase = CVPixelBufferGetBaseAddressOfPlane(pixelBuffer, 1)?.assumingMemoryBound(to: UInt8.self) else {
            return nil
        }

        let w = CVPixelBufferGetWidthOfPlane(pixelBuffer, 0)
        let h = CVPixelBufferGetHeightOfPlane(pixelBuffer, 0)
        let uvW = CVPixelBufferGetWidthOfPlane(pixelBuffer, 1)
        let uvH = CVPixelBufferGetHeightOfPlane(pixelBuffer, 1)
        let yStride = CVPixelBufferGetBytesPerRowOfPlane(pixelBuffer, 0)
        let uvStride = CVPixelBufferGetBytesPerRowOfPlane(pixelBuffer, 1)
        guard w >= 24, h >= 24, uvW > 0, uvH > 0 else { return nil }

        func sampleRgb(nx: Float, ny: Float) -> (r: Float, g: Float, b: Float)? {
            let (bxNorm, byNorm) = mapNormalizedToBuffer(nx: nx, ny: ny, orientation: orientation)
            let bx = min(w - 1, max(0, Int(bxNorm * Float(w))))
            let by = min(h - 1, max(0, Int(byNorm * Float(h))))
            let ux = min(uvW - 1, max(0, bx / 2))
            let uy = min(uvH - 1, max(0, by / 2))

            let yy = Float(yBase[by * yStride + bx])
            let cb = Float(uvBase[uy * uvStride + ux * 2]) - 128.0
            let cr = Float(uvBase[uy * uvStride + ux * 2 + 1]) - 128.0

            let r = min(1, max(0, (yy + 1.402 * cr) / 255.0))
            let g = min(1, max(0, (yy - 0.344 * cb - 0.714 * cr) / 255.0))
            let b = min(1, max(0, (yy + 1.772 * cb) / 255.0))
            return (r, g, b)
        }

        func rgbToHsv(_ r: Float, _ g: Float, _ b: Float) -> (h: Float, s: Float, v: Float) {
            let maxC = max(r, max(g, b))
            let minC = min(r, min(g, b))
            let delta = maxC - minC
            let sat: Float = maxC > 1e-4 ? delta / maxC : 0
            var hue: Float = 0
            if delta >= 1e-4 {
                if maxC == r {
                    hue = 60.0 * (((g - b) / delta).truncatingRemainder(dividingBy: 6.0))
                } else if maxC == g {
                    hue = 60.0 * (((b - r) / delta) + 2.0)
                } else {
                    hue = 60.0 * (((r - g) / delta) + 4.0)
                }
                if hue < 0 { hue += 360.0 }
            }
            return (hue, sat, maxC)
        }

        var upperBins = [Float](repeating: 0, count: OutfitSignature.binCount)
        var lowerBins = [Float](repeating: 0, count: OutfitSignature.binCount)
        var upperSatSum: Float = 0
        var upperValSum: Float = 0
        var upperWeightSum: Float = 0
        var lowerSatSum: Float = 0
        var lowerValSum: Float = 0
        var lowerWeightSum: Float = 0
        var neutralWeightSum: Float = 0
        var totalWeightSum: Float = 0
        var valMeanSum: Float = 0
        var valSqSum: Float = 0

        let gridN = 12
        let stepX = (torsoRegion.right - torsoRegion.left) / Float(gridN)
        let stepY = (torsoRegion.bottom - torsoRegion.top) / Float(gridN)
        let midY = (torsoRegion.top + torsoRegion.bottom) * 0.5

        for iy in 0..<gridN {
            let ny = torsoRegion.top + (Float(iy) + 0.5) * stepY
            let normYRel = ((Float(iy) + 0.5) / Float(gridN)) - 0.5
            let isUpper = ny < midY
            for ix in 0..<gridN {
                let nx = torsoRegion.left + (Float(ix) + 0.5) * stepX
                let normXRel = ((Float(ix) + 0.5) / Float(gridN)) - 0.5
                let dist2 = normXRel * normXRel + normYRel * normYRel
                let spatialWeight = min(1.0, max(0.30, 1.0 - dist2 * 1.4))

                guard let rgb = sampleRgb(nx: nx, ny: ny) else { continue }
                let hsv = rgbToHsv(rgb.r, rgb.g, rgb.b)
                let pos = min(Float(OutfitSignature.binCount), max(0, hsv.h / 30.0))
                let b0 = Int(pos) % OutfitSignature.binCount
                let b1 = (b0 + 1) % OutfitSignature.binCount
                let frac = min(1, max(0, pos - Float(Int(pos))))
                let chromaticWeight: Float = hsv.v < 0.14 ? 0.04 : (0.06 + hsv.s * hsv.s * 0.94)
                let binW = spatialWeight * chromaticWeight

                if isUpper {
                    upperBins[b0] += binW * (1.0 - frac)
                    upperBins[b1] += binW * frac
                    upperSatSum += hsv.s * spatialWeight
                    upperValSum += hsv.v * spatialWeight
                    upperWeightSum += spatialWeight
                } else {
                    lowerBins[b0] += binW * (1.0 - frac)
                    lowerBins[b1] += binW * frac
                    lowerSatSum += hsv.s * spatialWeight
                    lowerValSum += hsv.v * spatialWeight
                    lowerWeightSum += spatialWeight
                }

                if hsv.s < 0.22 { neutralWeightSum += spatialWeight }
                valMeanSum += hsv.v * spatialWeight
                valSqSum += hsv.v * hsv.v * spatialWeight
                totalWeightSum += spatialWeight
            }
        }

        guard totalWeightSum > 1e-4, upperWeightSum > 1e-4, lowerWeightSum > 1e-4 else { return nil }
        let uBinTotal = max(1e-4, upperBins.reduce(0, +))
        let lBinTotal = max(1e-4, lowerBins.reduce(0, +))
        let normUpper = upperBins.map { $0 / uBinTotal }
        let normLower = lowerBins.map { $0 / lBinTotal }
        let mergedBins = (0..<OutfitSignature.binCount).map { (normUpper[$0] + normLower[$0]) * 0.5 }

        let uSat = min(1, max(0, upperSatSum / upperWeightSum))
        let uVal = min(1, max(0, upperValSum / upperWeightSum))
        let lSat = min(1, max(0, lowerSatSum / lowerWeightSum))
        let lVal = min(1, max(0, lowerValSum / lowerWeightSum))
        let meanVal = valMeanSum / totalWeightSum
        let variance = max(0, (valSqSum / totalWeightSum) - meanVal * meanVal)
        let valContrast = min(1, max(0, sqrt(variance)))
        let neutralRatio = min(1, max(0, neutralWeightSum / totalWeightSum))

        var fHue: Float = -1
        var fSat: Float = -1
        var fVal: Float = -1

        if includeFace {
            var cosSum: Float = 0
            var sinSum: Float = 0
            var fSatSum: Float = 0
            var fValSum: Float = 0
            var fWeightSum: Float = 0
            let hGrid = 5
            let hStepX = (headRegion.right - headRegion.left) / Float(hGrid)
            let hStepY = (headRegion.bottom - headRegion.top) / Float(hGrid)
            for iy in 0..<hGrid {
                let ny = headRegion.top + (Float(iy) + 0.5) * hStepY
                let relY = ((Float(iy) + 0.5) / Float(hGrid)) - 0.5
                for ix in 0..<hGrid {
                    let nx = headRegion.left + (Float(ix) + 0.5) * hStepX
                    let relX = ((Float(ix) + 0.5) / Float(hGrid)) - 0.5
                    let fw = min(1.0, max(0.25, 1.0 - (relX * relX + relY * relY) * 1.8))
                    guard let rgb = sampleRgb(nx: nx, ny: ny) else { continue }
                    let hsv = rgbToHsv(rgb.r, rgb.g, rgb.b)
                    let rad = hsv.h * Float.pi / 180.0
                    cosSum += cosf(rad) * fw
                    sinSum += sinf(rad) * fw
                    fSatSum += hsv.s * fw
                    fValSum += hsv.v * fw
                    fWeightSum += fw
                }
            }
            if fWeightSum > 1e-4 {
                var deg = atan2f(sinSum, cosSum) * 180.0 / Float.pi
                if deg < 0 { deg += 360.0 }
                fHue = deg
                fSat = min(1, max(0, fSatSum / fWeightSum))
                fVal = min(1, max(0, fValSum / fWeightSum))
            }
        }

        return OutfitSignature(
            hueBins: mergedBins,
            avgSat: min(1, max(0, (uSat + lSat) * 0.5)),
            avgVal: min(1, max(0, (uVal + lVal) * 0.5)),
            faceHue: fHue,
            faceSat: fSat,
            faceVal: fVal,
            upperHueBins: normUpper,
            upperSat: uSat,
            upperVal: uVal,
            lowerHueBins: normLower,
            lowerSat: lSat,
            lowerVal: lVal,
            neutralRatio: neutralRatio,
            valContrast: valContrast
        )
    }

    private static func isCenterPatchUniformObstruction(
        pixelBuffer: CVPixelBuffer,
        orientation: CGImagePropertyOrientation
    ) -> Bool {
        CVPixelBufferLockBaseAddress(pixelBuffer, .readOnly)
        defer { CVPixelBufferUnlockBaseAddress(pixelBuffer, .readOnly) }
        guard let yBase = CVPixelBufferGetBaseAddressOfPlane(pixelBuffer, 0)?.assumingMemoryBound(to: UInt8.self) else {
            return false
        }
        let w = CVPixelBufferGetWidthOfPlane(pixelBuffer, 0)
        let h = CVPixelBufferGetHeightOfPlane(pixelBuffer, 0)
        let yStride = CVPixelBufferGetBytesPerRowOfPlane(pixelBuffer, 0)
        guard w >= 24, h >= 24 else { return false }

        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for iy in 0..<8 {
            let ny: Float = 0.40 + Float(iy) * 0.02
            for ix in 0..<8 {
                let nx: Float = 0.42 + Float(ix) * 0.02
                let (bxN, byN) = mapNormalizedToBuffer(nx: nx, ny: ny, orientation: orientation)
                let bx = min(w - 1, max(0, Int(bxN * Float(w))))
                let by = min(h - 1, max(0, Int(byN * Float(h))))
                let luma = Double(yBase[by * yStride + bx])
                sum += luma
                sumSq += luma * luma
                count += 1
            }
        }
        guard count >= 10 else { return false }
        let mean = sum / Double(count)
        let variance = (sumSq / Double(count)) - (mean * mean)
        return variance < 90.0 || mean < 24.0
    }

    private static func mapNormalizedToBuffer(nx: Float, ny: Float, orientation: CGImagePropertyOrientation) -> (Float, Float) {
        switch orientation {
        case .upMirrored:
            return (1.0 - nx, ny)
        case .down:
            return (1.0 - nx, 1.0 - ny)
        case .downMirrored:
            return (nx, 1.0 - ny)
        case .right:
            return (ny, 1.0 - nx)
        case .left:
            return (1.0 - ny, nx)
        case .leftMirrored:
            return (ny, nx)
        case .rightMirrored:
            return (1.0 - ny, 1.0 - nx)
        default:
            return (nx, ny)
        }
    }
}
