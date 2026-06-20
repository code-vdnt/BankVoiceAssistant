import 'dotenv/config';
import http from "node:http";
import { pathToFileURL } from "node:url";

const PORT = Number(process.env.PORT || 8080);
const API_KEY = process.env.GEMINI_API_KEY;
const MODEL = "gemini-2.5-flash-lite";
const GEMINI_URL =
  `https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent`;

const MAX_QUESTION_LENGTH = 500;
const MAX_REQUESTS_PER_MINUTE = 20;
const CACHE_TTL_MS = 30 * 60 * 1000;

const cache = new Map();
const rateLimits = new Map();

const ALLOWED_TERMS = [
  "account", "bank account", "savings", "current account", "deposit",
  "loan", "interest", "emi", "mortgage", "credit", "debit", "card",
  "atm", "branch", "ifsc", "cheque", "checkbook", "passbook",
  "upi", "net banking", "mobile banking", "online banking",
  "balance", "statement", "kyc", "nominee", "fixed deposit", "fd",
  "खाता", "बैंक", "ऋण", "लोन", "ब्याज", "कार्ड", "शाखा", "जमा",
  "बचत", "केवाईसी", "यूपीआई", "ईएमआई",
  "खाते", "बँक", "कर्ज", "व्याज", "कार्ड", "शाखा", "ठेव", "बचत"
];

const BLOCKED_TERMS = [
  "otp", "pin", "password", "cvv", "transfer money", "send money",
  "make payment", "pay ", "withdraw for me", "transaction for me",
  "ओटीपी", "पिन", "पासवर्ड", "पैसे भेज", "भुगतान कर",
  "पैसे पाठव", "पेमेंट कर"
];

const EXACT_FAQS = new Map([
  [
    "what is ifsc",
    "IFSC is an 11-character code that identifies a bank branch for electronic payments such as NEFT, RTGS, and IMPS."
  ],
  [
    "what is kyc",
    "KYC means Know Your Customer. Banks use it to verify a customer's identity and address using approved documents."
  ],
  [
    "what is a savings account",
    "A savings account is a deposit account intended for saving money while earning interest, subject to the bank's rules and rates."
  ]
]);

export function classifyQuestion(question) {
  const normalized = String(question || "").toLocaleLowerCase().trim();
  if (!normalized) return { allowed: false, category: "EMPTY" };
  if (BLOCKED_TERMS.some((term) => normalized.includes(term))) {
    return { allowed: false, category: "SENSITIVE_OR_TRANSACTIONAL" };
  }
  if (ALLOWED_TERMS.some((term) => normalized.includes(term))) {
    return { allowed: true, category: "BANKING_INFORMATION" };
  }
  return { allowed: false, category: "OUT_OF_SCOPE" };
}

function normalizeForCache(value) {
  return value.toLocaleLowerCase().replace(/[?.!,]/g, "").replace(/\s+/g, " ").trim();
}

function getCached(key) {
  const item = cache.get(key);
  if (!item) return null;
  if (Date.now() - item.createdAt > CACHE_TTL_MS) {
    cache.delete(key);
    return null;
  }
  return item.value;
}

function setCached(key, value) {
  if (cache.size >= 500) {
    cache.delete(cache.keys().next().value);
  }
  cache.set(key, { createdAt: Date.now(), value });
}

function isRateLimited(ip) {
  const now = Date.now();
  const existing = rateLimits.get(ip);
  if (!existing || now - existing.startedAt >= 60_000) {
    rateLimits.set(ip, { startedAt: now, count: 1 });
    return false;
  }
  existing.count += 1;
  return existing.count > MAX_REQUESTS_PER_MINUTE;
}

function jsonResponse(response, statusCode, value) {
  response.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store"
  });
  response.end(JSON.stringify(value));
}

async function readJson(request) {
  let body = "";
  for await (const chunk of request) {
    body += chunk;
    if (body.length > 10_000) throw new Error("Request body is too large.");
  }
  return JSON.parse(body || "{}");
}

async function askGemini(question, language) {
  if (!API_KEY) {
    throw new Error("GEMINI_API_KEY is not configured on the backend.");
  }

  const systemInstruction = [
    "You are a restricted banking information assistant for users in India.",
    "Answer only general informational questions about bank accounts, deposits,",
    "loans, interest, EMI, cards, ATMs, branches, IFSC, cheques, KYC, UPI,",
    "net banking, mobile banking, statements, and nominees.",
    "Never request, repeat, infer, or process an OTP, PIN, password, CVV, account",
    "number, card number, or other secret. Never execute or guide a transaction.",
    "Do not give personalized financial, legal, or investment advice.",
    "If the question is outside scope or needs bank-specific/current information,",
    "return OUT_OF_SCOPE or UNKNOWN instead of guessing.",
    "Answer in the language indicated by the locale. Use at most 3 short sentences."
  ].join(" ");

  const requestBody = {
    system_instruction: {
      parts: [{ text: systemInstruction }]
    },
    contents: [{
      role: "user",
      parts: [{ text: `Locale: ${language}\nQuestion: ${question}` }]
    }],
    generationConfig: {
      temperature: 0.1,
      maxOutputTokens: 120,
      thinkingConfig: { thinkingBudget: 0 },
      responseMimeType: "application/json",
      responseSchema: {
        type: "OBJECT",
        properties: {
          status: {
            type: "STRING",
            enum: ["ANSWERED", "OUT_OF_SCOPE", "UNKNOWN"]
          },
          answer: { type: "STRING" },
          category: {
            type: "STRING",
            enum: [
              "ACCOUNTS", "LOANS", "CARDS", "PAYMENTS",
              "BRANCH_SERVICES", "DIGITAL_BANKING", "OTHER_BANKING"
            ]
          }
        },
        required: ["status", "answer", "category"]
      }
    }
  };

  const geminiResponse = await fetch(GEMINI_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": API_KEY
    },
    body: JSON.stringify(requestBody),
    signal: AbortSignal.timeout(25_000)
  });

  const payload = await geminiResponse.json();
  if (!geminiResponse.ok) {
    throw new Error(payload?.error?.message || "Gemini request failed.");
  }

  const text = payload?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!text) throw new Error("Gemini returned no answer.");

  const result = JSON.parse(text);
  const validStatuses = new Set(["ANSWERED", "OUT_OF_SCOPE", "UNKNOWN"]);
  if (!validStatuses.has(result.status) || typeof result.answer !== "string") {
    throw new Error("Gemini returned an invalid response.");
  }

  return {
    status: result.status,
    answer: result.answer.slice(0, 600),
    category: result.category || "OTHER_BANKING",
    usage: {
      promptTokens: payload.usageMetadata?.promptTokenCount || 0,
      outputTokens: payload.usageMetadata?.candidatesTokenCount || 0,
      thinkingTokens: payload.usageMetadata?.thoughtsTokenCount || 0,
      totalTokens: payload.usageMetadata?.totalTokenCount || 0
    }
  };
}

export async function handleAsk(request, response) {
  const ip = request.socket.remoteAddress || "unknown";
  if (isRateLimited(ip)) {
    return jsonResponse(response, 429, { error: "Too many requests. Try again shortly." });
  }

  let body;
  try {
    body = await readJson(request);
  } catch {
    return jsonResponse(response, 400, { error: "Invalid JSON request." });
  }

  const question = typeof body.question === "string" ? body.question.trim() : "";
  const language = ["en-IN", "hi-IN", "mr-IN"].includes(body.language)
    ? body.language
    : "en-IN";

  if (!question || question.length > MAX_QUESTION_LENGTH) {
    return jsonResponse(response, 400, { error: "Question must contain 1 to 500 characters." });
  }

  const classification = classifyQuestion(question);
  if (!classification.allowed) {
    return jsonResponse(response, 200, {
      status: "OUT_OF_SCOPE",
      answer: "I can only answer supported banking-service questions.",
      category: classification.category,
      cached: true
    });
  }

  const normalized = normalizeForCache(question);
  const cacheKey = `${language}:${normalized}`;
  const cached = getCached(cacheKey);
  if (cached) {
    return jsonResponse(response, 200, { ...cached, cached: true });
  }

  const exactFaq = EXACT_FAQS.get(normalized);
  if (exactFaq && language === "en-IN") {
    const result = {
      status: "ANSWERED",
      answer: exactFaq,
      category: "OTHER_BANKING"
    };
    setCached(cacheKey, result);
    return jsonResponse(response, 200, { ...result, cached: true });
  }

  try {
    const result = await askGemini(question, language);
    const safeResult = {
      status: result.status,
      answer: result.answer,
      category: result.category
    };
    if (result.status === "ANSWERED") setCached(cacheKey, safeResult);

    console.info(JSON.stringify({
      event: "gemini_usage",
      category: result.category,
      ...result.usage
    }));

    return jsonResponse(response, 200, { ...safeResult, cached: false });
  } catch (error) {
    console.error(error.message);
    return jsonResponse(response, 502, { error: "The assistant is temporarily unavailable." });
  }
}

export function createServer() {
  return http.createServer(async (request, response) => {
    if (request.method === "GET" && request.url === "/health") {
      return jsonResponse(response, 200, {
        status: "ok",
        geminiConfigured: Boolean(API_KEY)
      });
    }
    if (request.method === "POST" && request.url === "/ask") {
      return handleAsk(request, response);
    }
    return jsonResponse(response, 404, { error: "Not found." });
  });
}

const isMainModule =
  process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (isMainModule) {
  createServer().listen(PORT, "0.0.0.0", () => {
    console.log(`Bank assistant backend listening on http://localhost:${PORT}`);
  });
}
