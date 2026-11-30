import express from "express";
import helmet from "helmet";
import { summaryRouter } from "./summary";
import { loadConfig } from "./config";

const config = loadConfig();
const app = express();

app.use(helmet());
app.use(express.json({ limit: "8kb" }));

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    aiEnabled: config.aiEnabled,
    // Never expose keys, base provider URL secrets, or model credentials
  });
});

app.use("/v1", summaryRouter(config));

app.use((err: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  // Friendly error only — no stack traces to clients
  res.status(400).json({ error: "invalid_request" });
});

app.listen(config.port, () => {
  // Do not log secrets or request bodies
  console.log(`ForenPrint AI proxy listening on port ${config.port} (aiEnabled=${config.aiEnabled})`);
});
