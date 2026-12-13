package com.nutritrack.app.ui.screens.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * Analizzatore ML Kit (modello incluso nell'APK, funziona offline).
 * Per evitare letture errate conferma un codice solo dopo 2 letture identiche consecutive
 * e verifica la cifra di controllo EAN/UPC.
 */
class BarcodeAnalyzer(private val onDetected: (String) -> Unit) : ImageAnalysis.Analyzer {

    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build(),
    )
    private var lastValue: String? = null
    private var hits = 0
    @Volatile private var done = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val media = imageProxy.image
        if (media == null || done) {
            imageProxy.close()
            return
        }
        val input = InputImage.fromMediaImage(media, imageProxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { barcodes ->
                val value = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf(::isValidGtin) }
                if (value != null) {
                    if (value == lastValue) hits++ else {
                        lastValue = value
                        hits = 1
                    }
                    if (hits >= 2 && !done) {
                        done = true
                        onDetected(value)
                    }
                }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    fun close() = scanner.close()

    companion object {
        /** Verifica della cifra di controllo GTIN (EAN-8, UPC-A, EAN-13). UPC-E accettato se numerico. */
        fun isValidGtin(code: String): Boolean {
            if (!code.all { it.isDigit() }) return false
            if (code.length == 6 || code.length == 7) return true
            if (code.length !in setOf(8, 12, 13, 14)) return false
            val digits = code.map { it - '0' }
            val check = digits.last()
            val body = digits.dropLast(1).reversed()
            val sum = body.mapIndexed { i, d -> if (i % 2 == 0) d * 3 else d }.sum()
            return (10 - sum % 10) % 10 == check
        }
    }
}
