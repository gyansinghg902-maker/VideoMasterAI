
package com.djgyansingh.videomasterai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.djgyansingh.videomasterai.ui.theme.VideoMasterTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(),
    PaymentResultWithDataListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            VideoMasterTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    VideoMasterRoot()
                }
            }
        }
    }

    override fun onPaymentSuccess(
        razorpayPaymentID: String?,
        paymentData: PaymentData?
    ) {
        RazorpayPaymentManager.onPaymentSuccess(paymentData)
    }

    override fun onPaymentError(
        code: Int,
        description: String?,
        paymentData: PaymentData?
    ) {
        RazorpayPaymentManager.onPaymentError(
            code,
            description
        )
    }
}
