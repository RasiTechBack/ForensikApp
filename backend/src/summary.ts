import { Router } from "express";
import { readFileSync } from "fs";
import path from "path";
import { AppConfig } from "./config";
import {
  SummaryRequestSchema,
  SummaryResponse,
  SummaryResponseSchema,
} from "./schema";

const FORBIDDEN_KEYS = [
  "image",
  "images",
  "base64",
  "file",
  "url",
  "nik",
  "name",
  "subjectId",
  "template",
  "minutiae",
  "hash",
  "exif",
  "location",
  "phone",
  "address",
];

function loadSystemPrompt(): string {
  try {
    return readFileSync(path.join(__dirname, "..", "ai_system_prompt.txt"), "utf8");
  } catch {
    return "Anda adalah asisten ForenPrint. Jawab JSON saja berdasarkan fakta. Jangan menyimpulkan identitas.";
  }
}

function localFallback(task: string): SummaryResponse {
  const baseLimitations = [
    "Bukan AFIS resmi",
    "Bukan alat pembuktian hukum",
    "Bukan identifikasi publik",
  ];
  switch (task) {
    case "QUALITY_TIPS":
      return {
        summary: "Perbaiki fokus, pencahayaan merata, dan framing sebelum mengulang foto.",
        observations: [],
        limitations: baseLimitations,
        suggestions: ["Hindari blur", "Hindari bayangan keras", "Jangan mengklaim DPI tanpa kalibrasi"],
      };
    case "LIMITATIONS":
      return {
        summary: "Pemeriksaan bersifat edukatif dan lokal.",
        observations: [],
        limitations: baseLimitations,
        suggestions: ["Review manusia wajib"],
      };
    default:
      return {
        summary: "Ringkasan lokal berdasarkan fakta nonidentifying. Data tidak cukup untuk klaim identitas.",
        observations: ["Pemeriksaan visual saja"],
        limitations: baseLimitations,
        suggestions: ["Gunakan hasil sebagai draf, bukan keputusan"],
      };
  }
}

function containsForbidden(body: unknown): boolean {
  const raw = JSON.stringify(body).toLowerCase();
  if (raw.includes("http://") || raw.includes("https://") || raw.includes("data:image")) return true;
  return FORBIDDEN_KEYS.some((k) => raw.includes(`"${k.toLowerCase()}"`));
}

export function summaryRouter(config: AppConfig): Router {
  const router = Router();
  const systemPrompt = loadSystemPrompt();

  router.post("/summary", async (req, res) => {
    // Do not log request bodies
    if (containsForbidden(req.body)) {
      return res.status(400).json({ error: "rejected_sensitive_payload" });
    }

    const parsed = SummaryRequestSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: "invalid_schema" });
    }

    const useOpenAi = config.provider === "openai" && Boolean(config.openaiApiKey);
    const useDeepseek = config.provider === "deepseek" && Boolean(config.deepseekApiKey);
    if (!config.aiEnabled || (!useOpenAi && !useDeepseek)) {
      return res.json(localFallback(parsed.data.task));
    }

    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), config.timeoutMs);
      const baseUrl = useOpenAi ? config.openaiBaseUrl : config.deepseekBaseUrl;
      const apiKey = useOpenAi ? config.openaiApiKey : config.deepseekApiKey;
      const model = useOpenAi ? config.openaiModel : config.deepseekModel;
      const response = await fetch(`${baseUrl}/chat/completions`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${apiKey}`,
        },
        body: JSON.stringify({
          model,
          temperature: 0.2,
          max_tokens: config.maxOutputTokens,
          response_format: { type: "json_object" },
          messages: [
            { role: "system", content: systemPrompt },
            {
              role: "user",
              content: JSON.stringify({
                task: parsed.data.task,
                locale: parsed.data.locale,
                facts: parsed.data.facts,
              }),
            },
          ],
        }),
        signal: controller.signal,
      });
      clearTimeout(timer);

      if (response.status === 429 || response.status >= 500) {
        return res.json(localFallback(parsed.data.task));
      }
      if (!response.ok) {
        return res.json(localFallback(parsed.data.task));
      }

      const data = (await response.json()) as {
        choices?: Array<{ message?: { content?: string } }>;
      };
      const content = data.choices?.[0]?.message?.content || "";
      let json: unknown;
      try {
        json = JSON.parse(content);
      } catch {
        return res.json(localFallback(parsed.data.task));
      }
      const validated = SummaryResponseSchema.safeParse(json);
      if (!validated.success) {
        return res.json(localFallback(parsed.data.task));
      }
      return res.json(validated.data);
    } catch {
      return res.json(localFallback(parsed.data.task));
    }
  });

  return router;
}
