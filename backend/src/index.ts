import express from "express";
import helmet from "helmet";
import { analyzeRouter } from "./analyze";
import { loadConfig, hasProviderKey } from "./config";
import { summaryRouter } from "./summary";

const config = loadConfig();
const app = express();

app.use(helmet());
// Larger body for image analyze (base64)
app.use(express.json({ limit: "8mb" }));

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    aiEnabled: config.aiEnabled,
    provider: config.provider,
    keyed: hasProviderKey(config),
    // Never expose keys or raw credentials
  });
});

app.use("/v1", summaryRouter(config));
app.use("/v1", analyzeRouter(config));

app.use((err: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  res.status(400).json({ error: "invalid_request" });
});

app.listen(config.port, () => {
  console.log(
    `ForenPrint AI proxy listening on port ${config.port} (provider=${config.provider}, aiEnabled=${config.aiEnabled}, keyed=${hasProviderKey(config)})`
  );
});
