import SwiftUI
import AVFoundation
import UIKit

/// نافذة التصوير المسبق قبل بدء المعركة على آيفون وآيباد:
/// يختار اللاعب بين:
/// - "الوجه + الملابس" (لأعلى دقة)
/// - "الملابس فقط (بدون وجه)" (خصوصية تامة)
/// مع رصد تلقائي للجسم والقميص عبر Vision + معاينة لونية فورية.
struct PlayerIdentityCaptureModalView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    @State private var useFrontCamera: Bool = true
    @State private var cameraAuthorized: Bool = AVCaptureDevice.authorizationStatus(for: .video) == .authorized
    @State private var cameraDenied: Bool = false
    @State private var poseLockedLive: Bool = false
    @State private var liveSignature: OutfitSignature? = nil

    private var includeFace: Bool {
        store.identityCaptureMode == .faceAndOutfit
    }

    var body: some View {
        ZStack {
            Color.black.opacity(0.84).ignoresSafeArea()

            VStack(spacing: 10) {
                // Header
                HStack(spacing: 10) {
                    ZStack {
                        Circle()
                            .fill(pal.alphaBlue.opacity(0.20))
                            .frame(width: 38, height: 38)
                            .overlay(Circle().stroke(pal.alphaBlue, lineWidth: 1.2))
                        Image(systemName: includeFace ? "face.smiling.inverse" : "tshirt.fill")
                            .font(.system(size: 18, weight: .bold))
                            .foregroundColor(pal.alphaBlue)
                    }

                    VStack(alignment: .leading, spacing: 1) {
                        Text(includeFace ? "تصوير الوجه والملابس قبل المعركة" : "تصوير الملابس فقط (بدون وجه)")
                            .font(LWFont.alexandria(15, weight: .black))
                            .foregroundColor(.white)
                        Text(store.identityCaptureMode.descAr)
                            .font(LWFont.cairo(10))
                            .foregroundColor(Color.white.opacity(0.75))
                            .lineLimit(1)
                    }
                    Spacer()

                    Button {
                        SoundEngine.shared.playUiClick()
                        useFrontCamera.toggle()
                    } label: {
                        Image(systemName: "arrow.triangle.2.circlepath.camera.fill")
                            .font(.system(size: 17, weight: .bold))
                            .foregroundColor(Color(hex: 0x00E5FF))
                            .frame(width: 48, height: 48)
                            .background(Color.white.opacity(0.10))
                            .clipShape(Circle())
                    }
                    .accessibilityLabel("تبديل الكاميرا الأمامية أو الخلفية")

                    Button {
                        SoundEngine.shared.playUiClick()
                        store.showIdentityScanner = false
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(Color(hex: 0xFF3B52))
                            .frame(width: 48, height: 48)
                            .background(Color.white.opacity(0.10))
                            .clipShape(Circle())
                    }
                    .accessibilityLabel("إغلاق نافذة التصوير")
                }

                // Mode Switcher: Face + Outfit vs Outfit Only
                HStack(spacing: 8) {
                    modePill(mode: .faceAndOutfit, title: "الوجه + الملابس", icon: "face.smiling.inverse", accent: Color(hex: 0x00E5FF))
                    modePill(mode: .outfitOnly, title: "الملابس فقط (بدون وجه)", icon: "tshirt.fill", accent: Color(hex: 0x22C574))
                }

                // Preview + Side Info Panel
                HStack(spacing: 12) {
                    // Camera Frame + Dashed Guides
                    ZStack {
                        RoundedRectangle(cornerRadius: 16)
                            .fill(Color(hex: 0x0D1117))

                        if cameraAuthorized && !cameraDenied {
                            IdentityCameraPreviewRepresentable(
                                useFrontCamera: useFrontCamera,
                                includeFace: includeFace,
                                onSignatureUpdated: { sig, poseLocked in
                                    liveSignature = sig
                                    poseLockedLive = poseLocked
                                }
                            )
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                        } else {
                            VStack(spacing: 8) {
                                Image(systemName: "camera.fill")
                                    .font(.system(size: 32))
                                    .foregroundColor(Color(hex: 0x00E5FF))
                                Text("يلزم منح صلاحية الكاميرا لالتقاط البصمة")
                                    .font(LWFont.cairo(12, weight: .bold))
                                    .foregroundColor(.white)
                                    .multilineTextAlignment(.center)
                            }
                            .padding(16)
                        }

                        // Guides
                        GeometryReader { geo in
                            let w = geo.size.width
                            let h = geo.size.height
                            if includeFace {
                                RoundedRectangle(cornerRadius: w * 0.14)
                                    .stroke(style: StrokeStyle(lineWidth: 2.5, dash: [9, 6]))
                                    .foregroundColor(Color(hex: 0x00E5FF))
                                    .frame(width: w * 0.28, height: h * 0.31)
                                    .position(x: w * 0.50, y: h * 0.265)

                                RoundedRectangle(cornerRadius: 14)
                                    .stroke(style: StrokeStyle(lineWidth: 2.5, dash: [9, 6]))
                                    .foregroundColor(Color(hex: 0x22C574))
                                    .frame(width: w * 0.40, height: h * 0.40)
                                    .position(x: w * 0.50, y: h * 0.69)
                            } else {
                                RoundedRectangle(cornerRadius: 18)
                                    .stroke(style: StrokeStyle(lineWidth: 3.0, dash: [10, 6]))
                                    .foregroundColor(Color(hex: 0x22C574))
                                    .frame(width: w * 0.52, height: h * 0.62)
                                    .position(x: w * 0.50, y: h * 0.51)
                            }
                        }
                        .allowsHitTesting(false)

                        VStack {
                            Text(includeFace ? "الوجه / الرأس" : "بدون تصوير الوجه ✓")
                                .font(LWFont.cairo(10, weight: .black))
                                .foregroundColor(includeFace ? .white : Color(hex: 0x22C574))
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(Color.black.opacity(0.75))
                                .clipShape(RoundedRectangle(cornerRadius: 6))
                                .padding(.top, 6)

                            Spacer()

                            Text(poseLockedLive ? "تم رصد جسمك تلقائياً ✓" : "الملابس / القميص")
                                .font(LWFont.cairo(10, weight: .black))
                                .foregroundColor(Color(hex: 0x22C574))
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(Color.black.opacity(0.78))
                                .clipShape(RoundedRectangle(cornerRadius: 6))
                                .padding(.bottom, 8)
                        }
                        .allowsHitTesting(false)
                    }
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(poseLockedLive ? Color(hex: 0x22C574) : (liveSignature != nil ? Color(hex: 0x00E5FF) : Color(hex: 0xF5B700)), lineWidth: 2)
                    )
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    // Right Panel: Swatch + Description + Confirm
                    VStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 10) {
                                Circle()
                                    .fill(liveSignature?.dominantPreviewColor ?? Color(hex: 0x22C574))
                                    .frame(width: 40, height: 40)
                                    .overlay(Circle().stroke(Color.white, lineWidth: 2))

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(statusHeadline)
                                        .font(LWFont.alexandria(12, weight: .black))
                                        .foregroundColor(liveSignature != nil ? Color(hex: 0x22C574) : Color(hex: 0xF5B700))
                                    Text(useFrontCamera ? "الكاميرا الأمامية مفعّلة" : "الكاميرا الخلفية مفعّلة")
                                        .font(LWFont.cairo(10))
                                        .foregroundColor(Color.white.opacity(0.72))
                                }
                            }

                            Text(includeFace
                                 ? "يُرسل النظام بصمة الوجه وألوان ملابسك لجميع اللاعبين في الغرفة لتمييزك بدقة أثناء القتال."
                                 : "سيتم حفظ ومشاركة بصمة ألوان ملابسك فقط دون أي بيانات للوجه.")
                                .font(LWFont.cairo(11))
                                .foregroundColor(Color.white.opacity(0.80))
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(hex: 0x161B26))
                        .clipShape(ChamferedRectShape(cut: 10))
                        .overlay(ChamferedRectShape(cut: 10).stroke((liveSignature != nil ? Color(hex: 0x22C574) : Color(hex: 0xF5B700)).opacity(0.7), lineWidth: 1.2))

                        Spacer()

                        LWPrimaryButton(
                            title: includeFace ? "التقاط وحفظ الوجه والملابس" : "التقاط وحفظ الملابس فقط",
                            icon: "checkmark.circle.fill",
                            color: liveSignature != nil ? Color(hex: 0x22C574) : Color.gray
                        ) {
                            guard let sig = liveSignature else { return }
                            let finalSig = includeFace
                                ? sig
                                : OutfitSignature(hueBins: sig.hueBins, avgSat: sig.avgSat, avgVal: sig.avgVal)
                            SoundEngine.shared.playUiConfirm()
                            lan.sendOutfitSig(finalSig.toCompactString(), store: store)
                        }
                        .disabled(liveSignature == nil)
                    }
                    .frame(maxWidth: 295)
                }
                .frame(maxHeight: .infinity)
            }
            .padding(16)
            .background(Color(hex: 0x111622))
            .clipShape(ChamferedRectShape(cut: 14))
            .overlay(ChamferedRectShape(cut: 14).stroke(Color(hex: 0x00E5FF).opacity(0.8), lineWidth: 1.6))
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
        }
        .onAppear {
            if let existing = OutfitSignature.fromCompactString(store.myOutfitSigCompact) {
                liveSignature = existing
            }
            requestCameraPermission()
        }
    }

    private var statusHeadline: String {
        if liveSignature != nil {
            return includeFace ? "تم رصد الوجه والملابس — جاهز" : "تم رصد لون الملابس فقط — جاهز"
        }
        return includeFace ? "ضع وجهك وملابسك داخل الإطار" : "وجّه الكاميرا نحو قميصك أو ملابسك"
    }

    private func modePill(mode: IdentityCaptureMode, title: String, icon: String, accent: Color) -> some View {
        let active = store.identityCaptureMode == mode
        return Button {
            SoundEngine.shared.playUiClick()
            store.identityCaptureMode = mode
        } label: {
            HStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 14, weight: .bold))
                Text(title)
                    .font(LWFont.alexandria(11, weight: .black))
                    .lineLimit(1)
            }
            .foregroundColor(active ? .white : Color.white.opacity(0.68))
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(ChamferedRectShape(cut: 8).fill(active ? accent.opacity(0.26) : Color(hex: 0x181E2C)))
            .overlay(ChamferedRectShape(cut: 8).stroke(active ? accent : Color.white.opacity(0.14), lineWidth: 1.4))
        }
        .buttonStyle(.plain)
    }

    private func requestCameraPermission() {
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            cameraAuthorized = true
            cameraDenied = false
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { granted in
                DispatchQueue.main.async {
                    cameraAuthorized = granted
                    cameraDenied = !granted
                }
            }
        default:
            cameraAuthorized = false
            cameraDenied = true
        }
    }
}

// MARK: - AVCapture Live Video Preview + Vision Frame Extractor

private struct IdentityCameraPreviewRepresentable: UIViewRepresentable {
    let useFrontCamera: Bool
    let includeFace: Bool
    let onSignatureUpdated: (OutfitSignature, Bool) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    func makeUIView(context: Context) -> CameraPreviewHostView {
        let v = CameraPreviewHostView()
        context.coordinator.hostView = v
        context.coordinator.startSession(useFront: useFrontCamera)
        return v
    }

    func updateUIView(_ uiView: CameraPreviewHostView, context: Context) {
        let needsSwitch = context.coordinator.currentFront != useFrontCamera
        context.coordinator.parent = self
        if needsSwitch {
            context.coordinator.startSession(useFront: useFrontCamera)
        }
    }

    static func dismantleUIView(_ uiView: CameraPreviewHostView, coordinator: Coordinator) {
        coordinator.stopSession()
    }

    final class CameraPreviewHostView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }

        override func layoutSubviews() {
            super.layoutSubviews()
            previewLayer.videoGravity = .resizeAspectFill
            updateVideoOrientation()
        }

        func updateVideoOrientation() {
            guard let conn = previewLayer.connection, conn.isVideoOrientationSupported else { return }
            let uiOri = window?.windowScene?.interfaceOrientation ?? .landscapeRight
            switch uiOri {
            case .landscapeLeft: conn.videoOrientation = .landscapeLeft
            case .landscapeRight: conn.videoOrientation = .landscapeRight
            case .portraitUpsideDown: conn.videoOrientation = .portraitUpsideDown
            default: conn.videoOrientation = .landscapeRight
            }
        }
    }

    final class Coordinator: NSObject, AVCaptureVideoDataOutputSampleBufferDelegate {
        var parent: IdentityCameraPreviewRepresentable
        weak var hostView: CameraPreviewHostView?
        var currentFront: Bool = true

        private let session = AVCaptureSession()
        private let sessionQueue = DispatchQueue(label: "com.laserpulse.capture.session")
        private let visionQueue = DispatchQueue(label: "com.laserpulse.capture.vision", qos: .userInitiated)
        private var lastSampleTime: CFAbsoluteTime = 0
        private var isAnalyzing = false
        private var cachedOrientation: UIInterfaceOrientation = .landscapeRight
        private let orientationLock = NSLock()

        init(parent: IdentityCameraPreviewRepresentable) {
            self.parent = parent
            super.init()
            refreshOrientation()
        }

        func refreshOrientation() {
            let uiOri = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.interfaceOrientation }
                .first ?? .landscapeRight
            orientationLock.lock()
            cachedOrientation = uiOri
            orientationLock.unlock()
        }

        func startSession(useFront: Bool) {
            currentFront = useFront
            refreshOrientation()
            sessionQueue.async { [weak self] in
                guard let self = self else { return }
                self.session.beginConfiguration()
                self.session.sessionPreset = .vga640x480
                for inp in self.session.inputs { self.session.removeInput(inp) }
                for out in self.session.outputs { self.session.removeOutput(out) }

                let position: AVCaptureDevice.Position = useFront ? .front : .back
                let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position)
                    ?? AVCaptureDevice.default(for: .video)
                if let dev = device, let input = try? AVCaptureDeviceInput(device: dev), self.session.canAddInput(input) {
                    self.session.addInput(input)
                }

                let output = AVCaptureVideoDataOutput()
                output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange]
                output.alwaysDiscardsLateVideoFrames = true
                output.setSampleBufferDelegate(self, queue: self.visionQueue)
                if self.session.canAddOutput(output) {
                    self.session.addOutput(output)
                }
                self.session.commitConfiguration()

                DispatchQueue.main.async { [weak self] in
                    guard let self = self, let hv = self.hostView else { return }
                    hv.previewLayer.session = self.session
                    hv.updateVideoOrientation()
                    self.refreshOrientation()
                }
                if !self.session.isRunning {
                    self.session.startRunning()
                }
            }
        }

        func stopSession() {
            sessionQueue.async { [weak self] in
                guard let self = self else { return }
                if self.session.isRunning {
                    self.session.stopRunning()
                }
            }
        }

        func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
            let now = CFAbsoluteTimeGetCurrent()
            guard !isAnalyzing, (now - lastSampleTime) >= 0.22 else { return }
            guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
            isAnalyzing = true
            lastSampleTime = now

            let includeFace = parent.includeFace
            let isFront = currentFront
            orientationLock.lock()
            let uiOri = cachedOrientation
            orientationLock.unlock()
            let orientation = VisionOutfitTracker.cgOrientation(for: uiOri, isFrontCamera: isFront)
            let analyzed = VisionOutfitTracker.analyzeFrame(
                pixelBuffer: pixelBuffer,
                orientation: orientation,
                includeFace: includeFace,
                isCaptureModal: true
            )

            DispatchQueue.main.async { [weak self] in
                guard let self = self else { return }
                self.isAnalyzing = false
                self.refreshOrientation()
                if let sig = OutfitSignature.fromCompactString(analyzed.sight.liveOutfitSigCompact) {
                    self.parent.onSignatureUpdated(sig, analyzed.poseLocked)
                }
            }
        }
    }
}
