import { existsSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

const configuredApiDir =
  process.env.AUDIFY_API_DIR ?? process.env.LINER_API_DIR;
const apiDir = resolve(configuredApiDir ?? "../api");
const source = resolve(apiDir, "contract/api.generated.ts");
const target = resolve("src/shared/contracts/api.generated.ts");

if (!existsSync(apiDir)) {
  if (configuredApiDir) {
    console.error(`Configured API checkout does not exist: ${apiDir}`);
    process.exit(1);
  }
  console.warn(
    `API checkout not present at ${apiDir}; skipped contract drift check and kept the checked-in client contract.`,
  );
  process.exit(0);
}

if (!existsSync(source)) {
  console.error(
    `API checkout exists, but its generated contract is missing: ${source}`,
  );
  process.exit(1);
}

if (!existsSync(target)) {
  console.error(`Checked-in client contract is missing: ${target}`);
  process.exit(1);
}

if (!readFileSync(source).equals(readFileSync(target))) {
  console.error(
    "The client API contract is out of sync. Run `pnpm contract:sync` and review the generated changes.",
  );
  process.exit(1);
}

console.log("Client API contract matches the API checkout.");
