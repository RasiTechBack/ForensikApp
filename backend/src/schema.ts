import { z } from "zod";

export const AiTaskEnum = z.enum([
  "SUMMARY",
  "QUALITY_TIPS",
  "EXPLAIN_TERM",
  "REPORT_DRAFT",
  "LIMITATIONS",
]);

export const FactsSchema = z
  .object({
    blurStatus: z.enum(["unknown", "ok", "blur_suspected"]).optional(),
    lightingCategory: z.enum(["unknown", "dark", "ok", "too_bright"]).optional(),
    widthPx: z.number().int().nonnegative().max(100000).optional(),
    heightPx: z.number().int().nonnegative().max(100000).optional(),
    processingMethod: z.string().max(64).optional(),
    inspectionStatus: z.enum(["visual_only", "processed", "inconclusive"]).optional(),
    limitationsPreset: z.enum(["edu_prototype"]).optional(),
  })
  .strict();

export const SummaryRequestSchema = z
  .object({
    task: AiTaskEnum,
    locale: z.enum(["id", "en"]),
    facts: FactsSchema,
  })
  .strict();

export const SummaryResponseSchema = z
  .object({
    summary: z.string().min(1).max(4000),
    observations: z.array(z.string().max(500)).max(20),
    limitations: z.array(z.string().max(500)).max(20),
    suggestions: z.array(z.string().max(500)).max(20),
  })
  .strict();

export type SummaryRequest = z.infer<typeof SummaryRequestSchema>;
export type SummaryResponse = z.infer<typeof SummaryResponseSchema>;
