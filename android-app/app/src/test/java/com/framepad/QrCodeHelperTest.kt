package com.framepad

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeHelperTest {

  @Test
  fun `encodes url into square qr bit matrix`() {
    val matrix = QRCodeWriter().encode("http://192.168.1.50:18080", BarcodeFormat.QR_CODE, 120, 120)
    assertTrue(matrix.width == 120 && matrix.height == 120)
  }
}
