
const express = require("express");
const cors = require("cors");
const Razorpay = require("razorpay");
require("dotenv").config();

const app = express();
app.use(cors());
app.use(express.json());

const plans = {
  credits_5: 2000,
  credits_15: 5000,
  credits_30: 10000,
  credits_60: 15000
};

const razorpay = new Razorpay({
  key_id: process.env.RAZORPAY_KEY_ID,
  key_secret: process.env.RAZORPAY_KEY_SECRET
});

app.get("/", (req, res) => {
  res.send("Video Master AI Backend Running");
});

app.post("/create-order", async (req, res) => {
  try {
    const amount = plans[req.body.plan];

    if (!amount) {
      return res.status(400).json({ error: "Invalid plan" });
    }

    const order = await razorpay.orders.create({
      amount,
      currency: "INR",
      receipt: "vma_" + Date.now()
    });

    res.json(order);
  } catch (error) {
    res.status(500).json({ error: "Order creation failed" });
  }
});

app.listen(process.env.PORT || 3000);
