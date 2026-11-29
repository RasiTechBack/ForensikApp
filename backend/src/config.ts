export type AppConfig = {
  port: number;
  aiEnabled: boolean;
  deepseekApiKey: string;
  deepseekBaseUrl: string;
  deepseekModel: string;
  timeoutMs: number;
  maxOutputTokens: number;
};

export function loadConfig(): AppConfig {
  return {
    port: Number(process.env.PORT || 8080),
    aiEnabled: String(process.env.AI_ENABLED || "false").toLowerCase() === "true",
    deepseekApiKey: process.env.DEEPSEEK_API_KEY || "",
    deepseekBaseUrl: (process.env.DEEPSEEK_BASE_URL || "https://api.deepseek.com").replace(/\/$/, ""),
    deepseekModel: process.env.DEEPSEEK_MODEL || "deepseek-chat",
    timeoutMs: Number(process.env.AI_TIMEOUT_MS || 15000),
    maxOutputTokens: Number(process.env.AI_MAX_OUTPUT_TOKENS || 600),
  };
}
