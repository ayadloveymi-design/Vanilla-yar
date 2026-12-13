import "dotenv/config";
import express from "express";
import cors from "cors";
import rateLimit from "express-rate-limit";
import OpenAI from "openai";

const app = express();
const port = Number(process.env.PORT || 8080);
const client = new OpenAI({ apiKey: process.env.OPENAI_API_KEY });

app.use(cors()); // Production: restrict to your own app/backend origins.
app.use(express.json({ limit: "1mb" }));
app.use("/api/", rateLimit({ windowMs: 60_000, limit: 12 }));

app.get("/health", (_req, res) => res.json({ ok: true }));

app.post("/api/legal-draft", async (req, res) => {
  try {
    const { documentType, facts, instruction = "" } = req.body ?? {};
    if (typeof facts !== "string" || facts.trim().length < 20) {
      return res.status(400).json({ error: "شرح پرونده کافی نیست." });
    }
    if (facts.length > 30000) {
      return res.status(413).json({ error: "متن ارسالی بیش از حد طولانی است." });
    }

    const instructions = `
شما دستیار نگارش حقوقی برای وکیل دادگستری در نظام حقوقی ایران هستید.
یک پیش‌نویس ${documentType || "سند قضایی"} به زبان فارسی رسمی و دقیق تهیه کنید.
فقط بر اساس وقایع ارائه‌شده بنویسید؛ هیچ واقعیت، شماره ماده، رأی وحدت رویه،
نظریه مشورتی، تاریخ یا مشخصات پرونده‌ای را جعل نکنید.
اگر برای استناد قانونی به اطلاعات به‌روز یا جزئیات بیشتری نیاز است، آن را
با برچسب «نیازمند بررسی وکیل» مشخص کنید و از ساختن مستند خودداری کنید.
ساختار سند، خواسته، شرح ماوقع، استدلال، دلایل و نتیجه‌گیری را متناسب با نوع سند تنظیم کنید.
این متن صرفاً پیش‌نویس است و باید پیش از ثبت توسط وکیل بررسی شود.
دستور تکمیلی وکیل: ${instruction}
`;

    const response = await client.responses.create({
      model: process.env.OPENAI_MODEL || "gpt-6.2-sol",
      instructions,
      input: facts,
      store: false
    });

    res.json({ draft: response.output_text || "متن قابل استفاده‌ای تولید نشد." });
  } catch (error) {
    console.error("Draft request failed:", error?.message || error);
    res.status(500).json({ error: "تهیه پیش‌نویس با خطا مواجه شد." });
  }
});

app.listen(port, () => {
  console.log(`Vakilyar bridge listening on port ${port}`);
});
