import { Router } from "express";
import { z } from "zod";
import { AppConfig, hasProviderKey } from "./config";

const AnalyzeRequestSchema = z
  .object({
    locale: z.enum(["id", "en"]).default("id"),
    mimeType: z.enum(["image/jpeg", "image/png", "image/webp"]).default("image/jpeg"),
    // Raw base64 without data: URL prefix. Cap ~4MB decoded via length check below.
    imageBase64: z.string().min(64).max(6_000_000),
    generateVector: z.boolean().optional().default(true),
  })
  .strict();

const AnalyzeResponseSchema = z.object({
  summary: z.string(),
  quality: z.enum(["unknown", "low", "acceptable", "good"]),
  ridgeClarity: z.string(),
  observations: z.array(z.string()).max(30),
  minutiaeHints: z.array(
    z.object({
      type: z.enum(["ending", "bifurcation", "unknown"]),
      xNorm: z.number().min(0).max(1),
      yNorm: z.number().min(0).max(1),
      note: z.string().max(200),
    })
  ).max(40),
  limitations: z.array(z.string()).max(20),
  suggestions: z.array(z.string()).max(20),
  featureTags: z.array(z.string().max(64)).max(40),
  vectorSvg: z.string().max(200_000).optional(),
  matchHints: z.array(z.string()).max(20).optional(),
});

export type AnalyzeResponse = z.infer<typeof AnalyzeResponseSchema>;

const ANALYZE_SYSTEM = `You are ForenPrint vision assistant for educational fingerprint IMAGE inspection.
Return ONLY valid JSON with fields:
summary (string), quality (unknown|low|acceptable|good), ridgeClarity (string),
observations (string[]), minutiaeHints ({type:ending|bifurcation|unknown,xNorm:0..1,yNorm:0..1,note}[]),
limitations (string[]), suggestions (string[]), featureTags (string[]),
vectorSvg (optional string: compact black/white SVG illustration of ridge flow, viewBox 0 0 200 240, stroke black fill none — educational stylization NOT a forensic template),
matchHints (string[] short searchable tags for local DB matching).
Rules:
- Educational visual analysis only. Never claim AFIS-grade identity match or legal evidence.
- Do not invent personal identity, NIK, name, or ownership.
- minutiaeHints are approximate visual cues only; label uncertainty.
- Prefer Bahasa Indonesia when locale=id.
- Keep vectorSvg under 12KB if possible.`;

function fallbackAnalyze(locale: "id" | "en"): AnalyzeResponse {
  if (locale === "en") {
    return {
      summary: "Online AI unavailable. Local educational placeholder only.",
      quality: "unknown",
      ridgeClarity: "not evaluated online",
      observations: ["Connect to AI proxy for full analysis"],
      minutiaeHints: [],
      limitations: ["Not official AFIS", "Not legal evidence", "Online analysis required"],
      suggestions: ["Retry when network/AI is available"],
      featureTags: ["offline_fallback"],
      vectorSvg: `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 240"><rect width="200" height="240" fill="#fff"/><path d="M40 200 C40 80,160 80,160 200" fill="none" stroke="#000" stroke-width="3"/><path d="M60 200 C60 100,140 100,140 200" fill="none" stroke="#000" stroke-width="2"/><text x="20" y="30" font-size="12">edu vector placeholder</text></svg>`,
      matchHints: [],
    };
  }
  return {
    summary: "AI online tidak tersedia. Placeholder edukatif lokal.",
    quality: "unknown",
    ridgeClarity: "belum dievaluasi online",
    observations: ["Hubungkan proxy AI untuk analisis lengkap"],
    minutiaeHints: [],
    limitations: ["Bukan AFIS resmi", "Bukan bukti hukum", "Perlu analisis online"],
    suggestions: ["Coba lagi saat jaringan/AI tersedia"],
    featureTags: ["offline_fallback"],
    vectorSvg: `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 240"><rect width="200" height="240" fill="#fff"/><path d="M40 200 C40 80,160 80,160 200" fill="none" stroke="#000" stroke-width="3"/><path d="M60 200 C60 100,140 100,140 200" fill="none" stroke="#000" stroke-width="2"/><text x="20" y="30" font-size="12">vektor edukatif</text></svg>`,
    matchHints: [],
  };
}

async function openaiChatJson(
  config: AppConfig,
  messages: Array<{ role: string; content: unknown }>,
): Promise<unknown | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), config.timeoutMs);
  try {
    const response = await fetch(`${config.openaiBaseUrl}/chat/completions`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${config.openaiApiKey}`,
      },
      body: JSON.stringify({
        model: config.openaiModel,
        temperature: 0.2,
        max_tokens: config.maxOutputTokens,
        response_format: { type: "json_object" },
        messages,
      }),
      signal: controller.signal,
    });
    if (!response.ok) return null;
    const data = (await response.json()) as {
      choices?: Array<{ message?: { content?: string } }>;
    };
    const content = data.choices?.[0]?.message?.content || "";
    return JSON.parse(content);
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export function analyzeRouter(config: AppConfig): Router {
  const router = Router();

  router.post("/analyze", async (req, res) => {
    const parsed = AnalyzeRequestSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: "invalid_schema" });
    }
    // Reject absurd payloads
    if (parsed.data.imageBase64.length > 5_500_000) {
      return res.status(413).json({ error: "image_too_large" });
    }

    if (!hasProviderKey(config) || config.provider !== "openai") {
      return res.json(fallbackAnalyze(parsed.data.locale));
    }

    const dataUrl = `data:${parsed.data.mimeType};base64,${parsed.data.imageBase64}`;
    const userPrompt = {
      locale: parsed.data.locale,
      generateVector: parsed.data.generateVector,
      instruction:
        "Analyze this fingerprint photo for educational ridge/quality inspection and optional SVG vectorization.",
    };

    const json = await openaiChatJson(config, [
      { role: "system", content: ANALYZE_SYSTEM },
      {
        role: "user",
        content: [
          { type: "text", text: JSON.stringify(userPrompt) },
          { type: "image_url", image_url: { url: dataUrl, detail: "high" } },
        ],
      },
    ]);

    if (!json) {
      return res.json(fallbackAnalyze(parsed.data.locale));
    }
    const validated = AnalyzeResponseSchema.safeParse(json);
    if (!validated.success) {
      return res.json(fallbackAnalyze(parsed.data.locale));
    }
    return res.json(validated.data);
  });

  router.post("/compare-ai", async (req, res) => {
    const Schema = z
      .object({
        locale: z.enum(["id", "en"]).default("id"),
        items: z
          .array(
            z.object({
              id: z.string().max(64),
              featureTags: z.array(z.string().max(64)).max(40).optional(),
              summary: z.string().max(2000).optional(),
              imageBase64: z.string().min(64).max(3_000_000).optional(),
              mimeType: z.enum(["image/jpeg", "image/png", "image/webp"]).optional(),
            })
          )
          .min(2)
          .max(5),
      })
      .strict();

    const parsed = Schema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: "invalid_schema" });
    }
    if (!hasProviderKey(config) || config.provider !== "openai") {
      return res.json({
        summary: "AI compare unavailable",
        pairs: [],
        limitations: ["Online AI required"],
        conclusion: "INCONCLUSIVE",
      });
    }

    const contentParts: Array<Record<string, unknown>> = [
      {
        type: "text",
        text: JSON.stringify({
          locale: parsed.data.locale,
          task: "Compare up to 5 fingerprint images/tags for educational visual similarity only. Never assert legal identity. Return JSON: {summary, conclusion:INCONCLUSIVE|VISUAL_SIMILAR|VISUAL_DIFFERENT, pairs:[{a,b,note}], limitations:[]}",
          items: parsed.data.items.map((i) => ({
            id: i.id,
            featureTags: i.featureTags,
            summary: i.summary,
            hasImage: Boolean(i.imageBase64),
          })),
        }),
      },
    ];
    for (const item of parsed.data.items) {
      if (!item.imageBase64) continue;
      contentParts.push({
        type: "text",
        text: `image_for_id=${item.id}`,
      });
      contentParts.push({
        type: "image_url",
        image_url: {
          url: `data:${item.mimeType || "image/jpeg"};base64,${item.imageBase64}`,
          detail: "low",
        },
      });
    }

    const json = await openaiChatJson(config, [
      {
        role: "system",
        content:
          "Educational fingerprint visual comparison assistant. JSON only. Never claim biometric identity match probability.",
      },
      { role: "user", content: contentParts },
    ]);

    if (!json || typeof json !== "object") {
      return res.json({
        summary: "AI compare failed",
        pairs: [],
        limitations: ["Model unavailable"],
        conclusion: "INCONCLUSIVE",
      });
    }
    return res.json(json);
  });

  return router;
}
