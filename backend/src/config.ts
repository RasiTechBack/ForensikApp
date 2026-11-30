import { existsSync, readFileSync } from "fs";
import path from "path";

export type AppConfig = {
  port: number;
  aiEnabled: boolean;
  provider: "openai" | "deepseek";
  openaiApiKey: string;
  openaiBaseUrl: string;
  openaiModel: string;
  openaiImageModel: string;
  deepseekApiKey: string;
  deepseekBaseUrl: string;
  deepseekModel: string;
  timeoutMs: number;
  maxOutputTokens: number;
};

/** Load backend/.env into process.env if present. Never logs values. */
export function loadEnvFile(): void {
  const envPath = path.join(__dirname, "..", ".env");
  if (!existsSync(envPath)) return;
  const text = readFileSync(envPath, "utf8");
  for (const line of text.split("\n")) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const eq = trimmed.indexOf("=");
    if (eq <= 0) continue;
    const key = trimmed.slice(0, eq).trim();
    let value = trimmed.slice(eq + 1).trim();
    if (
      (value.startsWith("\"") && value.endsWith("\"")) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    if (process.env[key] === undefined) {
      process.env[key] = value;
    }
  }
}

export function loadConfig(): AppConfig {
  loadEnvFile();
  const provider = (process.env.AI_PROVIDER || "openai").toLowerCase() === "deepseek"
    ? "deepseek"
    : "openai";
  return {
    port: Number(process.env.PORT || 8080),
    aiEnabled: String(process.env.AI_ENABLED || "false").toLowerCase() === "true",
    provider,
    openaiApiKey: process.env.OPENAI_API_KEY || "",
    openaiBaseUrl: (process.env.OPENAI_BASE_URL || "https://api.openai.com/v1").replace(/\/$/, ""),
    openaiModel: process.env.OPENAI_MODEL || "gpt-4o-mini",
    openaiImageModel: process.env.OPENAI_IMAGE_MODEL || "gpt-image-1",
    deepseekApiKey: process.env.DEEPSEEK_API_KEY || "",
    deepseekBaseUrl: (process.env.DEEPSEEK_BASE_URL || "https://api.deepseek.com").replace(/\/$/, ""),
    deepseekModel: process.env.DEEPSEEK_MODEL || "deepseek-chat",
    timeoutMs: Number(process.env.AI_TIMEOUT_MS || 90000),
    maxOutputTokens: Number(process.env.AI_MAX_OUTPUT_TOKENS || 2000),
  };
}

export function hasProviderKey(config: AppConfig): boolean {
  if (!config.aiEnabled) return false;
  return config.provider === "openai" ? Boolean(config.openaiApiKey) : Boolean(config.deepseekApiKey);
}
