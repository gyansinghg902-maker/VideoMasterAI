
package com.djgyansingh.videomasterai

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.razorpay.Checkout
import com.razorpay.PaymentData
import org.json.JSONObject

object RazorpayPaymentManager {

    private var pendingPlanId: String? = null
    private var pendingCallback: ((Boolean, String) -> Unit)? = null

    private val allowedPlans = setOf(
        "p_20",
        "p_50",
        "p_100",
        "p_150",
        "p_200",
        "p_999"
    )

    /**
     * Backend से Order बनाकर Razorpay Checkout खोलता है।
     *
     * ध्यान दें:
     * Host Activity को PaymentResultWithDataListener
     * implement करना होगा। यह अगले कदम में जोड़ेंगे।
     */
    fun startPayment(
        activity: Activity,
        planId: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (planId !in allowedPlans) {
            onResult(false, "Invalid payment plan")
            return
        }

        if (FirebaseAuth.getInstance().currentUser == null) {
            onResult(false, "पहले Login करें")
            return
        }

        if (pendingPlanId != null) {
            onResult(false, "एक Payment पहले से चल रहा है")
            return
        }

        pendingPlanId = planId
        pendingCallback = onResult

        val requestJson = JSONObject()
            .put("planId", planId)
            .toString()

        BackendApi.postJson(
            "/api/payment/create-order",
            requestJson
        ) { response ->

            try {
                val json = JSONObject(response)

                if (!json.has("orderId") ||
                    !json.has("amount") ||
                    !json.has("keyId")
                ) {
                    finish(
                        false,
                        json.optString(
                            "error",
                            "Payment Order नहीं बन पाया"
                        )
                    )
                    return@postJson
                }

                val orderId = json.getString("orderId")
                val amount = json.getInt("amount")
                val currency = json.optString("currency", "INR")
                val keyId = json.getString("keyId")

                if (orderId.isBlank() ||
                    keyId.isBlank() ||
                    amount <= 0
                ) {
                    finish(false, "Invalid Order Details")
                    return@postJson
                }

                openCheckout(
                    activity = activity,
                    planId = planId,
                    orderId = orderId,
                    amount = amount,
                    currency = currency,
                    keyId = keyId
                )

            } catch (e: Exception) {
                finish(
                    false,
                    "Order Response Error: ${e.message}"
                )
            }
        }
    }

    private fun openCheckout(
        activity: Activity,
        planId: String,
        orderId: String,
        amount: Int,
        currency: String,
        keyId: String
    ) {
        try {
            Checkout.preload(activity.applicationContext)

            val checkout = Checkout()
            checkout.setKeyID(keyId)

            val user = FirebaseAuth.getInstance().currentUser

            val options = JSONObject().apply {
                put("name", "Video Master AI")
                put("description", "Video Master AI Plan")
                put("order_id", orderId)
                put("currency", currency)
                put("amount", amount)

                put(
                    "prefill",
                    JSONObject().apply {
                        put("email", user?.email ?: "")
                        put("contact", "")
                    }
                )

                put(
                    "notes",
                    JSONObject().put("planId", planId)
                )

                put(
                    "theme",
                    JSONObject().put("color", "#8B5CF6")
                )
            }

            checkout.open(activity, options)

        } catch (e: Exception) {
            finish(
                false,
                "Checkout Error: ${e.message}"
            )
        }
    }

    /**
     * MainActivity से Payment Success पर बुलाएँ।
     */
    fun onPaymentSuccess(paymentData: PaymentData?) {

        val planId = pendingPlanId

        if (planId == null || paymentData == null) {
            finish(false, "Payment Details नहीं मिले")
            return
        }

        val orderId = paymentData.orderId
        val paymentId = paymentData.paymentId
        val signature = paymentData.signature

        if (orderId.isNullOrBlank() ||
            paymentId.isNullOrBlank() ||
            signature.isNullOrBlank()
        ) {
            finish(false, "Payment Verification Details Missing")
            return
        }

        val verifyJson = JSONObject().apply {
            put("razorpay_order_id", orderId)
            put("razorpay_payment_id", paymentId)
            put("razorpay_signature", signature)
            put("planId", planId)
        }

        BackendApi.postJson(
            "/api/payment/verify",
            verifyJson.toString()
        ) { response ->

            try {
                val json = JSONObject(response)

                if (json.optBoolean("success", false) ||
                    json.optBoolean("verified", false)
                ) {
                    finish(
                        true,
                        "Payment सफल और Verify हो गया।"
                    )
                } else if (
                    json.has("credits") ||
                    json.has("activePlan")
                ) {
                    finish(
                        true,
                        "Payment Verify हो गया।"
                    )
                } else {
                    finish(
                        false,
                        json.optString(
                            "error",
                            "Payment Verification Failed"
                        )
                    )
                }

            } catch (e: Exception) {
                finish(
                    false,
                    "Verification Response Error: ${e.message}"
                )
            }
        }
    }

    /**
     * MainActivity से Payment Error पर बुलाएँ।
     */
    fun onPaymentError(
        errorCode: Int,
        description: String?
    ) {
        finish(
            false,
            description ?: "Payment Failed (Code: $errorCode)"
        )
    }

    private fun finish(
        success: Boolean,
        message: String
    ) {
        val callback = pendingCallback

        pendingPlanId = null
        pendingCallback = null

        callback?.invoke(success, message)
    }
}
